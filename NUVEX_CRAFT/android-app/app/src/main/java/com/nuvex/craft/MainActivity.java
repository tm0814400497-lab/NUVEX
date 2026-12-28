package com.nuvex.craft;

import android.app.Activity;
import android.os.Bundle;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import java.net.NetworkInterface;
import java.net.Inet4Address;
import java.util.Collections;

public class MainActivity extends Activity {
    private McpServer server;
    private TextView state, address, secret;
    private String token = "";

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 36, 28, 24);
        root.setBackgroundColor(Color.rgb(14, 20, 30));

        TextView title = new TextView(this);
        title.setText("NUVEX CRAFT AI");
        title.setTextColor(Color.WHITE);
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("MINECRAFT  •  MCP  •  AI CONTROL");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 8, 0, 28);
        root.addView(subtitle);

        state = addLine(root, "MCP SERVER  •  STOPPED");
        address = addLine(root, "ENDPOINT  •  —");
        secret = addLine(root, "ACCESS TOKEN  •  —");

        Button start = button(root, "START MCP SERVER");
        start.setOnClickListener(v -> startServer());
        Button stop = button(root, "STOP SERVER");
        stop.setOnClickListener(v -> stopServer());
        Button copy = button(root, "COPY AI CONNECTION");
        copy.setOnClickListener(v -> copyConnection());

        TextView help = new TextView(this);
        help.setText("\nConnect the NUVEX Fabric bridge mod to Minecraft Java. The MCP endpoint is available on your local network in this prototype.");
        help.setTextColor(Color.LTGRAY);
        help.setTextSize(13);
        root.addView(help);
        setContentView(root);
    }

    private TextView addLine(LinearLayout root, String value) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextColor(Color.WHITE); t.setTextSize(14);
        t.setPadding(0, 14, 0, 14); root.addView(t); return t;
    }

    private Button button(LinearLayout root, String label) {
        Button b = new Button(this); b.setText(label); root.addView(b); return b;
    }

    private void startServer() {
        try {
            stopServer();
            token = java.util.UUID.randomUUID().toString().replace("-", "");
            server = new McpServer(8765, token);
            server.start();
            state.setText("MCP SERVER  •  RUNNING");
            address.setText("ENDPOINT  •  http://" + localIp() + ":8765/mcp");
            secret.setText("ACCESS TOKEN  •  " + token);
        } catch (Exception e) {
            state.setText("MCP SERVER  •  ERROR: " + e.getMessage());
        }
    }

    private void stopServer() {
        if (server != null) { server.stop(); server = null; }
        if (state != null) state.setText("MCP SERVER  •  STOPPED");
        if (address != null) address.setText("ENDPOINT  •  —");
        if (secret != null) secret.setText("ACCESS TOKEN  •  —");
        token = "";
    }

    private void copyConnection() {
        if (server == null) {
            Toast.makeText(this, "Start the MCP server first", Toast.LENGTH_SHORT).show();
            return;
        }
        String data = address.getText().toString().replace("ENDPOINT  •  ", "") +
            "\nTransport: HTTP JSON-RPC prototype\nAuthorization: Bearer " + token;
        ClipboardManager cm = (ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("NUVEX CRAFT AI MCP", data));
        Toast.makeText(this, "Connection details copied", Toast.LENGTH_SHORT).show();
    }

    private String localIp() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (java.net.InetAddress a : Collections.list(n.getInetAddresses()))
                    if (!a.isLoopbackAddress() && a instanceof Inet4Address) return a.getHostAddress();
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    @Override protected void onDestroy() { stopServer(); super.onDestroy(); }
}
