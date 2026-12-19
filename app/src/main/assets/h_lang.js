/* ---------- ทำความเข้าใจคำถาม (ภาษาไทย/อังกฤษ) ----------
   หลักการ: แยกคำ → ตัดคำถามทิ้งเหลือ "สิ่งที่ถามถึง" → ดูชนิดคำถาม (ใคร/เมื่อไร/ที่ไหน/กี่)
   → ขยายความหมายด้วยพจนานุกรมแนวคิด (เช่น "ผู้สร้าง" ≈ ก่อตั้ง/พัฒนา/founder/created)
   นี่คือการจับความหมายด้วยกฎและพจนานุกรม ไม่ใช่โมเดลภาษาขนาดใหญ่ */
const QSTOP = new Set(["ใคร","อะไร","ที่ไหน","ไหน","เมื่อไร","เมื่อไหร่","ทำไม","อย่างไร","ยังไง","กี่","เท่าไร","เท่าไหร่","คือ","เป็น","หรือ","ไหม","หน่อย","ช่วย","บอก","อยาก","รู้","ครับ","ค่ะ","คะ","นะ","ได้","มี","ว่า","ของ","ที่","และ","กับ","ใน","จะ","ให้","แต่","คน","ผม","ฉัน","หา","ค้น","ค้นหา","ข้อมูล","เกี่ยวกับ","เรื่อง","the","is","a","an","of","to","and","in","what","who","when","where","why","how","are","was","were","do","does","did","tell","me","about"]);
const REL = [
 {k:/ผู้?สร้าง|สร้าง|ก่อตั้ง|คิดค้น|ผู้พัฒนา|พัฒนา|เจ้าของ|ใครทำ|founder|creator|created|invented|developer/i,
  add:["สร้าง","ก่อตั้ง","ผู้ก่อตั้ง","พัฒนา","ผู้พัฒนา","คิดค้น","founder","founded","created","creator","developed","developer","invented"], intent:"who"},
 {k:/เกม|game/i, add:["เกม","วิดีโอเกม","game"], cat:true},
 {k:/เมื่อไร|เมื่อไหร่|ปีไหน|วันไหน|ปีอะไร|when|what year/i, add:["ปี","เปิดตัว","ก่อตั้ง","เมื่อ","พ.ศ.","year","released","founded","born"], intent:"when"},
 {k:/ที่ไหน|ประเทศไหน|เมืองไหน|where/i, add:["ตั้งอยู่","ตั้ง","located","country","city","สำนักงานใหญ่","headquarters"], intent:"where"},
 {k:/กี่|เท่าไร|เท่าไหร่|จำนวน|how many|how much/i, add:["จำนวน","ประมาณ","ล้าน","พัน","number","million","total"], intent:"count"},
 {k:/คืออะไร|หมายถึง|นิยาม|ความหมาย|what is|meaning|define/i, add:["คือ","หมายถึง","เป็น","refers","is a"], intent:"what"},
 {k:/ประวัติ|ที่มา|history|origin/i, add:["ประวัติ","ที่มา","history","origin"], intent:"history"},
 {k:/วิธี|ทำยังไง|ทำอย่างไร|how to/i, add:["วิธี","ขั้นตอน","steps","method"], intent:"how"},
 {k:/ทำไม|เพราะอะไร|why/i, add:["เพราะ","สาเหตุ","เนื่องจาก","because","reason","cause"], intent:"why"},
 {k:/ราคา|price|cost/i, add:["ราคา","บาท","price","cost","usd"]},
 {k:/ประชากร|population/i, add:["ประชากร","population"]},
 {k:/เมืองหลวง|capital/i, add:["เมืองหลวง","capital"]},
 {k:/ใคร|who/i, add:[], intent:"who"}
];
const CATW = new Set(["เกม","โปรแกรม","แอป","แอพ","ภาพยนตร์","หนัง","เว็บ","เว็บไซต์","บริษัท","game","app","company"]);
function qTokens(q){
  const ws = [];
  if(segmenter){ for(const s of segmenter.segment(q.toLowerCase())) if(s.isWordLike) ws.push(s.segment); }
  else (q.toLowerCase().match(/[a-z0-9.]+|[฀-๿]+/g) || []).forEach(w => ws.push(w));
  return ws;
}
/* คืน {topic, queries, latin, intent, rel, terms:[{t,w}]} */
function qParse(q){
  const toks = qTokens(q), relWords = new Set();
  const rels = REL.filter(r => r.k.test(q));
  rels.forEach(r => { if(r.cat) return; (q.toLowerCase().match(r.k) || []).forEach(m => qTokens(m).forEach(x => relWords.add(x))); });
  const ent = toks.filter(w => !QSTOP.has(w) && !relWords.has(w) && w.length > 0);
  const latin = ent.filter(w => /^[a-z0-9.]+$/.test(w));
  const noCat = ent.filter(w => !CATW.has(w));
  const queries = [];
  const add = s => { s = s.trim(); if(s && !queries.includes(s)) queries.push(s); };
  add(ent.join(" ")); if(latin.length) add(latin.join(" ")); if(noCat.length && noCat.length !== ent.length) add(noCat.join(" "));
  const intent = (rels.find(r => r.intent) || {}).intent || "what";
  const terms = [];
  const seenT = new Set();
  ent.forEach(t => { if(!seenT.has(t)){ seenT.add(t); terms.push({t, w:2}); } });
  rels.forEach(r => r.add.forEach(t => { const l = t.toLowerCase(); if(!seenT.has(l)){ seenT.add(l); terms.push({t:l, w:0.6}); } }));
  return {topic:ent.join(" ") || q.trim(), queries:queries.length ? queries : [q.trim()], latin, intent, terms, ent};
}
/* ใช้ขยายความหมายตอนค้นความจำ: คืนเฉพาะคำที่เพิ่มจากคำเดิม */
function expandTerms(ws, q){
  const out = []; REL.forEach(r => { if(r.k.test(q)) r.add.forEach(t => out.push(t.toLowerCase())); });
  return [...new Set(out)];
}
function sentencesOf(text){
  const out = [];
  String(text).split(/\n+|(?<=[.!?。])\s+/).forEach(p => {
    p = p.replace(/\s+/g, " ").trim();
    while(p.length > 600){ let c = p.lastIndexOf(" ", 600); if(c < 240) c = 600; out.push(p.slice(0, c)); p = p.slice(c).trim(); }
    if(p.length > 15) out.push(p);
  });
  return out;
}
function scoreSentence(s, P){
  const l = s.toLowerCase(); let sc = 0, ent = 0, entAll = 0;
  P.terms.forEach(x => { entAll += x.w >= 2 ? 1 : 0; if(l.includes(x.t)){ sc += x.w * (x.t.length >= 3 ? 1 : 0.5); if(x.w >= 2) ent++; } });
  if(P.intent === "when" && /(\b(1[5-9]|20)\d\d\b|พ\.ศ\.|25\d\d)/.test(s)) sc += 0.8;
  if(P.intent === "count" && /\d/.test(s)) sc += 0.5;
  if(P.intent === "who" && /[A-Z][a-z]+ [A-Z][a-z]+|นาย|ดร\.|โดย|by /.test(s)) sc += 0.4;
  if(P.intent === "who" && P.terms.some(x => x.t === "founder") && /(created|founded|developed|invented) by|co-?founder|ก่อตั้ง(ขึ้น)?โดย|สร้าง(ขึ้น)?โดย|พัฒนา(ขึ้น)?โดย|คิดค้น(ขึ้น)?โดย|ผู้ก่อตั้ง|ผู้สร้าง/i.test(s)) sc += 1.5;
  if(entAll && ent === 0) sc *= 0.3;
  return sc;
}
