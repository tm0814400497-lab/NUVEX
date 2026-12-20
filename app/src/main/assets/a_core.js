const $ = id => document.getElementById(id);
const HOST_RE = /^[a-z0-9-]+\.(wikipedia|wikibooks|wikisource|wiktionary|wikiversity|wikinews|wikivoyage|wikiquote)\.org$/;
const DEFAULT_HOSTS = ["th.wikipedia.org","en.wikipedia.org","simple.wikipedia.org","th.wikibooks.org","en.wikibooks.org","th.wikisource.org","en.wikisource.org","th.wiktionary.org","en.wiktionary.org","en.wikiversity.org","en.wikivoyage.org","en.wikiquote.org","th.wikiquote.org","en.wikinews.org"].join("\n");
const PRESETS = {
  tiny:   {d:64,  L:2, H:4, T:64,  name:"tiny (เร็ว ลองก่อน)"},
  small:  {d:128, L:4, H:4, T:96,  name:"small"},
  medium: {d:256, L:6, H:8, T:128, name:"medium (มือถือรุ่นใหม่)"},
  large:  {d:384, L:8, H:8, T:192, batch:4, name:"large 14 ล้าน (ช้ามาก เครื่องต้องแรง)"},
  xl:     {d:512, L:10, H:8, T:256, batch:2, name:"xl 31 ล้าน (ทดลอง แอปอาจเด้ง)"}
};
const MAX_CHARS = 30000000, BATCH = 8, STEPS_PER_PAGE = 25; /* ~30MB ข้อความในความจำ */
let cfg = null, P = null, vars = [], opt = null, stopFlag = false, step = 0, learning = false, building = false;
let docs = [], data = new Uint8Array(0), seen = new Set(), hashes = new Set(), queue = [], fresh = [], fails = {}, lossHist = [], accHist = [], index = null, chats = [], active = null, lastKey = 0;

/* ---------- หลักสูตรพื้นฐาน (เล็ก ๆ ที่เหลือให้เรียนเอง) ---------- */
const SEED = [
  ["ตัวแปร", "ตัวแปรคือชื่อที่ใช้เก็บค่าไว้ในหน่วยความจำของโปรแกรม ค่าที่เก็บเปลี่ยนได้ระหว่างที่โปรแกรมทำงาน เช่น ใน Lua เขียน local score = 0 แล้วค่อยเปลี่ยนเป็น score = score + 1 ส่วนใน Python เขียน score = 0"],
  ["การตั้งชื่อตัวแปร", "การตั้งชื่อตัวแปรควรสื่อความหมายว่าเก็บอะไร เช่น playerName ดีกว่า x ชื่อห้ามขึ้นต้นด้วยตัวเลข ห้ามมีช่องว่าง และห้ามใช้คำสงวนของภาษา เช่น if หรือ for แบบ camelCase เขียนติดกันแล้วขึ้นตัวใหญ่ที่คำถัดไป ส่วนแบบ snake_case คั่นคำด้วยขีดล่าง"],
  ["ชนิดข้อมูล", "ชนิดข้อมูลบอกว่าค่านั้นเป็นอะไร เช่น ตัวเลขจำนวนเต็ม ตัวเลขทศนิยม ข้อความ และค่าจริงหรือเท็จ โปรแกรมใช้ชนิดข้อมูลเพื่อรู้ว่าจะคำนวณหรือเปรียบเทียบอย่างไร"],
  ["ฟังก์ชัน", "ฟังก์ชันคือชุดคำสั่งที่ตั้งชื่อไว้เพื่อเรียกใช้ซ้ำได้ ฟังก์ชันรับค่าเข้าที่เรียกว่าพารามิเตอร์ และส่งผลลัพธ์กลับด้วยคำสั่ง return การแยกงานเป็นฟังก์ชันทำให้โค้ดอ่านง่ายและแก้ไขง่าย"],
  ["เงื่อนไขและลูป", "เงื่อนไข if ใช้เลือกว่าจะทำคำสั่งไหนตามผลจริงหรือเท็จ ลูป for และ while ใช้ทำคำสั่งซ้ำหลายรอบ ต้องระวังลูปไม่รู้จบที่ทำให้โปรแกรมค้าง"],
  ["กฎของนิวตัน", "กฎข้อที่หนึ่งของนิวตันคือกฎความเฉื่อย วัตถุจะอยู่นิ่งหรือเคลื่อนที่ด้วยความเร็วคงที่ถ้าไม่มีแรงลัพธ์มากระทำ กฎข้อที่สองคือ F = ma แรงลัพธ์เท่ากับมวลคูณความเร่ง กฎข้อที่สามคือทุกแรงกิริยามีแรงปฏิกิริยาขนาดเท่ากันทิศตรงข้าม"],
  ["แรงโน้มถ่วง", "ความเร่งโน้มถ่วงของโลกที่ผิวโลกมีค่าประมาณ 9.8 เมตรต่อวินาทียกกำลังสอง วัตถุที่ตกอย่างอิสระจึงเร็วขึ้นประมาณ 9.8 เมตรต่อวินาทีทุกวินาที โดยไม่คิดแรงต้านอากาศ"],
  ["พลังงาน", "พลังงานจลน์คำนวณจาก ½mv² เมื่อ m คือมวลและ v คือความเร็ว พลังงานศักย์โน้มถ่วงคำนวณจาก mgh เมื่อ h คือความสูง กฎอนุรักษ์พลังงานบอกว่าพลังงานไม่สูญหาย เพียงเปลี่ยนรูป"],
  ["ไฟฟ้า", "กฎของโอห์มคือ V = IR แรงดันไฟฟ้าเท่ากับกระแสคูณความต้านทาน หน่วยของแรงดันคือโวลต์ กระแสคือแอมแปร์ และความต้านทานคือโอห์ม"],
  ["แสงและน้ำ", "ความเร็วแสงในสุญญากาศมีค่าประมาณ 299,792,458 เมตรต่อวินาที น้ำบริสุทธิ์เดือดที่ 100 องศาเซลเซียสที่ความดันหนึ่งบรรยากาศ และแข็งตัวที่ 0 องศาเซลเซียส"],
  ["ความหนาแน่น", "ความหนาแน่นเท่ากับมวลหารด้วยปริมาตร วัตถุที่มีความหนาแน่นมากกว่าน้ำจะจมน้ำ ส่วนวัตถุที่มีความหนาแน่นน้อยกว่าจะลอย"]
];
const SEED_TOPICS = ["ตัวแปร (วิทยาการคอมพิวเตอร์)","ฟังก์ชัน (การโปรแกรม)","ภาษาโปรแกรม","โครงสร้างข้อมูล","อัลกอริทึม","ปัญญาประดิษฐ์","การเรียนรู้ของเครื่อง","ฟิสิกส์","กลศาสตร์","พลังงาน","ไฟฟ้า","แสง","คณิตศาสตร์","วิทยาศาสตร์","ประวัติศาสตร์","ภูมิศาสตร์","ประเทศไทย","โลก","ดวงจันทร์","ระบบสุริยะ","วิดีโอเกม","โรบลอกซ์","ไมน์คราฟต์"].map(t => ({host:"th.wikipedia.org", topic:t}))
  .concat(["Variable (computer science)","Naming convention (programming)","Function (computer programming)","Classical mechanics","Thermodynamics"].map(t => ({host:"en.wikipedia.org", topic:t})));
const QUIZ = [
  ["ตัวแปรคืออะไร", ["เก็บค่า"]], ["ตั้งชื่อตัวแปรอย่างไร", ["สื่อความหมาย"]], ["ฟังก์ชันคืออะไร", ["เรียกใช้ซ้ำ"]],
  ["กฎข้อที่สองของนิวตันคืออะไร", ["f = ma"]], ["ความเร่งโน้มถ่วงของโลกเท่าไร", ["9.8"]], ["กฎของโอห์มคืออะไร", ["v = ir"]],
  ["น้ำเดือดที่กี่องศา", ["100"]], ["พลังงานจลน์คำนวณอย่างไร", ["mv"]]
];

/* ---------- เครื่องมือ ---------- */
function log(s){ const e = $("log"); e.textContent += s + "\n"; if(e.textContent.length > 8000) e.textContent = e.textContent.slice(-6000); e.scrollTop = e.scrollHeight; }
const sleep = ms => new Promise(r => setTimeout(r, ms));
function hash(s){ s = s.replace(/\s+/g, "").toLowerCase().slice(0, 400); let h = 5381; for(let i = 0; i < s.length; i++) h = ((h << 5) + h + s.charCodeAt(i)) | 0; return h; }
function idb(){ return new Promise((ok, no) => { const r = indexedDB.open("nuvex2", 1); r.onupgradeneeded = () => r.result.createObjectStore("kv"); r.onsuccess = () => ok(r.result); r.onerror = () => no(r.error); }); }
async function kvGet(k){ try { const d = await idb(); return await new Promise(ok => { const q = d.transaction("kv").objectStore("kv").get(k); q.onsuccess = () => ok(q.result); q.onerror = () => ok(undefined); }); } catch(e){ return undefined; } }
async function kvSet(k, v){ try { const d = await idb(); await new Promise((ok, no) => { const t = d.transaction("kv", "readwrite"); if(v === undefined) t.objectStore("kv").delete(k); else t.objectStore("kv").put(v, k); t.oncomplete = ok; t.onerror = () => no(t.error); }); return true; } catch(e){ log("บันทึกไม่ได้: " + e.message); return false; } }

/* ---------- ความทรงจำ (ไม่เก็บซ้ำ) ---------- */
function rebuildData(){ data = new TextEncoder().encode(docs.map(d => d.s).join("\n\n")); index = null; }
function addDoc(doc){
  const h = hash(doc.s); if(hashes.has(h)) return false;
  hashes.add(h); docs.push(doc);
  let total = docs.reduce((a, d) => a + d.s.length, 0);
  while(total > MAX_CHARS && docs.length > 1){ const old = docs.shift(); total -= old.s.length; hashes.delete(hash(old.s)); }
  rebuildData(); return true;
}
async function saveAll(){
  await kvSet("corpus", {docs, seen:[...seen].slice(-50000)});
  if(P) await kvSet("w_" + $("size").value, {step, w:vars.map(v => v.dataSync().slice().buffer)});
}
