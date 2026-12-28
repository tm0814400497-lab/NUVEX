package com.example.nuvex;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOST = "nuvex.local";
    private WebView web;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private static final int PICK_IMAGE = 41;
    private android.webkit.ValueCallback<Uri[]> fileCallback;

    private com.google.mlkit.nl.translate.Translator translator;

    private void sendTranslation(String id, String out) {
        final String js = "window.__nvt(" + org.json.JSONObject.quote(id) + "," + org.json.JSONObject.quote(out) + ")";
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (web != null) {
                    web.evaluateJavascript(js, null);
                }
            }
        });
    }

    /** สะพานให้หน้าเว็บสั่งอ่านออกเสียงผ่านเครื่องมือ TextToSpeech ของ Android */
    public class Bridge {
        private volatile float rate = 1.0f;
        private volatile float pitch = 1.0f;

        @JavascriptInterface
        public void setPitch(float p) {
            pitch = Math.max(0.5f, Math.min(1.6f, p));
        }

        @JavascriptInterface
        public void setRate(float r) {
            rate = Math.max(0.5f, Math.min(2.0f, r));
        }

        @JavascriptInterface
        public String speak(String text, String lang) {
            if (tts == null || !ttsReady) {
                return "engine";
            }
            Locale loc = "th".equals(lang) ? new Locale("th", "TH") : Locale.US;
            int ok = tts.isLanguageAvailable(loc);
            if (ok < TextToSpeech.LANG_AVAILABLE) {
                return "nolang";
            }
            tts.setLanguage(loc);
            tts.setSpeechRate(0.92f * rate);
            tts.setPitch(pitch);
            int start = 0;
            int part = 0;
            while (start < text.length()) {
                int end = Math.min(text.length(), start + 400);
                int nl = text.indexOf('\n', start);
                if (nl >= 0 && nl < end) {
                    end = nl + 1;
                } else if (end < text.length()) {
                    int sp = text.lastIndexOf(' ', end);
                    if (sp > start) {
                        end = sp + 1;
                    }
                }
                String piece = text.substring(start, end).trim();
                if (piece.length() > 0) {
                    tts.speak(piece, part == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, null, "nuvex" + part);
                    part++;
                }
                start = end;
            }
            return "ok";
        }

        @JavascriptInterface
        public void fetch(final String id, final String url) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    int code = -1;
                    String body = "";
                    try {
                        if (!url.startsWith("https://")) {
                            throw new IOException("https only");
                        }
                        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                        c.setConnectTimeout(10000);
                        c.setReadTimeout(12000);
                        c.setRequestProperty("User-Agent", "NUVEX/1.0 (Android; personal learning app)");
                        c.setRequestProperty("Accept", "application/json,text/plain,*/*");
                        code = c.getResponseCode();
                        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                        if (in != null) {
                            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = in.read(buf)) > 0 && o.size() < 400000) {
                                o.write(buf, 0, n);
                            }
                            in.close();
                            body = o.toString("UTF-8");
                        }
                    } catch (Exception e) {
                        code = -1;
                        body = "";
                    }
                    final String js = "window.__nvf(" + org.json.JSONObject.quote(id) + "," + code + ","
                            + org.json.JSONObject.quote(body) + ")";
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (web != null) {
                                web.evaluateJavascript(js, null);
                            }
                        }
                    });
                }
            }).start();
        }

        @JavascriptInterface
        public void postAI(final String id, final String endpoint, final String apiKey, final String jsonBody) {
            new Thread(new Runnable() {
                @Override public void run() {
                    int code = -1;
                    String body = "";
                    java.net.HttpURLConnection c = null;
                    try {
                        java.net.URL u = new java.net.URL(endpoint);
                        if (!"https".equalsIgnoreCase(u.getProtocol()) || u.getHost() == null) {
                            throw new IOException("HTTPS endpoint required");
                        }
                        c = (java.net.HttpURLConnection) u.openConnection();
                        c.setRequestMethod("POST");
                        c.setConnectTimeout(15000);
                        c.setReadTimeout(60000);
                        c.setDoOutput(true);
                        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                        c.setRequestProperty("Accept", "application/json");
                        c.setRequestProperty("Authorization", "Bearer " + apiKey);
                        byte[] bytes = jsonBody.getBytes("UTF-8");
                        c.setFixedLengthStreamingMode(bytes.length);
                        java.io.OutputStream os = c.getOutputStream();
                        os.write(bytes);
                        os.flush();
                        os.close();
                        code = c.getResponseCode();
                        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                        if (in != null) {
                            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = in.read(buf)) > 0 && out.size() < 2000000) out.write(buf, 0, n);
                            in.close();
                            body = out.toString("UTF-8");
                        }
                    } catch (Exception e) {
                        code = -1;
                        body = e.getMessage() == null ? "Network request failed" : e.getMessage();
                    } finally {
                        if (c != null) c.disconnect();
                    }
                    final int resultCode = code;
                    final String resultBody = body;
                    final String js = "window.__nuvexAIResponse && window.__nuvexAIResponse("
                            + org.json.JSONObject.quote(id) + "," + resultCode + ","
                            + org.json.JSONObject.quote(resultBody) + ")";
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (web != null) web.evaluateJavascript(js, null);
                        }
                    });
                }
            }).start();
        }

        @JavascriptInterface
        public void translate(final String id, final String text) {
            if (translator == null) {
                translator = com.google.mlkit.nl.translate.Translation.getClient(
                        new com.google.mlkit.nl.translate.TranslatorOptions.Builder()
                                .setSourceLanguage(com.google.mlkit.nl.translate.TranslateLanguage.ENGLISH)
                                .setTargetLanguage(com.google.mlkit.nl.translate.TranslateLanguage.THAI)
                                .build());
            }
            translator.downloadModelIfNeeded()
                    .addOnSuccessListener(new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                        @Override
                        public void onSuccess(Void unused) {
                            translator.translate(text)
                                    .addOnSuccessListener(new com.google.android.gms.tasks.OnSuccessListener<String>() {
                                        @Override
                                        public void onSuccess(String out) {
                                            sendTranslation(id, out);
                                        }
                                    })
                                    .addOnFailureListener(new com.google.android.gms.tasks.OnFailureListener() {
                                        @Override
                                        public void onFailure(Exception e) {
                                            sendTranslation(id, "");
                                        }
                                    });
                        }
                    })
                    .addOnFailureListener(new com.google.android.gms.tasks.OnFailureListener() {
                        @Override
                        public void onFailure(Exception e) {
                            sendTranslation(id, "");
                        }
                    });
        }

        @JavascriptInterface
        public void openBrowser(String url) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    android.content.Intent intent = new android.content.Intent(MainActivity.this, BrowserActivity.class);
                    intent.putExtra("url", url);
                    startActivityForResult(intent, 42);
                }
            });
        }

        @JavascriptInterface
        public void stop() {
            if (tts != null) {
                tts.stop();
                try { tts.speak("", TextToSpeech.QUEUE_FLUSH, null, "nuvex_stop"); } catch (Exception e) {}
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getActionBar() != null) {
            getActionBar().hide();
        }
        getWindow().setStatusBarColor(Color.parseColor("#F6F7FD"));
        getWindow().setNavigationBarColor(Color.parseColor("#F6F7FD"));
        getWindow().getDecorView().setSystemUiVisibility(
                android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                ttsReady = (status == TextToSpeech.SUCCESS);
            }
        });

        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#F6F7FD"));
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#F6F7FD"));
        root.addView(web, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.setOnApplyWindowInsetsListener(new android.view.View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(android.view.View v, android.view.WindowInsets insets) {
                int l = insets.getSystemWindowInsetLeft(), t = insets.getSystemWindowInsetTop();
                int r = insets.getSystemWindowInsetRight(), b = insets.getSystemWindowInsetBottom();
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars = insets.getInsets(
                            android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
                    android.graphics.Insets ime = insets.getInsets(android.view.WindowInsets.Type.ime());
                    l = bars.left; t = bars.top; r = bars.right; b = Math.max(bars.bottom, ime.bottom);
                }
                v.setPadding(l, t, r, b);
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    return android.view.WindowInsets.CONSUMED;
                }
                return insets.consumeSystemWindowInsets();
            }
        });

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        web.addJavascriptInterface(new Bridge(), "NuvexNative");
        web.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, android.webkit.ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;
                try {
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
                    i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(i, PICK_IMAGE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost())) {
                    return false;
                }
                try {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, u));
                } catch (Exception e) {
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (!HOST.equals(u.getHost())) {
                    return null;
                }
                String path = u.getPath();
                if (path == null || path.equals("/")) {
                    path = "/index.html";
                }
                try {
                    InputStream in = getAssets().open(path.substring(1));
                    String mime = path.endsWith(".js") ? "application/javascript"
                            : path.endsWith(".css") ? "text/css"
                            : path.endsWith(".svg") ? "image/svg+xml"
                            : path.endsWith(".html") ? "text/html" : "application/octet-stream";
                    return new WebResourceResponse(mime, "utf-8", in);
                } catch (IOException e) {
                    return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                            null, new ByteArrayInputStream(new byte[0]));
                }
            }
        });
        web.loadUrl("https://" + HOST + "/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
        if (requestCode == 42 && resultCode == RESULT_OK && data != null && web != null) {
            String capture = data.getStringExtra("nuvex_browser_capture");
            if (capture != null && capture.startsWith("data:image/")) {
                String js = "if(window.onNuvexBrowserCapture)window.onNuvexBrowserCapture("
                        + org.json.JSONObject.quote(capture) + ")";
                web.evaluateJavascript(js, null);
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (translator != null) {
            translator.close();
        }
        super.onDestroy();
    }
}
