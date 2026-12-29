package com.nuvex.craft;

import android.app.Activity;
import android.os.Bundle;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.net.NetworkInterface;
import java.net.Inet4Address;
import java.util.Collections;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private McpServer server;
    private TextView state, address, secret, launcherState;
    private ImageView screenshotView;
    private String token = "";
    private final Handler previewHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService previewExecutor = Executors.newSingleThreadExecutor();
    private final Runnable previewLoop = new Runnable() {
        @Override public void run() {
            if (server == null || token.isEmpty()) return;
            previewExecutor.execute(() -> fetchPreview());
        }
    };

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
        subtitle.setText("MINECRAFT JAVA  •  SINGLE APP  •  AI READY");
        subtitle.setTextColor(Color.rgb(145, 190, 220));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 5, 0, 14);
        root.addView(subtitle);

        heading(root, "01  MINECRAFT JAVA");
        launcherState = addLine(root, "Launcher: built into NUVEX CRAFT AI");
        TextView setupInfo = addLine(root,
            "Minecraft Java installation and runtime are managed by the built-in MojoLauncher engine. Sign in with an account that owns Minecraft, then select a version and download it. Game files are stored locally in the app-managed launcher storage.");
        setupInfo.setTextSize(12);
        Button play = button(root, "OPEN BUILT-IN LAUNCHER  •  DOWNLOAD / PLAY");
        play.setOnClickListener(v -> launchJavaLauncher());

        heading(root, "02  NUVEX FABRIC BRIDGE");
        addLine(root, "Vanilla Minecraft Java • no Fabric/Forge requirement");
        TextView fabricInfo = addLine(root,
            "The current AI bridge is a development transport. Vanilla in-process screen capture and input integration is still under development; no mod is required in the intended final design.");
        fabricInfo.setTextSize(12);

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

        heading(root, "04  LIVE MINECRAFT SCREEN");
        addLine(root, "Development preview only. Final vanilla capture will read the built-in game renderer directly.");
        screenshotView = new ImageView(this);
        screenshotView.setBackgroundColor(Color.rgb(25, 32, 42));
        screenshotView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int previewHeight = (int)(getResources().getDisplayMetrics().density * 220);
        root.addView(screenshotView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, previewHeight));

        TextView note = addLine(root,
            "STATUS: Launcher source is integrated into this APK build path. In-app download, game launch, vanilla renderer capture/input, and physical-device validation must still pass before this is considered complete.");
        note.setTextColor(Color.rgb(255, 205, 125));
        note.setTextSize(12);
        setContentView(scroll);
    }

    private void refreshLauncherStatus() {
        if (launcherState != null) launcherState.setText("Launcher: built into this NUVEX APK");
    }

    private void launchJavaLauncher() {
        try {
            Intent launch = new Intent(this, git.artdeell.mojo.TestStorageActivity.class);
            startActivity(launch);
            launcherState.setText("Launcher: opening built-in game installer");
        } catch (Exception e) {
            launcherState.setText("Launcher: could not start");
            Toast.makeText(this, "Unable to start built-in launcher: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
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
            token = getPreferences(MODE_PRIVATE).getString("bridge_token", "");
            if (token.isEmpty()) {
                token = java.util.UUID.randomUUID().toString().replace("-", "");
                getPreferences(MODE_PRIVATE).edit().putString("bridge_token", token).apply();
            }
            server = new McpServer(8765, token);
            server.start();
            state.setText("MCP SERVER  •  RUNNING");
            address.setText("ENDPOINT  •  http://" + localIp() + ":8765/mcp");
            secret.setText("ACCESS TOKEN  •  " + token);
            startPreviewPolling();
        } catch (Exception e) {
            state.setText("MCP SERVER  •  ERROR: " + e.getMessage());
        }
    }

    private void stopServer() {
        stopPreviewPolling();
        if (server != null) { server.stop(); server = null; }
        if (state != null) state.setText("MCP SERVER  •  STOPPED");
        if (address != null) address.setText("ENDPOINT  •  —");
        if (secret != null) secret.setText("ACCESS TOKEN  •  —");
        token = "";
    }

    private void startPreviewPolling() {
        previewHandler.removeCallbacks(previewLoop);
        if (screenshotView != null) {
            screenshotView.setImageDrawable(null);
            screenshotView.setBackgroundColor(Color.rgb(25, 32, 42));
            screenshotView.setContentDescription("Waiting for a screenshot from the Fabric Bridge");
        }
        previewHandler.post(previewLoop);
    }

    private void stopPreviewPolling() {
        previewHandler.removeCallbacks(previewLoop);
    }

    private void fetchPreview() {
        HttpURLConnection connection = null;
        try {
            URL url = new URL("http://127.0.0.1:8765/bridge/preview");
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(2000);
            connection.setReadTimeout(2500);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
            }
            JSONObject json = new JSONObject(response.toString());
            if (json.optBoolean("available", false)) {
                byte[] bytes = Base64.decode(json.getString("data"), Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bitmap != null) previewHandler.post(() -> {
                    if (screenshotView != null && server != null) screenshotView.setImageBitmap(bitmap);
                });
            }
        } catch (Exception ignored) {
            // Keep polling while the server is running; the Fabric mod may not be connected yet.
        } finally {
            if (connection != null) connection.disconnect();
            if (server != null) previewHandler.postDelayed(previewLoop, 1500L);
        }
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

    @Override protected void onResume() {
        super.onResume();
        if (launcherState != null) refreshLauncherStatus();
    }

    @Override protected void onDestroy() { stopServer(); previewExecutor.shutdownNow(); super.onDestroy(); }
}
