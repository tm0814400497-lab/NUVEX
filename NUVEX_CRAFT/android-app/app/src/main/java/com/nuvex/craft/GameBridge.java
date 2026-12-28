package com.nuvex.craft;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.UUID;

/** Thread-safe command queue, latest game state and latest screenshot shared by MCP and Fabric. */
public final class GameBridge {
    private static final JSONArray QUEUE = new JSONArray();
    private static JSONObject latestState = initialState();
    private static JSONObject latestScreenshot;
    private static long lastSeen = 0L;
    private GameBridge() {}

    private static JSONObject initialState() {
        JSONObject state = new JSONObject();
        try { state.put("connected", false); }
        catch (org.json.JSONException ignored) { }
        return state;
    }

    public static JSONObject call(String name, JSONObject args) throws Exception {
        if (args == null) args = new JSONObject();

        if ("game_status".equals(name)) {
            synchronized (GameBridge.class) {
                boolean connected = System.currentTimeMillis() - lastSeen < 5000L;
                JSONObject status = new JSONObject(latestState.toString());
                status.put("connected", connected);
                status.put("lastSeen", lastSeen);
                return content(status.toString(), false);
            }
        }

        if ("get_screen".equals(name)) {
            long requestedAt = System.currentTimeMillis();
            synchronized (GameBridge.class) {
                QUEUE.put(new JSONObject()
                    .put("id", UUID.randomUUID().toString())
                    .put("name", "capture_screen")
                    .put("arguments", new JSONObject())
                    .put("createdAt", requestedAt));
            }
            long deadline = requestedAt + 4000L;
            synchronized (GameBridge.class) {
                while ((latestScreenshot == null ||
                        latestScreenshot.optLong("capturedAt", 0L) < requestedAt) &&
                        System.currentTimeMillis() < deadline) {
                    GameBridge.class.wait(150L);
                }
                if (latestScreenshot == null ||
                    latestScreenshot.optLong("capturedAt", 0L) < requestedAt) {
                    return content("Screenshot timed out. Check that Minecraft is open and the Fabric bridge is connected.", true);
                }
                JSONObject image = new JSONObject(latestScreenshot.toString());
                JSONArray items = new JSONArray().put(new JSONObject()
                    .put("type", "image")
                    .put("data", image.getString("data"))
                    .put("mimeType", "image/jpeg"));
                return new JSONObject().put("content", items);
            }
        }

        if (!"move_player".equals(name) && !"look".equals(name) &&
            !"break_block".equals(name) && !"place_block".equals(name))
            return content("Unknown tool: " + name, true);

        JSONObject command = new JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("name", name)
            .put("arguments", args)
            .put("createdAt", System.currentTimeMillis());
        synchronized (GameBridge.class) { QUEUE.put(command); }
        return content("Command queued for Fabric client: " + name + " (" + command.getString("id") + ")", false);
    }

    public static synchronized JSONObject poll() throws Exception {
        if (QUEUE.length() == 0) return new JSONObject().put("command", JSONObject.NULL);
        JSONObject next = QUEUE.getJSONObject(0);
        JSONArray remaining = new JSONArray();
        for (int i = 1; i < QUEUE.length(); i++) remaining.put(QUEUE.get(i));
        while (QUEUE.length() > 0) QUEUE.remove(0);
        for (int i = 0; i < remaining.length(); i++) QUEUE.put(remaining.get(i));
        return new JSONObject().put("command", next);
    }

    public static synchronized void updateState(JSONObject state) throws Exception {
        latestState = new JSONObject(state.toString());
        lastSeen = System.currentTimeMillis();
    }

    public static synchronized JSONObject latestScreenshotSnapshot() throws Exception {
        if (latestScreenshot == null) return new JSONObject().put("available", false);
        JSONObject copy = new JSONObject(latestScreenshot.toString());
        copy.put("available", true);
        return copy;
    }

    public static synchronized void updateScreenshot(JSONObject screenshot) throws Exception {
        latestScreenshot = new JSONObject(screenshot.toString());
        latestScreenshot.put("capturedAt", System.currentTimeMillis());
        GameBridge.class.notifyAll();
    }

    private static JSONObject content(String text, boolean isError) throws Exception {
        JSONObject result = new JSONObject().put("content",
            new JSONArray().put(new JSONObject().put("type", "text").put("text", text)));
        if (isError) result.put("isError", true);
        return result;
    }
}
