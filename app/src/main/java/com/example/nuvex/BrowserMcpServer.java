package com.example.nuvex;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Minimal stateless MCP Streamable-HTTP server for the active NUVEX browser tab. */
public final class BrowserMcpServer {
    public interface Handler { JSONObject call(String name, JSONObject args) throws Exception; }
    private final Handler handler;
    private final String token;
    private final int port;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private ServerSocket socket;
    private Thread thread;

    public BrowserMcpServer(String token, int port, Handler handler) {
        this.token=token; this.port=port; this.handler=handler;
    }
    public synchronized void start() throws IOException {
        if(running.get()) return;
        socket=new ServerSocket();
        socket.setReuseAddress(true);
        socket.bind(new InetSocketAddress("0.0.0.0",port),8);
        running.set(true);
        thread=new Thread(this::serve,"NUVEX-MCP-HTTP");
        thread.setDaemon(true); thread.start();
    }
    public synchronized void stop() {
        running.set(false);
        try { if(socket!=null) socket.close(); } catch(Exception ignored) {}
        socket=null;
    }
    public boolean isRunning(){ return running.get(); }

    private void serve(){
        while(running.get()){
            try{
                Socket client=socket.accept();
                client.setSoTimeout(15000);
                Thread t=new Thread(()->handle(client),"NUVEX-MCP-client");
                t.setDaemon(true); t.start();
            }catch(Exception e){ if(running.get()) android.util.Log.w("NUVEX-MCP","accept",e); }
        }
    }
    private void handle(Socket client){
        try(Socket c=client){
            InputStream in=new BufferedInputStream(c.getInputStream());
            OutputStream out=c.getOutputStream();
            ByteArrayOutputStream headerBytes=new ByteArrayOutputStream();
            int state=0, ch;
            while(headerBytes.size()<16384 && (ch=in.read())!=-1){
                headerBytes.write(ch);
                if((state==0&&ch==13)||(state==2&&ch==13))state++;
                else if((state==1&&ch==10)||(state==3&&ch==10))state++;
                else state=(ch==13?1:0);
                if(state==4)break;
            }
            if(state!=4) return;
            String headerText=headerBytes.toString("ISO-8859-1");
            String[] lines=headerText.split("\\r\\n");
            String[] first=lines[0].split(" ");
            String method=first.length>0?first[0]:"";
            String path=first.length>1?first[1]:"";
            int length=0; String auth="";
            for(int i=1;i<lines.length;i++){
                int p=lines[i].indexOf(':'); if(p<0)continue;
                String k=lines[i].substring(0,p).trim().toLowerCase();
                String v=lines[i].substring(p+1).trim();
                if(k.equals("content-length"))length=Integer.parseInt(v);
                if(k.equals("authorization"))auth=v;
            }
            if(!"/mcp".equals(path)){send(out,404,new JSONObject().put("error","Not found"));return;}
            if(!("Bearer "+token).equals(auth)){send(out,401,new JSONObject().put("error","Unauthorized"));return;}
            if(!"POST".equalsIgnoreCase(method)){send(out,405,new JSONObject().put("error","Use POST"));return;}
            if(length<=0||length>1024*1024){send(out,413,new JSONObject().put("error","Invalid request size"));return;}
            byte[] body=new byte[length]; int got=0;
            while(got<length){int n=in.read(body,got,length-got);if(n<0)break;got+=n;}
            if(got!=length){send(out,400,new JSONObject().put("error","Incomplete request"));return;}
            JSONObject req=new JSONObject(new String(body,"UTF-8"));
            String m=req.optString("method","");
            Object id=req.opt("id");
            if(id==null||id==JSONObject.NULL){sendEmpty(out,202);return;}
            JSONObject response=new JSONObject().put("jsonrpc","2.0").put("id",id);
            try{
                JSONObject result;
                if("initialize".equals(m)){
                    result=new JSONObject().put("protocolVersion","2025-03-26")
                      .put("capabilities",new JSONObject().put("tools",new JSONObject()))
                      .put("serverInfo",new JSONObject().put("name","nuvex-browser").put("version","1.0.0"));
                }else if("ping".equals(m)){
                    result=new JSONObject();
                }else if("tools/list".equals(m)){
                    result=toolList();
                }else if("tools/call".equals(m)){
                    JSONObject p=req.optJSONObject("params");
                    if(p==null)throw new Exception("Missing params");
                    String name=p.optString("name","");
                    JSONObject args=p.optJSONObject("arguments"); if(args==null)args=new JSONObject();
                    result=handler.call(name,args);
                }else{
                    response.put("error",new JSONObject().put("code",-32601).put("message","Method not found"));
                    send(out,200,response);return;
                }
                response.put("result",result);
            }catch(Exception e){
                response.put("error",new JSONObject().put("code",-32000).put("message",e.getMessage()==null?"Tool failed":e.getMessage()));
            }
            send(out,200,response);
        }catch(Exception e){ android.util.Log.w("NUVEX-MCP","request",e); }
    }
    private JSONObject toolList() throws Exception {
        JSONArray tools=new JSONArray();
        tools.put(tool("browser_read_page","Read the visible web page text and current URL",new JSONObject()));
        tools.put(tool("browser_screenshot","Capture the current browser viewport as an image",new JSONObject()));
        tools.put(tool("browser_navigate","Navigate the browser to an HTTP or HTTPS URL",schema("url","string")));
        tools.put(tool("browser_click_text","Click a visible link or button by its text. Risky or irreversible actions are blocked.",schema("text","string")));
        tools.put(tool("browser_type_text","Fill the first visible text field. This never submits the form.",schema("text","string")));
        tools.put(tool("browser_scroll","Scroll the page up or down",schema("direction","string")));
        tools.put(tool("browser_back","Go to the previous page",new JSONObject()));
        tools.put(tool("browser_forward","Go to the next page",new JSONObject()));
        tools.put(tool("browser_reload","Reload the current page",new JSONObject()));
        return new JSONObject().put("tools",tools);
    }
    private JSONObject tool(String name,String description,JSONObject properties)throws Exception{
        JSONObject required=new JSONObject();
        if(properties.has("url"))required.put("required",new JSONArray().put("url"));
        if(properties.has("text"))required.put("required",new JSONArray().put("text"));
        if(properties.has("direction"))required.put("required",new JSONArray().put("direction"));
        return new JSONObject().put("name",name).put("description",description)
          .put("inputSchema",new JSONObject().put("type","object").put("properties",properties)
          .put("required",required.optJSONArray("required")==null?new JSONArray():required.optJSONArray("required")));
    }
    private JSONObject schema(String key,String type)throws Exception{
        return new JSONObject().put(key,new JSONObject().put("type",type));
    }
    private void send(OutputStream out,int code,JSONObject body)throws IOException{
        byte[] data=body.toString().getBytes("UTF-8");
        String status=code==200?"OK":code==401?"Unauthorized":code==405?"Method Not Allowed":"Error";
        out.write(("HTTP/1.1 "+code+" "+status+"\r\nContent-Type: application/json; charset=utf-8\r\nMCP-Protocol-Version: 2025-03-26\r\nContent-Length: "+data.length+"\r\nConnection: close\r\nAccess-Control-Allow-Origin: *\r\n\r\n").getBytes("UTF-8"));
        out.write(data);out.flush();
    }
    private void sendEmpty(OutputStream out,int code)throws IOException{
        out.write(("HTTP/1.1 "+code+" Accepted\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));out.flush();
    }
}
