/* ---------- ค้นหลายแหล่ง (รุ่นย่อที่ทำงานได้) ---------- */
const MODES={normal:{limit:8,ms:15000},deep:{limit:16,ms:30000},fast:{limit:4,ms:6000},write:{limit:6,ms:12000},code:{limit:6,ms:12000}};
function nvModeName(){ try{ const e=$("mode"); return e&&MODES[e.value]?e.value:"normal"; }catch(e){ return "normal"; } }
function nvMode(){ return MODES[nvModeName()]; }
async function wikiRich(lang, queries){
  const host=lang+".wikipedia.org", pages=new Map();
  for(const q of (queries||[]).slice(0,3)){
    try{
      const u="https://"+host+"/w/api.php?action=query&format=json&generator=search&gsrsearch="+encodeURIComponent(q)+"&gsrlimit=3&prop=extracts|info&inprop=url&exintro=1&explaintext=1&exlimit=3&redirects=1";
      const r=await nvJson(u,8000);
      if(!r.ok||!r.data||!r.data.query) continue;
      Object.values(r.data.query.pages||{}).forEach(p=>{
        if(p.extract&&!pages.has(p.title)) pages.set(p.title,{title:p.title,text:p.extract.replace(/\s+/g," ").trim(),link:p.fullurl||("https://"+host+"/wiki/"+encodeURIComponent(p.title.replace(/ /g,"_")))});
      });
    }catch(e){}
  }
  return {host,pages:[...pages.values()].slice(0,4)};
}
async function searchAll(q,onProg){
  const t0=performance.now(), think=[], P=typeof qParse==="function"?qParse(q):{queries:[q],topic:q,intent:"what",ent:[],latin:[],terms:[]};
  think.push("แยกคำถาม: "+(P.topic||q)+" · เจตนา: "+(P.intent||"what"));
  const qs=P.queries&&P.queries.length?P.queries:[q];
  if(onProg) onProg(1,3);
  const th=await wikiRich("th", qs);
  if(onProg) onProg(2,3);
  const en=await wikiRich("en", qs.concat(P.latin||[]));
  if(onProg) onProg(3,3);
  const all=[...th.pages.map(p=>({...p,src:"Wikipedia ไทย"})),...en.pages.map(p=>({...p,src:"Wikipedia อังกฤษ"}))];
  // memory
  if(typeof searchMemory==="function"&&docs.length){
    searchMemory(q).slice(0,2).forEach(h=>{ if(h.score>=0.5) all.push({title:h.p.title,text:h.p.text,src:"ความจำ NUVEX",link:""}); });
  }
  // store wiki into memory for learning
  let added=0;
  th.pages.concat(en.pages).forEach(p=>{ if(p.text&&p.text.length>120&&typeof addDoc==="function"&&addDoc({t:p.title,h:p.src&&p.src.includes("ไทย")?"th.wikipedia.org":"en.wikipedia.org",s:p.text})) added++; });
  if(added){ think.push("เก็บเข้าความจำ "+added+" บทความ"); try{ kvSet("corpus",{docs,seen:[...seen].slice(-5000)});}catch(e){} }
  const ms=Math.round(performance.now()-t0);
  think.push("ค้นวิกิไทย/อังกฤษ ใช้เวลา "+(ms/1000).toFixed(1)+" วินาที ได้ "+all.length+" ผล");
  if(!all.length) return {text:"ค้นแล้วยังไม่พบคำตอบที่ตรงชัดเจน ลองพิมพ์ชื่อเฉพาะให้ชัดขึ้นครับ",think,srcs:{ms,tried:2,hit:0,list:[]}};
  let text=all[0].text.slice(0,900)+"\n(จาก "+all[0].src+")";
  if(all.length>1) text+="\n\nข้อมูลจากแหล่งอื่น\n\n"+all.slice(1,3).map((p,i)=>(i+1)+". "+p.text.slice(0,400)+"\n(จาก "+p.src+")").join("\n\n");
  return {text,think,srcs:{ms,tried:2,hit:all.length,list:all.map(p=>({name:p.src,link:p.link||"",ok:true,used:true,n:1}))}};
}
