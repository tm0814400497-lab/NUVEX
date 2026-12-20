/* ---------- ตัวช่วยตีความคำถาม + แถบเลือกโหมด (หน้าตาเปลี่ยนตามโหมด) ---------- */
function normAlias(q){
  return String(q)
    .replace(/โร\s?(?:บอก|บล็อกซ์|บล๊อกซ์|บลอกซ์|บล็อก|บล๊อก|บลอก|บล็อค|บลอค|บ็อกซ์|บ็อก)/g, " Roblox ")
    .replace(/(?:ไมน์|มายน์|ไมน|ไมค์|มาย|ไม)\s?คราฟ(?:ต์|ท์|ต)?/g, " Minecraft ")
    .replace(/\s+/g, " ").trim();
}
const Q_LIKE = /[?？]|ไหม|มั้ย|หรือเปล่า|หรือไม่|อะไร|ใคร|ที่ไหน|เมื่อไร|เมื่อไหร่|ตอนไหน|ปีไหน|วันไหน|กี่|ทำไม|อย่างไร|ยังไง|คืออะไร|แปลว่า|หมายถึง|เป็นใคร|สร้างโดย|ผู้สร้าง|\b(what|who|when|where|why|how)\b/i;
const BROAD = {
  "เกม":["เกม Roblox","เกม Minecraft","เกม Stardew Valley","เกม Among Us"],
  "อาหาร":["ต้มยำกุ้ง","ผัดไทย","ส้มตำ","ข้าวมันไก่"],
  "ข่าว":["ข่าวเทคโนโลยีล่าสุด","ข่าวกีฬาล่าสุด","ข่าวอากาศวันนี้"],
  "โปรแกรม":["ภาษา Python","ภาษา JavaScript","ภาษา Java","HTML และ CSS"],
  "สัตว์":["แมว","สุนัข","ช้างไทย","โลมา"],
  "หนัง":["หนังไทยยอดนิยม","หนังอนิเมะ","หนังฮอลลีวูด"],
  "เพลง":["เพลงไทยยอดนิยม","ดนตรีคลาสสิก","เพลงลูกทุ่ง"]
};
function needClarify(q){
  const t = String(q).replace(/(ครับ|ค่ะ|คะ|หน่อย|นะ|ให้|ที)+/g, "").replace(/^(ช่วย|อยากรู้|ขอ|ค้นหา|หา|บอก|เรื่อง|ข้อมูล|ข้อมูลเกี่ยวกับ|เกี่ยวกับ)+/g, "").replace(/(อะไรบ้าง|อะไร|ดี)$/g, "").trim();
  if(BROAD[t]) return {text:"“" + t + "” กว้างไปหน่อยครับ อยากรู้เรื่องไหนโดยเฉพาะ? แตะเลือกได้เลย หรือพิมพ์ชื่อเรื่องที่ต้องการ", chips:BROAD[t].map(x => ({label:x, q:x}))};
  if(t.length < 2) return {text:"ยังไม่แน่ใจว่าอยากรู้เรื่องอะไรครับ ลองบอกหัวข้อสั้น ๆ เช่น ชื่อเกม ชื่อคน หรือสิ่งของที่อยากรู้", chips:[{label:"เกม", q:"เกม"}, {label:"อาหาร", q:"อาหาร"}, {label:"โปรแกรม", q:"โปรแกรม"}, {label:"สัตว์", q:"สัตว์"}]};
  return null;
}
function postBody(r){
  if(!r || !r.text || !r.srcs || !r.srcs.hit) return "";
  if(/^ค้นแล้วยังไม่พบ|^ตอนนี้ยังไม่รู้|^เครื่องออฟไลน์/.test(r.text)) return "";
  let t = r.text.split("\n\n")[0].replace(/\(จาก [^)]*\)/g, "").trim();
  if(t.length > 420){ const cut = t.slice(0, 420), k = Math.max(cut.lastIndexOf(". "), cut.lastIndexOf("! "), cut.lastIndexOf("? "), cut.lastIndexOf("。")); if(k > 120) t = cut.slice(0, k + 1); }
  return t;
}
const CODE_CHIPS = [["ตัวแปร","เขียนโค้ด ตัวแปร"],["ฟังก์ชัน","เขียนโค้ด ฟังก์ชัน"],["ลูป","เขียนโค้ด ลูป"],["Roblox","เขียนโค้ด roblox"],["เว็บ HTML","เขียนโค้ด เว็บ html"],["Python","เขียนโค้ด python"],["Java","เขียนโค้ด java"],["fetch API","เขียนโค้ด fetch api"],["SQL","เขียนโค้ด sql"]].map(x => ({label:x[0], q:x[1]}));
const MODE_META = {
  normal:{label:"ทั่วไป", ph:"ถามอะไรก็ได้ ผมจะค้นหลายแหล่งแล้วเทียบให้", c1:"#7c4dff", c2:"#3b82f6", ic:'<circle cx="11" cy="11" r="6"/><path d="M20 20l-4.2-4.2"/>', hint:"ค้นหลายแหล่งแล้วเทียบ"},
  deep:{label:"ค้นลึก", ph:"ถามเรื่องยาก ผมจะค้นให้ลึกและนานขึ้น", c1:"#06b6d4", c2:"#2563eb", ic:'<path d="M12 3v14M7 12l5 5 5-5M5 21h14"/>', hint:"ค้นจากแหล่งมากขึ้น"},
  fast:{label:"เร็ว", ph:"ถามสั้น ๆ ตอบไว", c1:"#f59e0b", c2:"#ef4444", ic:'<path d="M13 2L5 14h6l-1 8 8-12h-6z"/>', hint:"ค้นน้อยแหล่ง ตอบไว"},
  code:{label:"โค้ด", ph:"บอกว่าอยากได้โค้ดเรื่องอะไร เช่น roblox, python", c1:"#10b981", c2:"#0ea5e9", ic:'<path d="M8 7l-5 5 5 5M16 7l5 5-5 5M14 4l-4 16"/>', hint:"เขียนโค้ดตามหัวข้อ"},
  write:{label:"โพสต์", ph:"พิมพ์หัวข้อที่อยากได้โพสต์ เช่น แมว", c1:"#ec4899", c2:"#f97316", ic:'<path d="M4 20h4L19 9a2.8 2.8 0 00-4-4L4 16z"/>', hint:"แต่งโพสต์พร้อมข้อมูลประกอบ"}
};
function setMode(v, quiet){
  if(!MODE_META[v]) v = "normal";
  const sel = $("mode");
  if(!sel.querySelector('option[value="' + v + '"]')){ const o = document.createElement("option"); o.value = v; o.textContent = MODE_META[v].label; sel.append(o); }
  sel.value = v;
  try { localStorage.setItem("nuvex_mode", v); } catch(e){}
  const M = MODE_META[v], root = document.documentElement;
  root.dataset.mode = v;
  root.style.setProperty("--v", M.c1); root.style.setProperty("--b", M.c2);
  root.style.setProperty("--grad", "linear-gradient(135deg," + M.c1 + "," + M.c2 + ")");
  $("text").placeholder = M.ph;
  const chip = $("modechip"); if(chip){ chip.textContent = M.label; chip.classList.add("on"); }
  document.querySelectorAll("#modebar .mb").forEach(b => { const on = b.dataset.m === v; b.classList.toggle("on", on); b.setAttribute("aria-pressed", on); if(on && !quiet) b.scrollIntoView({inline:"center", block:"nearest"}); });
  if(!quiet) toast("โหมด " + M.label + " · " + M.hint);
}
(function buildModeBar(){
  const tools = $("tools"), old = $("mode");
  old.hidden = true;
  let bar = $("modebar");
  if(!bar){ bar = document.createElement("div"); bar.id = "modebar"; bar.setAttribute("role", "group"); bar.setAttribute("aria-label", "เลือกโหมด"); tools.insertBefore(bar, old); }
  bar.replaceChildren();
  Object.keys(MODE_META).forEach(k => {
    const M = MODE_META[k], b = document.createElement("button");
    b.type = "button"; b.className = "mb"; b.dataset.m = k;
    b.style.setProperty("--a", M.c1); b.style.setProperty("--z", M.c2);
    b.innerHTML = '<span class="mi"><svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">' + M.ic + '</svg></span><span class="ml">' + M.label + '</span>';
    b.onclick = () => setMode(k);
    bar.append(b);
  });
  if(!$("modechip")){ const c = document.createElement("span"); c.className = "chip modechip"; c.id = "modechip"; const st = $("state"); if(st && st.parentNode) st.parentNode.insertBefore(c, st); }
  let v = "normal"; try { v = localStorage.getItem("nuvex_mode") || "normal"; } catch(e){}
  setMode(v, true);
})();
$("mode").onchange = () => setMode($("mode").value, true);
