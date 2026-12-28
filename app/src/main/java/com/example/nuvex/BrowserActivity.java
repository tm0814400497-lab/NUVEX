package com.example.nuvex;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import android.util.Base64;

public class BrowserActivity extends Activity {
    private WebView browser;
    private EditText address;
    private TextView status;
    private int dp(float v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.WHITE);
        LinearLayout bar=new LinearLayout(this); bar.setPadding(dp(8),dp(8),dp(8),dp(6));
        address=new EditText(this); address.setSingleLine(true); address.setHint("https://example.com"); address.setTextSize(14);
        bar.addView(address,new LinearLayout.LayoutParams(0,dp(46),1));
        Button go=btn("ไป"); bar.addView(go);
        root.addView(bar);
        LinearLayout tools=new LinearLayout(this); tools.setPadding(dp(6),0,dp(6),dp(4));
        Button back=btn("‹"), forward=btn("›"), reload=btn("↻"), capture=btn("จับภาพ");
        tools.addView(back,new LinearLayout.LayoutParams(0,dp(42),1)); tools.addView(forward,new LinearLayout.LayoutParams(0,dp(42),1));
        tools.addView(reload,new LinearLayout.LayoutParams(0,dp(42),1)); tools.addView(capture,new LinearLayout.LayoutParams(0,dp(42),1)); root.addView(tools);
        status=new TextView(this); status.setText("NUVEX Browser · หน้าเว็บที่เปิดจะแสดงในแอป"); status.setTextSize(11); status.setPadding(dp(10),dp(3),dp(10),dp(5)); root.addView(status);
        browser=new WebView(this); browser.setBackgroundColor(Color.WHITE);
        WebView.setWebContentsDebuggingEnabled(false);
        browser.getSettings().setJavaScriptEnabled(true); browser.getSettings().setDomStorageEnabled(true);
        android.webkit.CookieManager cookieManager=android.webkit.CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(browser,true);
        browser.getSettings().setLoadsImagesAutomatically(true); browser.getSettings().setSupportZoom(true); browser.getSettings().setBuiltInZoomControls(true); browser.getSettings().setDisplayZoomControls(false);
        browser.addJavascriptInterface(new BrowserBridge(),"NuvexBrowser");
        browser.setWebChromeClient(new WebChromeClient());
        browser.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){ address.setText(url); status.setText("กำลังเปิด: "+url); }
            @Override public void onPageFinished(WebView v,String url){ address.setText(url); status.setText("พร้อม · "+url); }
            @Override public boolean shouldOverrideUrlLoading(WebView v,String url){
                Uri u=Uri.parse(url); String scheme=u.getScheme();
                if("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme)) return false;
                Toast.makeText(BrowserActivity.this,"อนุญาตเฉพาะเว็บไซต์ HTTP/HTTPS",Toast.LENGTH_SHORT).show(); return true;
            }
        });
        root.addView(browser,new LinearLayout.LayoutParams(-1,0,1)); setContentView(root);
        go.setOnClickListener(v->loadAddress()); address.setOnEditorActionListener((v,a,e)->{loadAddress();return true;});
        back.setOnClickListener(v->{if(browser.canGoBack())browser.goBack();});
        forward.setOnClickListener(v->{if(browser.canGoForward())browser.goForward();});
        reload.setOnClickListener(v->browser.reload()); capture.setOnClickListener(v->captureForPage());
        String start=getIntent().getStringExtra("url"); if(start==null||start.trim().isEmpty())start="https://www.google.com";
        address.setText(start); load(start);
    }
    private Button btn(String t){ Button b=new Button(this); b.setText(t); b.setTextSize(12); b.setAllCaps(false); return b; }
    private void loadAddress(){ load(address.getText().toString()); }
    private void load(String raw){
        String u=raw.trim(); if(u.isEmpty())return;
        if(!u.matches("(?i)^https?://.*")) u="https://"+u;
        Uri parsed=Uri.parse(u);
        if(!("http".equalsIgnoreCase(parsed.getScheme())||"https".equalsIgnoreCase(parsed.getScheme()))||parsed.getHost()==null){
            status.setText("URL ไม่ถูกต้อง"); return;
        }
        browser.loadUrl(u);
    }
    public class BrowserBridge {
        @JavascriptInterface public void open(String url){ runOnUiThread(()->load(url)); }
        @JavascriptInterface public void back(){runOnUiThread(()->{if(browser.canGoBack())browser.goBack();});}
        @JavascriptInterface public void forward(){runOnUiThread(()->{if(browser.canGoForward())browser.goForward();});}
        @JavascriptInterface public void reload(){runOnUiThread(()->browser.reload());}
        @JavascriptInterface public void pageText(){
            runOnUiThread(()->browser.evaluateJavascript("(function(){return document.body?document.body.innerText.slice(0,12000):''})()", value->{
                status.setText("อ่านข้อความหน้าเว็บแล้ว · "+Math.min(12000,value==null?0:value.length())+" ตัวอักษร");
            }));
        }
        @JavascriptInterface public void capture(){runOnUiThread(()->captureForPage());}
    }
    private void captureForPage(){
        try{
            int w=browser.getWidth(),h=browser.getHeight(); if(w<1||h<1)return;
            int outW=Math.min(640,w), outH=Math.max(1,(int)(h*(outW/(float)w)));
            Bitmap bmp=Bitmap.createBitmap(outW,outH,Bitmap.Config.RGB_565);
            Canvas c=new Canvas(bmp); c.scale(outW/(float)w,outH/(float)h); browser.draw(c);
            ByteArrayOutputStream out=new ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG,42,out); bmp.recycle();
            String data="data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
            String js="if(window.onNuvexBrowserCapture)window.onNuvexBrowserCapture("+org.json.JSONObject.quote(data)+")";
            browser.evaluateJavascript(js,null);
            android.content.Intent result = new android.content.Intent();
            result.putExtra("nuvex_browser_capture", data);
            setResult(RESULT_OK, result);
            status.setText("ส่งภาพหน้าจอกลับไปยัง NUVEX เพื่อวิเคราะห์");
            finish();
        }catch(Exception e){status.setText("จับภาพไม่สำเร็จ: "+e.getMessage());}
    }
    @Override public void onBackPressed(){if(browser!=null&&browser.canGoBack())browser.goBack();else super.onBackPressed();}
    @Override protected void onPause(){super.onPause();try{android.webkit.CookieManager.getInstance().flush();}catch(Exception ignored){}}
    @Override protected void onDestroy(){if(browser!=null){browser.stopLoading();browser.destroy();}super.onDestroy();}
}
