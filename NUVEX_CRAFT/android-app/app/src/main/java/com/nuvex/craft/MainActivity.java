package com.nuvex.craft;

import android.app.Activity;
import android.os.Bundle;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.net.NetworkInterface;
import java.net.Inet4Address;
import java.util.Collections;

public class MainActivity extends Activity {
    private static final String JAVA_LAUNCHER_URL = "https://github.com/MojoLauncher/MojoLauncher/releases";
    private McpServer server;
    private TextView state, address, secret, launcherState;
    private String token = "";

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        );
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 18, 28, 18);
        root.setBackgroundColor(Color.rgb(12, 18, 28));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("NUVEX CRAFT AI");
        title.setTextColor(Color.WHITE);
        title.setTextSize(27);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("MINECRAFT JAVA  •  FABRIC  •  AI CONTROL");
        subtitle.setTextColor(Color.rgb(145, 190, 220));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 5, 0, 14);
        root.addView(subtitle);

        heading(root, "01  JAVA EDITION SETUP");
        launcherState = addLine(root, "Launcher setup: not checked");
        TextView setupInfo = addLine(root,
            "Minecraft Java runs through a compatible Android Java launcher. The launcher downloads the required game files after the player signs in with an account that owns the game. Game files are not bundled in this APK.");
        setupInfo.setTextSize(12);
        Button launcher = button(root, "OPEN ANDROID JAVA LAUNCHER PROJECT");
        launcher.setOnClickListener(v -> {
            launcherState.setText("Launcher setup: opening project releases");
            openUrl(JAVA_LAUNCHER_URL);
        });

        heading(root, "02  NUVEX FABRIC BRIDGE");
        addLine(root, "Target profile: Minecraft Java 1.21.1 • Fabric • Java 21");
        TextView fabricInfo = addLine(root,
            "Install the separately built NUVEX Fabric Bridge JAR into the active launcher's profile mods folder.");
        fabricInfo.setTextSize(12);
        Button fabric = button(root, "OPEN FABRIC MOD BUILD STATUS");
        fabric.setOnClickListener(v -> openUrl("https://github.com/tm0814400497-lab/NUVEX/actions/workflows/build-nuvex-craft-fabric.yml"));

        heading(root, "03  AI CONNECTION");
        state = addLine(root, "MCP SERVER  •  STOPPED");
        address = addLine(root, "ENDPOINT  •  —");
        secret = addLine(root, "ACCESS TOKEN  •  —");
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button start = button(actions, "START MCP SERVER");
        start.setOnClickListener(v -> startServer());
        Button stop = button(actions, "STOP SERVER");
        stop.setOnClickListener(v -> stopServer());
        Button copy = button(actions, "COPY CONNECTION");
        copy.setOnClickListener(v -> copyConnection());
        root.addView(actions);

        TextView note = addLine(root,
            "BUILD STATUS: The companion and setup handoff are implemented. This APK does not yet embed a Java game runtime, download Minecraft itself, or automatically install Fabric into another launcher's private game folder. On-device AI gameplay still requires launcher integration and real-device bridge testing.");
        note.setTextColor(Color.rgb(255, 205, 125));
        note.setTextSize(12);
        setContentView(scroll);
    }

    private TextView heading(LinearLayout root, String value) {
        TextView t = addLine(root, value);
        t.setTextColor(Color.rgb(80, 190, 255));
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextSize(15);
        return t;
    }

    private TextView addLine(LinearLayout root, String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13);
        t.setPadding(10, 6, 10, 6);
        root.addView(t);
        return t;
    }

    private Button button(LinearLayout root, String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(10);
        LinearLayout.LayoutParams params = root.getOrientation() == LinearLayout.HORIZONTAL
            ? new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            : new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        root.addView(b, params);
        return b;
    }

    private void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) {
            Toast.makeText(this, "Unable to open link: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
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
