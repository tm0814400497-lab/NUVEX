/* ---------- แชตหลายห้อง ---------- */
function cur(){ return chats.find(c => c.id === active); }
function saveChats(){ return kvSet("chats", {chats, active}); }
function newChat(){ const c = {id:Date.now().toString(36)+Math.random().toString(36).slice(2,5), title:"แชตใหม่", log:[], notes:[]}; chats.unshift(c); active=c.id; saveChats(); renderAll(); closeDrawer(); }
function closeDrawer(){ try{ $("drawer").classList.remove("open"); $("scrim").hidden=true; }catch(e){} }
function openDrawer(){ try{ renderList(); $("drawer").classList.add("open"); $("scrim").hidden=false; }catch(e){} }
function ico(n){ return '<svg class="i"><use href="#i-'+n+'"/></svg>'; }
function renderList(){
  try{
    const f=$("find").value.trim().toLowerCase(), box=$("chatlist"); box.replaceChildren();
    chats.filter(c=>!f||c.title.toLowerCase().includes(f)).forEach(c=>{
      const r=document.createElement("div"); r.className="ci"+(c.id===active?" on":"");
      const t=document.createElement("button"); t.className="t"; t.textContent=c.title; t.onclick=()=>{ active=c.id; saveChats(); renderAll(); closeDrawer(); };
      r.append(t); box.append(r);
    });
  }catch(e){}
}
let toastT=0;
function toast(s){ try{ const t=$("toast"); t.textContent=s; t.hidden=false; clearTimeout(toastT); toastT=setTimeout(()=>{ t.hidden=true; },3500);}catch(e){} }
function voiceStopAll(){
  try{ if(window.NuvexNative && NuvexNative.stop) NuvexNative.stop(); }catch(e){}
  try{ if(window.speechSynthesis) speechSynthesis.cancel(); }catch(e){}
}
function speak(t){
  voiceStopAll();
  t=String(t).replace(/https?:\/\/\S+/g," ").replace(/[•·*#_`|]/g," ").replace(/\s+/g," ").trim();
  if(!t) return;
  const lang=/[ก-๙]/.test(t)?"th":"en";
  if(window.NuvexNative){
    try{
      if(NuvexNative.setPitch) NuvexNative.setPitch(1);
      if(NuvexNative.setRate) NuvexNative.setRate(1);
      NuvexNative.speak(t, lang);
    }catch(e){}
    return;
  }
  if(!window.speechSynthesis) return;
  const u=new SpeechSynthesisUtterance(t);
  u.lang=lang==="th"?"th-TH":"en-US";
  u.rate=1; u.pitch=1; u.volume=1;
  speechSynthesis.speak(u);
}
function copyText(t){ if(navigator.clipboard) navigator.clipboard.writeText(t).then(()=>toast("คัดลอกแล้ว")); }
function el(tag,cls,txt){ const e=document.createElement(tag); if(cls) e.className=cls; if(txt!==undefined) e.textContent=txt; return e; }
function renderMsg(m){
  if(m.role==="u"){ $("msgs").append(el("div","u",m.text)); return; }
  const b=el("div","bot"); b.append(el("div","ans",m.text));
  if(m.srcs){ const got=(m.srcs.list||[]).filter(s=>s.link&&(s.used||s.ok)); const box=el("details","srcs"); box.append(el("summary","", "แหล่งที่มา "+got.length+" แห่ง")); got.forEach(s=>{ const a=el("a","srclink",s.name); a.href=s.link; a.target="_blank"; box.append(a); }); b.append(box); }
  if(m.src) b.append(el("small","", "ที่มา: "+m.src));
  const a=el("div","act");
  const sp=el("button"); sp.innerHTML=ico("speak"); sp.onclick=()=>speak(m.text); a.append(sp);
  const st=el("button"); st.innerHTML=ico("stop"); st.setAttribute("aria-label","หยุดเสียง"); st.onclick=()=>voiceStopAll(); a.append(st);
  const cp=el("button"); cp.innerHTML=ico("copy"); cp.onclick=()=>copyText(m.text); a.append(cp);
  b.append(a); $("msgs").append(b);
}
function renderAll(){
  try{
    const c=cur(), box=$("msgs"); box.replaceChildren();
    if(!c.log.length){ const e=el("div","empty"); e.innerHTML='<span class="logo"><svg><use href="#logo"/></svg></span><div>ถามอะไรก็ได้ หรือพิมพ์ “สวัสดี”<br>แชตนี้จำเฉพาะในห้องนี้</div>'; box.append(e); }
    c.log.forEach(renderMsg); box.scrollTop=box.scrollHeight;
  }catch(e){}
}
function push(m){ const c=cur(); c.log.push(m); if(c.log.length>80) c.log.shift(); if(m.role==="u"&&c.title==="แชตใหม่") c.title=m.text.slice(0,28); saveChats(); renderAll(); }
async function ensureBrain(){ if(P) return true; return await buildBrain(); }
async function reply(q){
  const th=[];
  q=typeof normAlias==="function"?normAlias(q):q;
  if(typeof qParse==="function"){ const P=qParse(q); th.push("ภาษา: "+P.lang+" · โทน: "+P.tone+" · เจตนา: "+P.intent); }
  if(/^(สวัสดี|หวัดดี|ดีจ้า|ดีครับ|ดีค่ะ|hi|hello|hey)[\s!.ครับค่ะคะ]*$/i.test(q))
    return {text:"สวัสดีครับ ผมคือ NUVEX ถามเรื่องที่อยากรู้ได้เลย", think:th};
  if(typeof talkReply==="function"){ const tk=talkReply(q); if(tk) return {text:tk.text, chips:tk.chips, think:th.concat(tk.think||[])}; }
  if(window.nuvexAI && window.nuvexAI.isReady()){
    try{
      const answer=await window.nuvexAI.chat(q);
      if(answer) return {text:answer,think:th.concat(["ตอบผ่าน AI ภายนอก: "+window.nuvexAI.model()]),src:"External AI"};
    }catch(e){ th.push("AI ภายนอกไม่พร้อม: "+(e.message||e)); }
  }
  if(typeof searchAll==="function"){
    try{
      const r=await searchAll(q, null);
      return {text:r.text, think:(r.think||[]).concat(th), srcs:r.srcs, src:r.src};
    }catch(e){ th.push("ค้นหาผิดพลาด: "+(e.message||e)); }
  }
  // fallback: local memory
  if(typeof searchMemory==="function"&&docs.length){
    const hits=searchMemory(q).slice(0,2);
    if(hits.length&&hits[0].score>=0.4) return {text:hits[0].p.text.slice(0,800), src:hits[0].p.title, think:th};
  }
  return {text:"ตอนนี้ยังหาคำตอบที่ชัดไม่ได้ ลองถามชื่อเฉพาะหรือเพิ่มบริบทอีกนิดครับ", think:th};
}
let busy=false;
async function bootChat(){
  try{
    const saved=await kvGet("chats");
    if(saved&&saved.chats&&saved.chats.length){ chats=saved.chats; active=saved.active||chats[0].id; }
    else newChat();
  }catch(e){ newChat(); }
  renderAll();
  try{
    $("form").onsubmit=async ev=>{
      ev.preventDefault();
      if(busy) return;
      const q=$("text").value.trim(); if(!q) return;
      $("text").value=""; push({role:"u", text:q});
      busy=true; try{ $("send").disabled=true; }catch(e){}
      try{
        const browserCommand=window.nuvexHandleBrowserCommand?window.nuvexHandleBrowserCommand(q):null;
        if(browserCommand){
          push({role:"b",text:browserCommand});
        }else{
          const r=await reply(q);
          push({role:"b", text:r.text, src:r.src, srcs:r.srcs, chips:r.chips});
        }
      }catch(e){ push({role:"b", text:"เกิดข้อผิดพลาด: "+(e.message||e)}); }
      busy=false; try{ $("send").disabled=false; }catch(e){}
    };
    $("menu").onclick=openDrawer;
    $("scrim").onclick=closeDrawer;
    $("newchat").onclick=newChat;
  }catch(e){ console.error(e); }
}
// boot after core ready
if(document.readyState==="loading") document.addEventListener("DOMContentLoaded",()=>setTimeout(bootChat,200));
else setTimeout(bootChat,200);
