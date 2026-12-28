package com.nuvex.craft;

import fi.iki.elonen.NanoHTTPD;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Map;
import java.util.HashMap;

public class McpServer extends NanoHTTPD {
    private final String token;

    public McpServer(int port, String token) { super("0.0.0.0", port); this.token = token; }

    @Override public Response serve(IHTTPSession session) {
        String auth = session.getHeaders().get("authorization");
        if (auth == null || !auth.equals("Bearer " + token))
            return newFixedLengthResponse(Response.Status.UNAUTHORIZED, "application/json", "{\"error\":\"unauthorized\"}");

        try {
            if ("/bridge/poll".equals(session.getUri())) {
                if (session.getMethod() != Method.GET)
                    return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "application/json", "{}");
                return json(GameBridge.poll());
            }
            if ("/bridge/state".equals(session.getUri())) {
                if (session.getMethod() != Method.POST)
                    return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "application/json", "{}");
                Map<String,String> body = new HashMap<>();
                session.parseBody(body);
                GameBridge.updateState(new JSONObject(body.getOrDefault("postData", "{}")));
                return json(new JSONObject().put("ok", true));
            }
            if ("/bridge/preview".equals(session.getUri())) {
                if (session.getMethod() != Method.GET)
                    return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "application/json", "{}");
                return json(GameBridge.latestScreenshotSnapshot());
            }
            if ("/bridge/screenshot".equals(session.getUri())) {
                if (session.getMethod() != Method.POST)
                    return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "application/json", "{}");
                Map<String,String> body = new HashMap<>();
                session.parseBody(body);
                JSONObject screenshot = new JSONObject(body.getOrDefault("postData", "{}"));
                String data = screenshot.optString("data", "");
                if (data.isEmpty() || data.length() > 2_500_000)
                    return newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"error\":\"invalid screenshot payload\"}");
                if (!"image/jpeg".equals(screenshot.optString("mimeType")))
                    return newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", "{\"error\":\"unsupported image type\"}");
                GameBridge.updateScreenshot(screenshot);
                return json(new JSONObject().put("ok", true));
            }
            if (!"/mcp".equals(session.getUri()))
                return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found");
            if (session.getMethod() != Method.POST)
                return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "application/json", "{}");

            Map<String,String> body = new HashMap<>();
            session.parseBody(body);
            JSONObject request = new JSONObject(body.getOrDefault("postData", "{}"));
            String method = request.optString("method");
            Object id = request.opt("id");
            JSONObject result = new JSONObject();

            if ("initialize".equals(method)) {
                result.put("protocolVersion", "2024-11-05");
                result.put("capabilities", new JSONObject().put("tools", new JSONObject()));
                result.put("serverInfo", new JSONObject().put("name", "nuvex-craft").put("version", "0.3.0"));
            } else if ("notifications/initialized".equals(method)) {
                return newFixedLengthResponse(Response.Status.ACCEPTED, "application/json", "");
            } else if ("ping".equals(method)) {
                result.put("ok", true);
            } else if ("tools/list".equals(method)) {
                JSONArray tools = new JSONArray();
                tools.put(tool("game_status", "Read the latest Minecraft player state and bridge connection.", new JSONObject()));
                tools.put(tool("get_screen", "Capture the current Minecraft client frame and return it as an MCP image.", new JSONObject()));
                tools.put(tool("move_player", "Move the player for a short duration.", props("direction", "string", "seconds", "number")));
                tools.put(tool("look", "Set player camera yaw and pitch.", props("yaw", "number", "pitch", "number")));
                tools.put(tool("break_block", "Break the currently targeted block.", new JSONObject()));
                tools.put(tool("place_block", "Place the selected item against the targeted block.", new JSONObject()));
                result.put("tools", tools);
            } else if ("tools/call".equals(method)) {
                JSONObject params = request.optJSONObject("params");
                String name = params == null ? "" : params.optString("name");
                JSONObject args = params == null ? new JSONObject() : params.optJSONObject("arguments");
                result = GameBridge.call(name, args);
            } else {
                return error(id, -32601, "Method not found");
            }
            return json(new JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", result));
        } catch (Exception e) {
            try { return error(JSONObject.NULL, -32603, e.getMessage()); }
            catch (Exception ignored) { return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", "Internal error"); }
        }
    }

    private JSONObject props(String a, String at, String b, String bt) throws Exception {
        return new JSONObject().put(a, new JSONObject().put("type", at)).put(b, new JSONObject().put("type", bt));
    }
    private JSONObject tool(String name, String description, JSONObject properties) throws Exception {
        return new JSONObject().put("name", name).put("description", description)
            .put("inputSchema", new JSONObject().put("type", "object").put("properties", properties));
    }
    private Response error(Object id, int code, String message) throws Exception {
        return json(new JSONObject().put("jsonrpc", "2.0").put("id", id)
            .put("error", new JSONObject().put("code", code).put("message", message)));
    }
    private Response json(JSONObject data) {
        return newFixedLengthResponse(Response.Status.OK, "application/json", data.toString());
    }
}
