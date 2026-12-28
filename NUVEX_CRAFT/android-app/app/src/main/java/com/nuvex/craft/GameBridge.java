package com.nuvex.craft;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.UUID;

/** Thread-safe command queue and latest state shared by MCP and the Fabric client mod. */
public final class GameBridge {
    private static final JSONArray QUEUE = new JSONArray();
    private static JSONObject latestState = initialState();
    private static long lastSeen = 0L;
    private GameBridge() {}

    private static JSONObject initialState() {
        JSONObject state = new JSONObject();
        try {
            state.put("connected", false);
        } catch (org.json.JSONException ignored) {
            // JSONObject is empty by default; keep startup safe if initialization fails.
        }
        return state;
    }

    public static synchronized JSONObject call(String name, JSONObject args) throws Exception {
        if (args == null) args = new JSONObject();
        if ("game_status".equals(name)) {
            boolean connected = System.currentTimeMillis() - lastSeen < 5000L;
            JSONObject status = new JSONObject(latestState.toString());
            status.put("connected", connected);
            status.put("lastSeen", lastSeen);
            return content(status.toString(), false);
        }
        if ("get_screen".equals(name))
            return content("Screenshot transport is not implemented yet; the bridge currently reports player state.", true);
        if (!"move_player".equals(name) && !"look".equals(name) &&
            !"break_block".equals(name) && !"place_block".equals(name))
            return content("Unknown tool: " + name, true);

        JSONObject command = new JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("name", name)
            .put("arguments", args)
            .put("createdAt", System.currentTimeMillis());
        QUEUE.put(command);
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

    private static JSONObject content(String text, boolean isError) throws Exception {
        JSONObject result = new JSONObject().put("content",
            new JSONArray().put(new JSONObject().put("type", "text").put("text", text)));
        if (isError) result.put("isError", true);
        return result;
    }
}
