package com.nuvex.craft;

import org.json.JSONArray;
import org.json.JSONObject;

/** Explicit bridge boundary. Game actions remain unavailable until the Fabric transport is connected. */
public final class GameBridge {
    private static volatile boolean connected = false;
    private GameBridge() {}

    public static JSONObject call(String name, JSONObject args) throws Exception {
        JSONObject response = new JSONObject();
        String message;
        switch (name) {
            case "game_status":
                return new JSONObject().put("content", new JSONArray().put(new JSONObject()
                    .put("type", "text").put("text", connected ? "Game bridge connected" : "Game bridge not connected"))));
            case "get_screen":
            case "move_player":
            case "look":
            case "break_block":
            case "place_block":
                message = "Not connected: install and launch the NUVEX Fabric bridge mod. This starter does not yet execute in-game actions.";
                break;
            default:
                message = "Unknown tool: " + name;
        }
        response.put("isError", true);
        response.put("content", new JSONArray().put(new JSONObject().put("type", "text").put("text", message)));
        return response;
    }
}
