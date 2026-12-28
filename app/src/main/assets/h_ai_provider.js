/* NUVEX external AI adapter: OpenAI-compatible Chat Completions API */
(function(){
  "use strict";
  const $=id=>document.getElementById(id);
  let key="";
  let endpoint="https://api.openai.com/v1";
  let modelName="gpt-4o-mini";
  try{
    endpoint=localStorage.getItem("nuvex_ai_endpoint")||endpoint;
    modelName=localStorage.getItem("nuvex_ai_model")||modelName;
  }catch(e){}
  function apiUrl(){
    let b=endpoint.trim();
    while(b.endsWith("/")) b=b.slice(0,-1);
    return b.toLowerCase().endsWith("/chat/completions")?b:b+"/chat/completions";
  }
  function status(s){const n=$("aiProviderStatus");if(n)n.textContent=s;}
  const nativeWaiters={}; let nativeSeq=0;
  window.__nuvexAIResponse=function(id,code,raw){
    const w=nativeWaiters[id];if(!w)return;delete nativeWaiters[id];clearTimeout(w.timer);
    w.resolve({ok:code>=200&&code<300,status:code,text:raw||""});
  };
  async function postRequest(body){
    if(window.NuvexNative&&NuvexNative.postAI){
      return await new Promise((resolve,reject)=>{
        const id="ai"+(++nativeSeq);
        const timer=setTimeout(()=>{delete nativeWaiters[id];reject(new Error("หมดเวลารอ AI"));},65000);
        nativeWaiters[id]={resolve,reject,timer};
        try{NuvexNative.postAI(id,apiUrl(),key,body);}
        catch(e){delete nativeWaiters[id];clearTimeout(timer);reject(e);}
      });
    }
    const ctrl=new AbortController(),timer=setTimeout(()=>ctrl.abort(),60000);
    try{
      const r=await fetch(apiUrl(),{method:"POST",headers:{"Content-Type":"application/json","Authorization":"Bearer "+key},body,signal:ctrl.signal});
      return {ok:r.ok,status:r.status,text:await r.text()};
    }finally{clearTimeout(timer);}
  }
  async function request(messages){
    if(!key) throw new Error("กรุณาใส่ API Key และกดเชื่อมต่อ");
    const r=await postRequest(JSON.stringify({model:modelName,messages,temperature:0.4}));
    let data={};try{data=JSON.parse(r.text)}catch(e){}
    if(!r.ok) throw new Error((data.error&&data.error.message)||("HTTP "+r.status+": "+String(r.text).slice(0,220)));
    const out=data.choices&&data.choices[0]&&data.choices[0].message&&data.choices[0].message.content;
    if(typeof out==="string") return out.trim();
    if(Array.isArray(out)) return out.map(x=>x.text||"").join("\n").trim();
    throw new Error("ผู้ให้บริการส่งคำตอบกลับมาในรูปแบบที่ไม่รองรับ");
  }
  async function chat(q){
    return await request([
      {role:"system",content:"You are NUVEX, a helpful assistant. Reply in Thai when the user writes Thai. Be accurate, concise, and state uncertainty."},
      {role:"user",content:String(q)}
    ]);
  }
  async function vision(imageData,prompt){
    const ok=imageData&&(
      imageData.startsWith("data:image/png;base64,")||
      imageData.startsWith("data:image/jpeg;base64,")||
      imageData.startsWith("data:image/webp;base64,")
    );
    if(!ok) throw new Error("รูปภาพไม่ใช่ PNG/JPEG/WEBP base64");
    return await request([{role:"user",content:[
      {type:"text",text:String(prompt||"อธิบายภาพนี้เป็นภาษาไทยอย่างชัดเจน")},
      {type:"image_url",image_url:{url:imageData}}
    ]}]);
  }
  const providerPresets={
    openai:{endpoint:"https://api.openai.com/v1",model:"gpt-4o-mini"},
    gemini:{endpoint:"https://generativelanguage.googleapis.com/v1beta/openai",model:"gemini-2.5-flash"},
    openrouter:{endpoint:"https://openrouter.ai/api/v1",model:""},
    groq:{endpoint:"https://api.groq.com/openai/v1",model:""},
    deepseek:{endpoint:"https://api.deepseek.com/v1",model:""},
    custom:{endpoint:"",model:""}
  };
  function selectProvider(){
    const sel=$("aiProvider"); if(!sel)return;
    const preset=providerPresets[sel.value]||providerPresets.custom;
    const e=$("aiEndpoint"),m=$("aiModel");
    if(e&&preset.endpoint)e.value=preset.endpoint;
    if(m&&preset.model)m.value=preset.model;
  }
  function connect(){
    const e=$("aiEndpoint"),m=$("aiModel"),k=$("aiKey");
    if(e)endpoint=e.value.trim();
    if(m)modelName=m.value.trim();
    if(k&&k.value.trim())key=k.value.trim();
    if(!endpoint.toLowerCase().startsWith("https://")){
      status("ต้องใช้ HTTPS เพื่อป้องกันการส่งคีย์แบบไม่เข้ารหัส");return;
    }
    if(!key||!modelName){status("กรุณากรอกชื่อโมเดลและ API Key");return;}
    try{
      localStorage.setItem("nuvex_ai_endpoint",endpoint);
      localStorage.setItem("nuvex_ai_model",modelName);
    }catch(e){}
    status("กำลังทดสอบการเชื่อมต่อ...");
    request([{role:"user",content:"ตอบคำว่า CONNECTED เท่านั้น"}])
      .then(()=>status("เชื่อมต่อสำเร็จ · "+modelName+" · พร้อมใช้ตอบแชต"))
      .catch(err=>status("เชื่อมต่อไม่สำเร็จ: "+(err.message||err)));
  }
  function disconnect(){
    key="";
    const k=$("aiKey");if(k)k.value="";
    status("ตัดการเชื่อมต่อแล้ว · API Key ถูกล้างจากหน่วยความจำ");
  }
  function handleImage(data,prompt){
    if(typeof push!=="function") return;
    push({role:"u",text:"[ส่งภาพเพื่อวิเคราะห์]"});
    if(!key){push({role:"b",text:"ยังไม่ได้เชื่อมต่อ AI ที่รองรับภาพ กรุณาตั้งค่า AI ภายนอกก่อน"});return;}
    push({role:"b",text:"กำลังวิเคราะห์ภาพ..."});
    vision(data,prompt)
      .then(answer=>push({role:"b",text:answer,src:"External Vision AI"}))
      .catch(err=>push({role:"b",text:"วิเคราะห์ภาพไม่สำเร็จ: "+(err.message||err)}));
  }
  window.onNuvexBrowserCapture=function(data){
    handleImage(data,"วิเคราะห์ภาพหน้าจอ Browser นี้เป็นภาษาไทย สรุปสิ่งที่เห็นและระบุปุ่มหรือข้อมูลสำคัญ");
  };
  function init(){
    const e=$("aiEndpoint"),m=$("aiModel");
    if(e)e.value=endpoint;if(m)m.value=modelName;
    const sel=$("aiProvider"); if(sel){sel.onchange=selectProvider;}
    const c=$("aiConnect"),d=$("aiDisconnect");
    if(c)c.onclick=connect;if(d)d.onclick=disconnect;
    const ib=$("imgbtn"),fi=$("imgfile");
    if(ib&&fi){
      ib.onclick=()=>fi.click();
      fi.addEventListener("change",()=>{
        const f=fi.files&&fi.files[0];if(!f)return;
        if(!f.type||!f.type.toLowerCase().startsWith("image/")){
          status("ไฟล์นี้ไม่ใช่รูปภาพ");fi.value="";return;
        }
        const reader=new FileReader();
        reader.onload=()=>handleImage(String(reader.result),"วิเคราะห์ภาพนี้เป็นภาษาไทย อธิบายสิ่งที่เห็นอย่างชัดเจน");
        reader.onerror=()=>status("อ่านไฟล์ภาพไม่สำเร็จ");
        reader.readAsDataURL(f);fi.value="";
      });
    }
  }
  window.nuvexAI={chat,vision,isReady:()=>!!key,model:()=>modelName,connect,disconnect};
  if(document.readyState==="loading")document.addEventListener("DOMContentLoaded",init);else init();
})();