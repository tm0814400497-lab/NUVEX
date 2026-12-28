package com.example.nuvex;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.UUID;
import android.util.Base64;

/**
 * NUVEX AI Browser: one-screen browser + ChatAI workspace.
 * Portrait: browser above, ChatAI below. Landscape: browser left, ChatAI right.
 */
public class BrowserActivity extends Activity {
    private WebView browser;
    private FrameLayout browserFrame;
    private TextView browserLockOverlay;
    private EditText address, prompt, apiKey, model;
    private TextView status, transcript;
    private Spinner provider;
    private LinearLayout chatLog;
    private String endpoint = "https://api.openai.com/v1";
    private String modelName = "gpt-4o-mini";
    private String key = "";
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean busy = false;
    private BrowserMcpServer mcpServer;
    private String mcpToken = "";

    private int dp(float v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    private Button btn(String t){ Button b=new Button(this); b.setText(t); b.setTextSize(12); b.setAllCaps(false); return b; }
    private TextView label(String t){ TextView v=new TextView(this); v.setText(t); v.setTextSize(12); v.setTextColor(Color.rgb(90,96,115)); return v; }

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(246,247,253));
        getWindow().setNavigationBarColor(Color.rgb(246,247,253));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        buildWorkspace();
        String start=getIntent().getStringExtra("url");
        if(start==null||start.trim().isEmpty()) start="https://www.google.com";
        address.setText(start);
        load(start);
    }

    private void buildWorkspace(){
        LinearLayout root=new LinearLayout(this); root.setOrientation(isLandscape()?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL); root.setBackgroundColor(Color.rgb(246,247,253));
        LinearLayout browserPane=new LinearLayout(this); browserPane.setOrientation(LinearLayout.VERTICAL); browserPane.setBackgroundColor(Color.WHITE);
        LinearLayout nav=new LinearLayout(this); nav.setGravity(Gravity.CENTER_VERTICAL); nav.setPadding(dp(6),dp(4),dp(6),dp(4));
        address=new EditText(this); address.setSingleLine(true); address.setTextSize(13); address.setHint("ค้นหาเว็บหรือใส่ URL"); address.setImeOptions(EditorInfo.IME_ACTION_GO);
        nav.addView(address,new LinearLayout.LayoutParams(0,dp(44),1));
        Button go=btn("ไป"); nav.addView(go);
        browserPane.addView(nav);
        LinearLayout tools=new LinearLayout(this); tools.setPadding(dp(4),0,dp(4),0);
        Button back=btn("‹"), forward=btn("›"), reload=btn("↻"), capture=btn("ภาพ");
        tools.addView(back,new LinearLayout.LayoutParams(0,dp(38),1)); tools.addView(forward,new LinearLayout.LayoutParams(0,dp(38),1));
        tools.addView(reload,new LinearLayout.LayoutParams(0,dp(38),1)); tools.addView(capture,new LinearLayout.LayoutParams(0,dp(38),1));
        browserPane.addView(tools);
        status=label("NUVEX Browser พร้อมใช้งาน"); status.setPadding(dp(9),dp(3),dp(9),dp(4)); browserPane.addView(status);
        browser=new WebView(this); browser.setBackgroundColor(Color.WHITE);
        browser.getSettings().setJavaScriptEnabled(true); browser.getSettings().setDomStorageEnabled(true);
        browser.getSettings().setLoadsImagesAutomatically(true); browser.getSettings().setSupportZoom(true);
        browser.getSettings().setBuiltInZoomControls(true); browser.getSettings().setDisplayZoomControls(false);
        android.webkit.CookieManager cm=android.webkit.CookieManager.getInstance(); cm.setAcceptCookie(true); cm.setAcceptThirdPartyCookies(browser,true);
        browser.addJavascriptInterface(new BrowserBridge(),"NuvexBrowser");
        browser.setWebChromeClient(new WebChromeClient());
        browser.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView v,String u,Bitmap icon){ address.setText(u); status.setText("กำลังเปิด "+u); }
            @Override public void onPageFinished(WebView v,String u){ address.setText(u); status.setText("พร้อม · "+u); }
            @Override public boolean shouldOverrideUrlLoading(WebView v,String u){
                Uri x=Uri.parse(u); String s=x.getScheme();
                return !("http".equalsIgnoreCase(s)||"https".equalsIgnoreCase(s));
            }
        });
        browserPane.addView(browser,new LinearLayout.LayoutParams(-1,0,1));
        browserFrame=new FrameLayout(this);
        browserFrame.addView(browserPane,new FrameLayout.LayoutParams(-1,-1));
        browserLockOverlay=new TextView(this);
        browserLockOverlay.setText("NUVEX AI กำลังควบคุมเว็บไซต์\\nกรุณารอสักครู่…");
        browserLockOverlay.setTextColor(Color.WHITE); browserLockOverlay.setTextSize(16); browserLockOverlay.setGravity(Gravity.CENTER);
        browserLockOverlay.setTypeface(null,1); browserLockOverlay.setBackgroundColor(0xCC172033);
        browserLockOverlay.setVisibility(View.GONE); browserLockOverlay.setClickable(true); browserLockOverlay.setFocusable(true);
        browserFrame.addView(browserLockOverlay,new FrameLayout.LayoutParams(-1,-1));
        go.setOnClickListener(v->loadAddress()); address.setOnEditorActionListener((v,a,e)->{loadAddress();return true;});
        back.setOnClickListener(v->{if(browser.canGoBack())browser.goBack();});
        forward.setOnClickListener(v->{if(browser.canGoForward())browser.goForward();});
        reload.setOnClickListener(v->browser.reload()); capture.setOnClickListener(v->askAIAboutPage());

        LinearLayout aiPane=new LinearLayout(this); aiPane.setOrientation(LinearLayout.VERTICAL); aiPane.setPadding(dp(9),dp(7),dp(9),dp(7)); aiPane.setBackgroundColor(Color.rgb(248,249,253));
        LinearLayout heading=new LinearLayout(this); heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=new TextView(this); title.setText("NUVEX · ChatAI"); title.setTextColor(Color.rgb(31,37,58)); title.setTextSize(16); title.setTypeface(null,1);
        heading.addView(title,new LinearLayout.LayoutParams(0,dp(34),1));
        Button settings=btn("AI Model"); heading.addView(settings); Button mcp=btn("MCP Server"); heading.addView(mcp); Button close=btn("ปิด"); heading.addView(close); aiPane.addView(heading);
        TextView hint=label("สั่งให้ AI อ่านและช่วยควบคุมเว็บไซต์ในหน้าต่างเดียวกัน"); aiPane.addView(hint);
        ScrollView scroll=new ScrollView(this); chatLog=new LinearLayout(this); chatLog.setOrientation(LinearLayout.VERTICAL); chatLog.setPadding(dp(3),dp(5),dp(3),dp(5));
        addMessage("NUVEX","เปิดเว็บไซต์แล้วพิมพ์คำสั่งได้ เช่น “สรุปหน้านี้”, “ค้นหาคำว่า…”, “คลิกลิงก์…”");
        scroll.addView(chatLog); aiPane.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout entry=new LinearLayout(this); entry.setGravity(Gravity.CENTER_VERTICAL);
        prompt=new EditText(this); prompt.setTextSize(14); prompt.setMinLines(1); prompt.setMaxLines(3); prompt.setHint("สั่งงานเว็บไซต์หรือถาม AI…"); prompt.setImeOptions(EditorInfo.IME_ACTION_SEND);
        entry.addView(prompt,new LinearLayout.LayoutParams(0,dp(48),1)); Button send=btn("ส่ง"); entry.addView(send); aiPane.addView(entry);
        send.setOnClickListener(v->sendPrompt()); prompt.setOnEditorActionListener((v,a,e)->{sendPrompt();return true;});
        settings.setOnClickListener(v->showAISettings()); mcp.setOnClickListener(v->showMcpDialog()); close.setOnClickListener(v->finish());

        boolean landscape=isLandscape();
        if(landscape){
            root.addView(browserFrame,new LinearLayout.LayoutParams(0,-1,0.62f));
            root.addView(aiPane,new LinearLayout.LayoutParams(0,-1,0.38f));
        }else{
            root.addView(browserFrame,new LinearLayout.LayoutParams(-1,0,0.60f));
            root.addView(aiPane,new LinearLayout.LayoutParams(-1,0,0.40f));
        }
        setContentView(root);
    }

    private void setBrowserLocked(boolean locked){
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper()){
            applyBrowserLock(locked); return;
        }
        java.util.concurrent.CountDownLatch latch=new java.util.concurrent.CountDownLatch(1);
        runOnUiThread(()->{try{applyBrowserLock(locked);}finally{latch.countDown();}});
        try{latch.await(3,java.util.concurrent.TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
    }
    private void applyBrowserLock(boolean locked){
        if(browserLockOverlay==null)return;
        browserLockOverlay.setVisibility(locked?View.VISIBLE:View.GONE);
        browserLockOverlay.setText(locked?"NUVEX AI กำลังควบคุมเว็บไซต์\\nกรุณารอสักครู่…":"");
        if(status!=null)status.setText(locked?"AI กำลังทำงาน · เว็บไซต์ถูกล็อก":"พร้อมให้คุณควบคุมเว็บไซต์");
    }
    private boolean isLandscape(){ return getResources().getConfiguration().orientation==2; }
    private void addMessage(String who,String text){
        TextView t=new TextView(this); t.setText(who+"\n"+text); t.setTextSize(13); t.setTextColor(Color.rgb(35,40,58));
        t.setBackgroundColor(who.equals("คุณ")?Color.rgb(232,237,251):Color.WHITE);
        t.setPadding(dp(10),dp(8),dp(10),dp(8)); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,dp(3),0,dp(3)); chatLog.addView(t,lp);
    }
    private void loadAddress(){ load(address.getText().toString()); }
    private void load(String raw){
        String u=raw.trim(); if(u.isEmpty())return;
        if(!u.matches("(?i)^https?://.*")) u=u.contains(" ")?"https://www.google.com/search?q="+Uri.encode(u):"https://"+u;
        Uri p=Uri.parse(u);
        if(p.getHost()==null||!("https".equalsIgnoreCase(p.getScheme())||"http".equalsIgnoreCase(p.getScheme()))){status.setText("URL ไม่ถูกต้อง");return;}
        browser.loadUrl(u);
    }
    private void showAISettings(){
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(12),dp(8),dp(12),dp(4));
        provider=new Spinner(this);
        String[] names={"OpenAI / ChatGPT API","Google Gemini API","OpenRouter","Groq","DeepSeek","Custom OpenAI-compatible"};
        provider.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,names)); box.addView(provider);
        EditText ep=new EditText(this); ep.setSingleLine(true); ep.setHint("API Endpoint"); ep.setText(endpoint); box.addView(ep);
        model=new EditText(this); model.setSingleLine(true); model.setHint("Model ID"); model.setText(modelName); box.addView(model);
        apiKey=new EditText(this); apiKey.setSingleLine(true); apiKey.setHint("API Key (เก็บไว้ในหน่วยความจำขณะเปิดหน้านี้)"); apiKey.setInputType(129); box.addView(apiKey);
        provider.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> p){}
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){
                String[] eps={"https://api.openai.com/v1","https://generativelanguage.googleapis.com/v1beta/openai","https://openrouter.ai/api/v1","https://api.groq.com/openai/v1","https://api.deepseek.com/v1",""};
                String[] ms={"gpt-4o-mini","gemini-2.5-flash","","","",""};
                ep.setText(eps[pos]); if(!ms[pos].isEmpty())model.setText(ms[pos]);
            }
        });
        new AlertDialog.Builder(this).setTitle("เชื่อมต่อ AI Model").setView(box)
            .setPositiveButton("บันทึก", (d,w)->{
                endpoint=ep.getText().toString().trim(); modelName=model.getText().toString().trim(); key=apiKey.getText().toString().trim();
                addMessage("ระบบ",key.isEmpty()?"ยังไม่ได้ใส่ API Key":"ตั้งค่า "+modelName+" แล้ว (คีย์อยู่ในหน่วยความจำของหน้านี้)");
            }).setNegativeButton("ยกเลิก",null).show();
    }
    private void sendPrompt(){
        if(busy)return; String q=prompt.getText().toString().trim(); if(q.isEmpty())return; prompt.setText(""); addMessage("คุณ",q);
        if(key.isEmpty()){addMessage("NUVEX","กรุณากด AI Model แล้วเลือกผู้ให้บริการ ใส่ API Key และชื่อโมเดลก่อนครับ");return;}
        busy=true; setBrowserLocked(true); worker.execute(()->{
            try{
                String page=readPageText();
                String answer=askModel(q,page,null);
                JSONObject action=null;
                try{
                    String raw=answer.trim(); int a=raw.indexOf("{"), z=raw.lastIndexOf("}");
                    if(a>=0&&z>a)action=new JSONObject(raw.substring(a,z+1));
                }catch(Exception ignored){}
                if(action!=null && action.has("action")){
                    String result=executeAction(action);
                    answer=action.optString("message","ดำเนินการบนเว็บไซต์แล้ว")+"\n"+result;
                }
                final String out=answer;
                runOnUiThread(()->{addMessage("NUVEX",out);busy=false;setBrowserLocked(false);});
            }catch(Exception e){final String err=e.getMessage()==null?"เชื่อมต่อ AI ไม่สำเร็จ":e.getMessage();runOnUiThread(()->{addMessage("ระบบ",err);busy=false;setBrowserLocked(false);});}
        });
    }
    private String readPageText() throws Exception {
        final Object lock=new Object(); final String[] result={""}; final boolean[] done={false};
        runOnUiThread(()->browser.evaluateJavascript("(function(){return document.body?document.body.innerText.slice(0,10000):''})()",v->{synchronized(lock){result[0]=v==null?"":v;done[0]=true;lock.notifyAll();}}));
        synchronized(lock){if(!done[0])lock.wait(4000);} return result[0];
    }
    private String askModel(String q,String page,String image) throws Exception{
        String system="You are NUVEX Browser Agent. You can inspect the current web page and help the user. If a browser action is requested, return ONLY one JSON object: {\"action\":\"click_text|type|scroll|open|back|forward|reload|none\",\"text\":\"...\",\"url\":\"...\",\"message\":\"Thai status\"}. click_text clicks a visible element by its displayed text. type fills the first visible text input or textarea with text. scroll uses text as direction up/down. open uses url. Never submit payments, purchases, account deletion, security changes, or other consequential actions. Ask the user instead. If no action is needed, answer normally in Thai. Page text follows.";
        JSONArray messages=new JSONArray();
        messages.put(new JSONObject().put("role","system").put("content",system+"\nPAGE TEXT:\n"+page));
        JSONObject user=new JSONObject().put("role","user");
        if(image!=null){
            JSONArray parts=new JSONArray(); parts.put(new JSONObject().put("type","text").put("text",q));
            parts.put(new JSONObject().put("type","image_url").put("image_url",new JSONObject().put("url",image)));
            user.put("content",parts);
        }else user.put("content",q);
        messages.put(user);
        JSONObject body=new JSONObject().put("model",modelName).put("messages",messages).put("temperature",0.2);
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint.replaceAll("/+$","")+"/chat/completions").openConnection();
        c.setRequestMethod("POST"); c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setDoOutput(true);
        c.setRequestProperty("Content-Type","application/json"); c.setRequestProperty("Authorization","Bearer "+key);
        OutputStream os=c.getOutputStream(); os.write(body.toString().getBytes("UTF-8")); os.close();
        int code=c.getResponseCode(); InputStream in=code>=400?c.getErrorStream():c.getInputStream();
        ByteArrayOutputStream out=new ByteArrayOutputStream(); if(in!=null){byte[] b=new byte[8192];int n;while((n=in.read(b))>0&&out.size()<1000000)out.write(b,0,n);in.close();}
        String raw=out.toString("UTF-8"); c.disconnect();
        JSONObject response=new JSONObject(raw);
        if(code<200||code>=300)throw new Exception(response.optJSONObject("error")!=null?response.optJSONObject("error").optString("message","HTTP "+code):"HTTP "+code);
        return response.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content","");
    }
    private String executeAction(JSONObject a) throws Exception{
        String action=a.optString("action","none"), text=a.optString("text",""), url=a.optString("url","");
        String js;
        if("open".equals(action)){runOnUiThread(()->load(url));return "เปิด "+url;}
        if("back".equals(action)){runOnUiThread(()->{if(browser.canGoBack())browser.goBack();});return "ย้อนกลับแล้ว";}
        if("forward".equals(action)){runOnUiThread(()->{if(browser.canGoForward())browser.goForward();});return "ไปข้างหน้าแล้ว";}
        if("reload".equals(action)){runOnUiThread(()->browser.reload());return "โหลดหน้าใหม่แล้ว";}
        if("scroll".equals(action)){js="window.scrollBy({top:"+(text.equalsIgnoreCase("up")?-650:650)+",behavior:'smooth'});'scrolled'";}
        else if("click_text".equals(action)){js="(function(){let t="+JSONObject.quote(text)+".toLowerCase();let es=[...document.querySelectorAll('a,button,[role=button],input[type=button],input[type=submit]')];let e=es.find(x=>(x.innerText||x.value||x.getAttribute('aria-label')||'').trim().toLowerCase().includes(t));if(e){e.click();return 'clicked';}return 'ไม่พบปุ่มหรือลิงก์ข้อความนี้';})()";}
        else if("type".equals(action)){js="(function(){let e=[...document.querySelectorAll('input:not([type=hidden]),textarea,[contenteditable=true]')].find(x=>x.offsetWidth&&x.offsetHeight&&!x.disabled);if(!e)return 'ไม่พบช่องกรอกข้อความ';e.focus();let v="+JSONObject.quote(text)+";if(e.isContentEditable)e.innerText=v;else{let p=Object.getPrototypeOf(e),d=Object.getOwnPropertyDescriptor(p,'value');if(d&&d.set)d.set.call(e,v);else e.value=v;}e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));return 'พิมพ์ข้อความแล้ว (ยังไม่กดส่ง)';})()";}
        else return "ไม่มีคำสั่งควบคุมหน้าเว็บ";
        final String script=js; final Object lock=new Object(); final String[] result={""}; final boolean[] done={false};
        runOnUiThread(()->browser.evaluateJavascript(script,v->{synchronized(lock){result[0]=v==null?"":v;done[0]=true;lock.notifyAll();}}));
        synchronized(lock){if(!done[0])lock.wait(5000);} return result[0];
    }
    private void askAIAboutPage(){
        if(key.isEmpty()){addMessage("NUVEX","ตั้งค่า AI Model ก่อน แล้วกดจับภาพอีกครั้งครับ");return;}
        busy=true; setBrowserLocked(true); worker.execute(()->{
            try{
                final Bitmap[] shot={null}; final Object lock=new Object(); final boolean[] done={false};
                runOnUiThread(()->{int w=browser.getWidth(),h=browser.getHeight();if(w>0&&h>0){shot[0]=Bitmap.createBitmap(w,h,Bitmap.Config.RGB_565);browser.draw(new Canvas(shot[0]));}synchronized(lock){done[0]=true;lock.notifyAll();}});
                synchronized(lock){if(!done[0])lock.wait(4000);}
                if(shot[0]==null)throw new Exception("จับภาพหน้าเว็บไม่ได้");
                ByteArrayOutputStream out=new ByteArrayOutputStream();shot[0].compress(Bitmap.CompressFormat.JPEG,55,out);shot[0].recycle();
                String data="data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
                String answer=askModel("วิเคราะห์ภาพหน้าเว็บไซต์นี้ บอกว่ามีอะไรและผู้ใช้ควรทำอย่างไร",readPageText(),data);
                runOnUiThread(()->{addMessage("NUVEX",answer);busy=false;setBrowserLocked(false);});
            }catch(Exception e){runOnUiThread(()->{addMessage("ระบบ",e.getMessage());busy=false;setBrowserLocked(false);});}
        });
    }

    private String mcpEndpoint = "";

    private android.graphics.drawable.GradientDrawable rounded(int color,int radiusDp,int strokeColor){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radiusDp));
        if(strokeColor!=0)d.setStroke(dp(1),strokeColor);
        return d;
    }

    private void styleMcpButton(Button button,boolean primary){
        button.setAllCaps(false); button.setTextSize(13); button.setTypeface(null,1);
        button.setTextColor(primary?Color.WHITE:Color.rgb(35,48,75));
        button.setPadding(dp(14),dp(11),dp(14),dp(11));
        button.setBackground(rounded(primary?Color.rgb(47,91,235):Color.WHITE,14,
            primary?0:Color.rgb(220,226,239)));
        if(android.os.Build.VERSION.SDK_INT>=21)button.setElevation(dp(primary?2:0));
    }

    private void showMcpDialog(){
        int ink=Color.rgb(28,38,62), muted=Color.rgb(111,121,145);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(10),dp(16),dp(12));
        root.setBackgroundColor(Color.rgb(245,247,252));

        LinearLayout hero=new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(18),dp(17),dp(18),dp(17));
        hero.setBackground(rounded(Color.rgb(25,39,75),20,0));
        TextView brand=new TextView(this); brand.setText("NUVEX CONNECT");
        brand.setTextColor(Color.rgb(164,190,255)); brand.setTextSize(10); brand.setLetterSpacing(0.12f);
        brand.setTypeface(null,1);
        TextView headline=new TextView(this); headline.setText("Browser MCP");
        headline.setTextColor(Color.WHITE); headline.setTextSize(22); headline.setTypeface(null,1);
        TextView sub=new TextView(this); sub.setText("เชื่อมต่อ AI ภายนอกเข้ากับ Browser ของ NUVEX");
        sub.setTextColor(Color.rgb(211,220,241)); sub.setTextSize(12);
        hero.addView(brand); hero.addView(headline);
        LinearLayout.LayoutParams subLp=new LinearLayout.LayoutParams(-1,-2); subLp.topMargin=dp(4); hero.addView(sub,subLp);
        root.addView(hero);

        LinearLayout statusCard=new LinearLayout(this);
        statusCard.setGravity(Gravity.CENTER_VERTICAL); statusCard.setPadding(dp(14),dp(12),dp(14),dp(12));
        statusCard.setBackground(rounded(Color.WHITE,16,Color.rgb(229,233,243)));
        LinearLayout statusTexts=new LinearLayout(this); statusTexts.setOrientation(LinearLayout.VERTICAL);
        TextView statusTitle=new TextView(this); statusTitle.setText("สถานะเซิร์ฟเวอร์"); statusTitle.setTextColor(muted); statusTitle.setTextSize(11);
        TextView state=new TextView(this); state.setTextSize(14); state.setTextColor(ink); state.setTypeface(null,1);
        statusTexts.addView(statusTitle); statusTexts.addView(state);
        statusCard.addView(statusTexts,new LinearLayout.LayoutParams(0,-2,1));
        TextView dot=new TextView(this); dot.setText("●"); dot.setTextSize(20); dot.setTextColor(Color.rgb(145,153,170));
        statusCard.addView(dot);
        LinearLayout.LayoutParams statusLp=new LinearLayout.LayoutParams(-1,-2); statusLp.topMargin=dp(12); root.addView(statusCard,statusLp);

        LinearLayout endpointCard=new LinearLayout(this);
        endpointCard.setOrientation(LinearLayout.VERTICAL); endpointCard.setPadding(dp(14),dp(13),dp(14),dp(13));
        endpointCard.setBackground(rounded(Color.WHITE,16,Color.rgb(229,233,243)));
        TextView endpointLabel=new TextView(this); endpointLabel.setText("MCP ENDPOINT"); endpointLabel.setTextColor(muted); endpointLabel.setTextSize(10); endpointLabel.setTypeface(null,1);
        TextView endpointView=new TextView(this); endpointView.setTextIsSelectable(true); endpointView.setTextSize(13); endpointView.setTextColor(ink); endpointView.setTypeface(android.graphics.Typeface.MONOSPACE,0);
        endpointView.setPadding(0,dp(8),0,dp(8));
        endpointCard.addView(endpointLabel); endpointCard.addView(endpointView);
        root.addView(endpointCard,topMargin(dp(10)));

        LinearLayout tokenCard=new LinearLayout(this);
        tokenCard.setOrientation(LinearLayout.VERTICAL); tokenCard.setPadding(dp(14),dp(13),dp(14),dp(13));
        tokenCard.setBackground(rounded(Color.WHITE,16,Color.rgb(229,233,243)));
        TextView tokenLabel=new TextView(this); tokenLabel.setText("ACCESS TOKEN"); tokenLabel.setTextColor(muted); tokenLabel.setTextSize(10); tokenLabel.setTypeface(null,1);
        TextView tokenView=new TextView(this); tokenView.setTextIsSelectable(true); tokenView.setTextSize(11); tokenView.setTextColor(ink); tokenView.setTypeface(android.graphics.Typeface.MONOSPACE,0);
        tokenView.setPadding(0,dp(8),0,dp(2));
        tokenCard.addView(tokenLabel); tokenCard.addView(tokenView);
        root.addView(tokenCard,topMargin(dp(9)));

        TextView note=new TextView(this);
        note.setText("หมายเหตุ: ตอนนี้เชื่อมต่อได้ในเครือข่ายเดียวกันก่อน หากต้องการเชื่อมจากอินเทอร์เน็ตภายนอก ต้องตั้งค่า Secure Relay เพิ่มเติม");
        note.setTextColor(muted); note.setTextSize(11); note.setPadding(dp(3),dp(10),dp(3),dp(5));
        root.addView(note);

        Button startStop=btn("เปิด MCP Server"); styleMcpButton(startStop,true);
        Button copyUrl=btn("คัดลอกลิงก์ MCP"); styleMcpButton(copyUrl,false);
        Button copyConfig=btn("คัดลอกข้อมูลเชื่อมต่อ"); styleMcpButton(copyConfig,false);
        LinearLayout actions=new LinearLayout(this); actions.setOrientation(LinearLayout.VERTICAL);
        actions.addView(startStop,new LinearLayout.LayoutParams(-1,dp(48)));
        actions.addView(copyUrl,topMargin(dp(8)));
        actions.addView(copyConfig,topMargin(dp(8)));
        root.addView(actions,topMargin(dp(8)));

        ScrollView scroller=new ScrollView(this); scroller.setFillViewport(true); scroller.addView(root);
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle(" ")
            .setView(scroller)
            .setNegativeButton("เสร็จสิ้น",null)
            .create();

        Runnable refresh=()->{
            boolean active=mcpServer!=null && mcpServer.isRunning();
            state.setText(active?"กำลังทำงาน · พร้อมรับการเชื่อมต่อ":"ปิดอยู่ · ยังไม่มีการเชื่อมต่อ");
            state.setTextColor(active?Color.rgb(24,139,86):ink);
            dot.setTextColor(active?Color.rgb(24,174,105):Color.rgb(145,153,170));
            endpointView.setText(active?mcpEndpoint:"กด “เปิด MCP Server” เพื่อสร้าง Endpoint");
            tokenView.setText(active?mcpToken:"Token จะถูกสร้างเมื่อเปิดเซิร์ฟเวอร์");
            startStop.setText(active?"ปิด MCP Server":"เปิด MCP Server");
            copyUrl.setEnabled(active); copyConfig.setEnabled(active);
            copyUrl.setAlpha(active?1f:0.45f); copyConfig.setAlpha(active?1f:0.45f);
        };

        startStop.setOnClickListener(v->{
            if(mcpServer!=null && mcpServer.isRunning()){
                mcpServer.stop(); mcpServer=null; mcpEndpoint=""; mcpToken="";
                refresh.run(); Toast.makeText(this,"ปิด MCP Server แล้ว",Toast.LENGTH_SHORT).show();
            }else{
                try{
                    mcpToken=UUID.randomUUID().toString().replace("-","");
                    mcpServer=new BrowserMcpServer(mcpToken,8765,(name,args)->handleMcpTool(name,args));
                    mcpServer.start();
                    String ip=findLocalIpv4(); if(ip==null)ip="127.0.0.1";
                    mcpEndpoint="http://"+ip+":8765/mcp";
                    refresh.run(); Toast.makeText(this,"เปิด MCP Server แล้ว",Toast.LENGTH_SHORT).show();
                }catch(Exception e){
                    if(mcpServer!=null){mcpServer.stop();mcpServer=null;}
                    mcpToken="";mcpEndpoint="";refresh.run();
                    new AlertDialog.Builder(this).setTitle("เปิด MCP ไม่สำเร็จ")
                        .setMessage(e.getMessage()==null?"ไม่สามารถเริ่ม MCP Server ได้":e.getMessage())
                        .setPositiveButton("ตกลง",null).show();
                }
            }
        });
        copyUrl.setOnClickListener(v->{if(!mcpEndpoint.isEmpty())copyToClipboard("NUVEX MCP Endpoint",mcpEndpoint);});
        copyConfig.setOnClickListener(v->{
            if(mcpEndpoint.isEmpty()||mcpToken.isEmpty())return;
            copyToClipboard("NUVEX MCP Connection","MCP Server URL: "+mcpEndpoint+"\nAuthorization: Bearer "+mcpToken+"\nTransport: Streamable HTTP");
        });
        refresh.run(); dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(24),dp(460)),-2);
        }
    }

    private LinearLayout.LayoutParams topMargin(int margin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=margin; return lp;
    }

    private String findLocalIpv4(){
        try{
            java.util.Enumeration<java.net.NetworkInterface> nets=java.net.NetworkInterface.getNetworkInterfaces();
            while(nets.hasMoreElements()){
                java.net.NetworkInterface ni=nets.nextElement();
                if(!ni.isUp()||ni.isLoopback())continue;
                java.util.Enumeration<java.net.InetAddress> addrs=ni.getInetAddresses();
                while(addrs.hasMoreElements()){
                    java.net.InetAddress a=addrs.nextElement();
                    if(!a.isLoopbackAddress() && !a.isLinkLocalAddress() && a instanceof java.net.Inet4Address)
                        return a.getHostAddress();
                }
            }
        }catch(Exception ignored){}
        return null;
    }

    private void copyToClipboard(String label,String value){
        android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText(label,value));
        Toast.makeText(this,"คัดลอกแล้ว",Toast.LENGTH_SHORT).show();
    }

    private JSONObject mcpText(String text)throws Exception{
        return new JSONObject().put("content",new JSONArray().put(new JSONObject().put("type","text").put("text",text)));
    }
    private JSONObject handleMcpTool(String name,JSONObject args)throws Exception{
        setBrowserLocked(true);
        try{return handleMcpToolUnlocked(name,args);}finally{setBrowserLocked(false);}
    }
    private JSONObject handleMcpToolUnlocked(String name,JSONObject args)throws Exception{
        if("browser_read_page".equals(name)){
            return mcpText("URL: "+browser.getUrl()+"\n\n"+readPageText());
        }
        if("browser_screenshot".equals(name)){
            final Bitmap[] shot={null};final Object lock=new Object();final boolean[] done={false};
            runOnUiThread(()->{try{int w=browser.getWidth(),h=browser.getHeight();if(w>0&&h>0){shot[0]=Bitmap.createBitmap(w,h,Bitmap.Config.RGB_565);browser.draw(new Canvas(shot[0]));}}finally{synchronized(lock){done[0]=true;lock.notifyAll();}}});
            synchronized(lock){if(!done[0])lock.wait(8000);}
            if(shot[0]==null)throw new Exception("จับภาพหน้าเว็บไม่ได้");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();shot[0].compress(Bitmap.CompressFormat.JPEG,60,bytes);shot[0].recycle();
            String b64=Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP);
            return new JSONObject().put("content",new JSONArray().put(new JSONObject().put("type","image").put("mimeType","image/jpeg").put("data",b64)));
        }
        if("browser_navigate".equals(name)){
            String url=args.optString("url","").trim();
            if(!(url.startsWith("https://")||url.startsWith("http://")))throw new Exception("อนุญาตเฉพาะ URL แบบ HTTP หรือ HTTPS");
            runOnUiThread(()->load(url));return mcpText("กำลังเปิดเว็บไซต์: "+url);
        }
        if("browser_click_text".equals(name)){
            String t=args.optString("text","").trim();
            String low=t.toLowerCase(java.util.Locale.ROOT);
            String[] blocked={"ซื้อ","ชำระ","จ่ายเงิน","ลบ","ยืนยันการลบ","สั่งซื้อ","purchase","checkout","payment","pay now","delete account","confirm"};
            for(String word:blocked)if(low.contains(word))throw new Exception("คำสั่งนี้ต้องให้ผู้ใช้ดำเนินการเอง ไม่อนุญาตให้ MCP กดปุ่มที่อาจทำรายการสำคัญ");
            String result=executeAction(new JSONObject().put("action","click_text").put("text",t));
            return mcpText(result);
        }
        if("browser_type_text".equals(name)){
            String result=executeAction(new JSONObject().put("action","type").put("text",args.optString("text","")));
            return mcpText(result+" (ไม่ได้ส่งแบบฟอร์ม)");
        }
        if("browser_scroll".equals(name)){
            String direction=args.optString("direction","down");
            String result=executeAction(new JSONObject().put("action","scroll").put("text","up".equalsIgnoreCase(direction)?"up":"down"));
            return mcpText(result);
        }
        if("browser_back".equals(name)||"browser_forward".equals(name)||"browser_reload".equals(name)){
            String action="browser_back".equals(name)?"back":"browser_forward".equals(name)?"forward":"reload";
            return mcpText(executeAction(new JSONObject().put("action",action)));
        }
        throw new Exception("ไม่พบ MCP tool: "+name);
    }

    public class BrowserBridge {
        @JavascriptInterface public void open(String url){runOnUiThread(()->load(url));}
        @JavascriptInterface public void back(){runOnUiThread(()->{if(browser.canGoBack())browser.goBack();});}
        @JavascriptInterface public void forward(){runOnUiThread(()->{if(browser.canGoForward())browser.goForward();});}
        @JavascriptInterface public void reload(){runOnUiThread(()->browser.reload());}
    }
    @Override public void onBackPressed(){if(browser!=null&&browser.canGoBack())browser.goBack();else super.onBackPressed();}
    @Override protected void onPause(){super.onPause();try{android.webkit.CookieManager.getInstance().flush();}catch(Exception ignored){}}
    @Override protected void onDestroy(){if(mcpServer!=null){mcpServer.stop();mcpServer=null;}worker.shutdownNow();if(browser!=null){browser.stopLoading();browser.destroy();}super.onDestroy();}
}
