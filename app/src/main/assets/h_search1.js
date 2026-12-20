/* ---------- ค้นหลายแหล่ง แบ่งตามประเภทคำถาม ---------- */
const MODES={normal:{limit:12,ms:18000},deep:{limit:22,ms:35000},fast:{limit:5,ms:7000},write:{limit:8,ms:14000},code:{limit:8,ms:14000}};
function nvModeName(){ try{ const e=$("mode"); return e&&MODES[e.value]?e.value:"normal"; }catch(e){ return "normal"; } }
function nvMode(){ return MODES[nvModeName()]; }

function expandQuery(q){
  const t=String(q).trim();
  const map={
    "ไทย":["ประเทศไทย","Thailand"],"สยาม":["ประเทศไทย","Thailand"],
    "กรุงเทพ":["กรุงเทพมหานคร","Bangkok"],"เชียงใหม่":["จังหวัดเชียงใหม่","Chiang Mai"],
    "ญี่ปุ่น":["ประเทศญี่ปุ่น","Japan"],"จีน":["ประเทศจีน","China"],
    "อเมริกา":["สหรัฐอเมริกา","United States"],"อังกฤษ":["สหราชอาณาจักร","United Kingdom"],
    "AI":["ปัญญาประดิษฐ์","Artificial intelligence"],"ไอที":["เทคโนโลยีสารสนเทศ"],
    "โลก":["โลก","Earth"],"ดวงจันทร์":["ดวงจันทร์","Moon"],"ดวงอาทิตย์":["ดวงอาทิตย์","Sun"],
    "ตัวแปร":["ตัวแปร (วิทยาการคอมพิวเตอร์)","Variable (computer science)"],
    "ฟังก์ชัน":["ฟังก์ชัน (การโปรแกรม)","Function (computer science)"]
  };
  if(map[t]) return [t].concat(map[t]);
  if(t.length<=4 && /[ก-๙]/.test(t)) return [t,"ประเทศ"+t,t+" (ประเทศ)"];
  return [t];
}

function intentBucket(q){
  if(/โค้ด|โปรแกรม|ตัวแปร|ฟังก์ชัน|ลูป|javascript|python|\bjava\b|html|css|\bsql\b|algorithm|อัลกอริทึม/i.test(q)) return "code";
  if(/เกม|roblox|minecraft|steam|อนิเมะ|การ์ตูน|หนัง|เพลง/i.test(q)) return "fun";
  if(/ประเทศ|เมือง|ทวีป|แผนที่|ประชากร|เมืองหลวง|ภูมิศาสตร์/i.test(q)) return "geo";
  if(/ดาว|อวกาศ|โลก|ดวงจันทร์|nasa|กาแล็ก/i.test(q)) return "space";
  if(/โรค|ยา|ร่างกาย|เซลล์|ดีเอ็นเอ|ชีววิทยา|เคมี|ฟิสิกส์|วิทยาศาสตร์/i.test(q)) return "sci";
  if(/คิดว่า|ความเห็น|ควรไหม|ดีไหม|แนะนำ/i.test(q)) return "opinion";
  return "gen";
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
async function openLibrary(q){
  try{
    const r=await nvJson("https://openlibrary.org/search.json?q="+encodeURIComponent(q)+"&limit=3",8000);
    if(!r.ok||!r.data||!r.data.docs) return [];
    return r.data.docs.slice(0,3).map(d=>({
      title:d.title||"",
      text:(d.title||"")+(d.author_name?" — "+d.author_name.slice(0,2).join(", "):"")+(d.first_publish_year?" ("+d.first_publish_year+")":""),
      link:d.key?"https://openlibrary.org"+d.key:"",
      src:"Open Library"
    }));
  }catch(e){ return []; }
}
async function wikiQuote(q){
  try{
    const u="https://en.wikiquote.org/w/api.php?action=query&format=json&generator=search&gsrsearch="+encodeURIComponent(q)+"&gsrlimit=2&prop=extracts&exintro=1&explaintext=1&exlimit=2";
    const r=await nvJson(u,8000);
    if(!r.ok||!r.data||!r.data.query) return [];
    return Object.values(r.data.query.pages||{}).filter(p=>p.extract).map(p=>({title:p.title,text:p.extract.slice(0,500),link:"https://en.wikiquote.org/wiki/"+encodeURIComponent(p.title.replace(/ /g,"_")),src:"Wikiquote"}));
  }catch(e){ return []; }
}

async function searchAll(q,onProg){
  const t0=performance.now(), think=[];
  const P=typeof qParse==="function"?qParse(q):{queries:[q],topic:q,intent:"what",ent:[],latin:[],terms:[]};
  const bucket=intentBucket(q);
  const expanded=expandQuery(q);
  const qs=[...new Set((P.queries||[]).concat(expanded).filter(Boolean))];
  think.push("หมวด: "+bucket+" · คำค้น: "+qs.slice(0,5).join(" · "));
  const tasks=[];
  let step=0, total=4;
  const tick=()=>{ step++; if(onProg) onProg(step,total); };

  tasks.push(wikiRich("th", qs).then(r=>{ tick(); return r; }));
  tasks.push(wikiRich("en", qs.concat(P.latin||[]).concat(expanded.filter(x=>/[A-Za-z]/.test(x)))).then(r=>{ tick(); return r; }));
  tasks.push(ddg(qs[0]||q).then(r=>{ tick(); return r; }));

  if(bucket==="geo"){ total=5; tasks.push(restCountry(expanded.find(x=>/[A-Za-z]/.test(x))||q).then(r=>{ tick(); return r; })); }
  else if(bucket==="fun"||bucket==="opinion"){ total=5; tasks.push(wikiQuote(qs[0]||q).then(r=>{ tick(); return r; })); }
  else if(bucket==="code"){ total=5; tasks.push(openLibrary((qs[0]||q)+" programming").then(r=>{ tick(); return r; })); }
  else { total=5; tasks.push(restCountry(expanded.find(x=>/[A-Za-z]/.test(x))||"").then(r=>{ tick(); return r; })); }

  const settled=await Promise.all(tasks);
  const th=settled[0], en=settled[1], dd=settled[2], extra=settled[3]||[];

  const all=[
    ...((th&&th.pages)||[]).map(p=>({...p,src:"Wikipedia ไทย"})),
    ...((en&&en.pages)||[]).map(p=>({...p,src:"Wikipedia อังกฤษ"})),
    ...(Array.isArray(dd)?dd:[]),
    ...(Array.isArray(extra)?extra:[])
  ];
  if(typeof searchMemory==="function"&&docs.length){
    searchMemory(q).slice(0,2).forEach(h=>{ if(h.score>=0.45) all.push({title:h.p.title,text:h.p.text,src:"ความจำ NUVEX",link:""}); });
  }
  let added=0;
  ((th&&th.pages)||[]).concat((en&&en.pages)||[]).forEach(p=>{ if(p.text&&p.text.length>120&&typeof addDoc==="function"&&addDoc({t:p.title,h:"wikipedia.org",s:p.text})) added++; });
  if(added){ think.push("เก็บเข้าความจำ "+added+" บทความ"); try{ kvSet("corpus",{docs,seen:[...seen].slice(-50000)});}catch(e){} }

  const ms=Math.round(performance.now()-t0);
  think.push("ค้นหมวด "+bucket+" ใช้เวลา "+(ms/1000).toFixed(1)+" วิ ได้ "+all.length+" ผล");
  if(!all.length) return {text:"ค้นแล้วยังไม่พบคำตอบที่ตรงชัดเจน ลองพิมพ์ชื่อเฉพาะให้ชัดขึ้นครับ",think,srcs:{ms,tried:total,hit:0,list:[]}};

  let text=all[0].text.slice(0,1000)+"\n(จาก "+all[0].src+")";
  if(bucket==="opinion" && all.length){
    text="สรุปจากข้อมูลสาธารณะ (ไม่ใช่ความเห็นส่วนตัว):\n\n"+text;
  }
  if(all.length>1) text+="\n\nข้อมูลจากแหล่งอื่น\n\n"+all.slice(1,4).map((p,i)=>(i+1)+". "+p.text.slice(0,420)+"\n(จาก "+p.src+")").join("\n\n");
  return {text,think,srcs:{ms,tried:total,hit:all.length,list:all.slice(0,8).map(p=>({name:p.src,link:p.link||"",ok:true,used:true,n:1}))}};
}
