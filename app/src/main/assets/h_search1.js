/* ---------- ค้นหลายแหล่ง ---------- */
const MODES={normal:{limit:12,ms:18000},deep:{limit:20,ms:35000},fast:{limit:5,ms:7000},write:{limit:8,ms:14000},code:{limit:8,ms:14000}};
function nvModeName(){ try{ const e=$("mode"); return e&&MODES[e.value]?e.value:"normal"; }catch(e){ return "normal"; } }
function nvMode(){ return MODES[nvModeName()]; }

/* ขยายคำสั้น ๆ ให้ค้นเจอ */
function expandQuery(q){
  const t=String(q).trim();
  const map={
    "ไทย":["ประเทศไทย","Thailand"],
    "สยาม":["ประเทศไทย","Siam"],
    "กรุงเทพ":["กรุงเทพมหานคร","Bangkok"],
    "เชียงใหม่":["จังหวัดเชียงใหม่","Chiang Mai"],
    "ญี่ปุ่น":["ประเทศญี่ปุ่น","Japan"],
    "จีน":["ประเทศจีน","China"],
    "อเมริกา":["สหรัฐอเมริกา","United States"],
    "อังกฤษ":["สหราชอาณาจักร","United Kingdom"],
    "AI":["ปัญญาประดิษฐ์","Artificial intelligence"],
    "ไอที":["เทคโนโลยีสารสนเทศ","Information technology"]
  };
  if(map[t]) return [t].concat(map[t]);
  if(t.length<=4 && /[ก-๙]/.test(t)) return [t, "ประเทศ"+t, t+" (ประเทศ)"];
  return [t];
}

async function wikiRich(lang, queries){
  const host=lang+".wikipedia.org", pages=new Map();
  for(const q of (queries||[]).slice(0,4)){
    if(!q) continue;
    try{
      const u="https://"+host+"/w/api.php?action=query&format=json&generator=search&gsrsearch="+encodeURIComponent(q)+"&gsrlimit=4&prop=extracts|info&inprop=url&exintro=1&explaintext=1&exlimit=4&redirects=1";
      const r=await nvJson(u,9000);
      if(!r.ok||!r.data||!r.data.query) continue;
      Object.values(r.data.query.pages||{}).forEach(p=>{
        if(p.extract&&!pages.has(p.title)) pages.set(p.title,{title:p.title,text:p.extract.replace(/\s+/g," ").trim(),link:p.fullurl||("https://"+host+"/wiki/"+encodeURIComponent(p.title.replace(/ /g,"_")))});
      });
    }catch(e){}
  }
  return {host,pages:[...pages.values()].slice(0,5)};
}
async function ddg(q){
  try{
    const r=await nvJson("https://api.duckduckgo.com/?q="+encodeURIComponent(q)+"&format=json&no_html=1&skip_disambig=1",7000);
    if(!r.ok||!r.data) return [];
    const d=r.data, out=[];
    if(d.AbstractText) out.push({title:d.Heading||"DuckDuckGo",text:d.AbstractText,link:d.AbstractURL||"",src:"DuckDuckGo"});
    (d.RelatedTopics||[]).slice(0,4).forEach(t=>{ if(t.Text) out.push({title:"",text:t.Text,link:t.FirstURL||"",src:"DuckDuckGo"}); });
    return out;
  }catch(e){ return []; }
}
async function restCountry(q){
  try{
    const r=await nvJson("https://restcountries.com/v3.1/name/"+encodeURIComponent(q)+"?fields=name,capital,population,region,subregion,languages,currencies",7000);
    if(!r.ok||!Array.isArray(r.data)||!r.data[0]) return [];
    const c=r.data[0];
    const langs=c.languages?Object.values(c.languages).join(", "):"";
    const cur=c.currencies?Object.values(c.currencies).map(x=>x.name).join(", "):"";
    const text=(c.name.official||c.name.common)+" · ภูมิภาค "+(c.region||"")+(c.subregion?" ("+c.subregion+")":"")
      +(c.capital&&c.capital[0]?" · เมืองหลวง "+c.capital[0]:"")
      +(c.population?" · ประชากร "+Number(c.population).toLocaleString():"")
      +(langs?" · ภาษา "+langs:"")+(cur?" · สกุลเงิน "+cur:"");
    return [{title:c.name.common,text,link:"https://en.wikipedia.org/wiki/"+encodeURIComponent(c.name.common),src:"REST Countries"}];
  }catch(e){ return []; }
}
async function searchAll(q,onProg){
  const t0=performance.now(), think=[];
  const P=typeof qParse==="function"?qParse(q):{queries:[q],topic:q,intent:"what",ent:[],latin:[],terms:[]};
  const expanded=expandQuery(q);
  const qs=[...new Set((P.queries||[]).concat(expanded).filter(Boolean))];
  think.push("คำค้นที่ใช้: "+qs.slice(0,5).join(" · "));
  if(onProg) onProg(1,5);
  const th=await wikiRich("th", qs);
  if(onProg) onProg(2,5);
  const enQs=qs.concat(P.latin||[]).concat(expanded.filter(x=>/[A-Za-z]/.test(x)));
  const en=await wikiRich("en", enQs);
  if(onProg) onProg(3,5);
  const dd=await ddg(qs[0]||q);
  if(onProg) onProg(4,5);
  const rc=await restCountry((expanded.find(x=>/[A-Za-z]/.test(x))||q));
  if(onProg) onProg(5,5);
  const all=[
    ...th.pages.map(p=>({...p,src:"Wikipedia ไทย"})),
    ...en.pages.map(p=>({...p,src:"Wikipedia อังกฤษ"})),
    ...dd,...rc
  ];
  if(typeof searchMemory==="function"&&docs.length){
    searchMemory(q).slice(0,2).forEach(h=>{ if(h.score>=0.45) all.push({title:h.p.title,text:h.p.text,src:"ความจำ NUVEX",link:""}); });
  }
  let added=0;
  th.pages.concat(en.pages).forEach(p=>{ if(p.text&&p.text.length>120&&typeof addDoc==="function"&&addDoc({t:p.title,h:p.src&&String(p.src).includes("ไทย")?"th.wikipedia.org":"en.wikipedia.org",s:p.text})) added++; });
  if(added){ think.push("เก็บเข้าความจำ "+added+" บทความ"); try{ kvSet("corpus",{docs,seen:[...seen].slice(-5000)});}catch(e){} }
  const ms=Math.round(performance.now()-t0);
  think.push("ค้น "+(2+!!dd.length+!!rc.length)+" กลุ่มแหล่ง ใช้เวลา "+(ms/1000).toFixed(1)+" วิ ได้ "+all.length+" ผล");
  if(!all.length) return {text:"ค้นแล้วยังไม่พบคำตอบที่ตรงชัดเจน ลองพิมพ์ชื่อเฉพาะให้ชัดขึ้นครับ เช่น “ประเทศไทย”",think,srcs:{ms,tried:4,hit:0,list:[]}};
  let text=all[0].text.slice(0,1000)+"\n(จาก "+all[0].src+")";
  if(all.length>1) text+="\n\nข้อมูลจากแหล่งอื่น\n\n"+all.slice(1,4).map((p,i)=>(i+1)+". "+p.text.slice(0,420)+"\n(จาก "+p.src+")").join("\n\n");
  return {text,think,srcs:{ms,tried:4,hit:all.length,list:all.slice(0,8).map(p=>({name:p.src,link:p.link||"",ok:true,used:true,n:1}))}};
}
