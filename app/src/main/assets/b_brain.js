/* ---------- ค้นความรู้ในความจำ ---------- */
const STOP = new Set(["คือ","อะไร","ที่","ของ","และ","ใน","เป็น","มี","ได้","ไหม","หรือ","ว่า","จะ","ให้","กับ","แต่","อย่างไร","ยังไง","เท่าไร","กี่","the","is","a","an","of","to","and","in","what","how"]);
const segmenter = (window.Intl && Intl.Segmenter) ? new Intl.Segmenter("th", {granularity:"word"}) : null;
function words(t){
  t = String(t).toLowerCase(); const out = [];
  if(segmenter){ for(const s of segmenter.segment(t)) if(s.isWordLike) out.push(s.segment); }
  else (t.match(/[a-z0-9.]+|[฀-๿]{2,}/g) || []).forEach(w => out.push(w));
  return out.filter(w => !STOP.has(w));
}
function chunks(s){
  const out = [];
  String(s).split(/\n+/).forEach(p => { p = p.trim(); while(p.length > 320){ let c = p.lastIndexOf(" ", 320); if(c < 120) c = 320; out.push(p.slice(0, c)); p = p.slice(c).trim(); } if(p.length > 20) out.push(p); });
  return out;
}
function buildIndex(){
  const ps = [], df = new Map();
  docs.forEach(d => chunks(d.s).forEach(t => { const w = new Set(words(d.t + " " + t)); w.forEach(x => df.set(x, (df.get(x) || 0) + 1)); ps.push({title:d.t, host:d.h, text:t, w}); }));
  index = {ps, df};
}
function searchMemory(q){
  if(!index) buildIndex();
  const qw = [...new Set(words(q))], N = index.ps.length || 1;
  const ex = (typeof expandTerms === "function" ? expandTerms(qw, q) : []).filter(t => !qw.includes(t));
  const idf = w => Math.log(1 + N / (1 + (index.df.get(w) || 0)));
  const total = qw.reduce((a, w) => a + idf(w), 0) || 1;
  return index.ps.map(p => ({p, score:Math.min(1, (qw.reduce((a, w) => a + (p.w.has(w) ? idf(w) : 0), 0) + 0.5 * ex.reduce((a, w) => a + (p.w.has(w) ? idf(w) : 0), 0)) / total)})).filter(x => x.score > 0).sort((a, b) => b.score - a.score);
}
function hosts(){ try { return $("hosts").value.split(/\s+/).map(s => s.trim().toLowerCase()).filter(h => HOST_RE.test(h) && (fails[h] || 0) < 3); } catch(e){ return ["th.wikipedia.org","en.wikipedia.org"]; } }
function clean(t){ return String(t).replace(/={2,}[^=\n]+={2,}/g, " ").replace(/[ \t]+/g, " ").replace(/\n{2,}/g, "\n").trim().slice(0, 5000); }
async function api(host, params){
  const u = new URL("https://" + host + "/w/api.php");
  Object.entries({format:"json", origin:"*", action:"query", ...params}).forEach(([k, v]) => u.searchParams.set(k, v));
  const c = new AbortController(), t = setTimeout(() => c.abort(), 12000);
  try { const r = await fetch(u, {signal:c.signal}); if(!r.ok) throw new Error("HTTP " + r.status); return await r.json(); } finally { clearTimeout(t); }
}
async function fetchPage(host, topic){
  const p = {prop:"extracts|links", explaintext:1, exlimit:1, pllimit:30, plnamespace:0};
  if(topic){ p.generator = "search"; p.gsrsearch = topic; p.gsrlimit = 1; } else { p.generator = "random"; p.grnnamespace = 0; p.grnlimit = 1; }
  const d = await api(host, p), pg = d.query && Object.values(d.query.pages)[0];
  if(!pg || !pg.extract) return null;
  return {title:pg.title, text:clean(pg.extract), links:(pg.links || []).map(l => l.title), host};
}
function topicOf(q){ return String(q).replace(/ช่วย|บอกหน่อย|อยากรู้|หน่อย|ครับ|ค่ะ|คะ|\?|คืออะไร|คือใคร|หมายถึงอะไร|อย่างไร|ยังไง|เท่าไร|ไหม|อะไร/g, " ").replace(/^\s*(what|who|when|where|why|how)\s+(is|are|was|were|do|does)?\s*(a |an |the )?/i, "").replace(/\s+/g, " ").trim() || String(q).trim(); }
function init(shape, s = 0.02){ return tf.variable(tf.randomNormal(shape, 0, s)); }
function count(c){ const d = c.d; return 256*d + c.T*d + c.L*(12*d*d + 9*d) + 2*d; }
function buildParams(c){
  const d = c.d, p = {emb:init([256,d]), pos:init([c.T,d]), blocks:[], g:tf.variable(tf.ones([d])), b:tf.variable(tf.zeros([d]))};
  for(let l = 0; l < c.L; l++) p.blocks.push({
    qkv:init([d,3*d]), proj:init([d,d], 0.02/Math.sqrt(2*c.L)), w1:init([d,4*d]), w2:init([4*d,d], 0.02/Math.sqrt(2*c.L)),
    b1:tf.variable(tf.zeros([4*d])), b2:tf.variable(tf.zeros([d])),
    g1:tf.variable(tf.ones([d])), n1:tf.variable(tf.zeros([d])), g2:tf.variable(tf.ones([d])), n2:tf.variable(tf.zeros([d]))
  });
  return p;
}
function allVars(p){ const v = [p.emb, p.pos, p.g, p.b]; p.blocks.forEach(b => Object.values(b).forEach(x => v.push(x))); return v; }
function ln(x, g, b){ const c = x.sub(x.mean(-1, true)); return c.div(c.square().mean(-1, true).add(1e-5).sqrt()).mul(g).add(b); }
function gelu(x){ return x.mul(tf.sigmoid(x.mul(1.702))); }
function forward(ids){
  const [B, T] = ids.shape, d = cfg.d, H = cfg.H, dh = d / H;
  let x = tf.gather(P.emb, ids.flatten()).reshape([B,T,d]).add(P.pos.slice([0,0], [T,d]));
  const mask = tf.linalg.bandPart(tf.ones([T,T]), -1, 0).sub(1).mul(1e9);
  for(const b of P.blocks){
    const h = ln(x, b.g1, b.n1).reshape([B*T, d]);
    const [q, k, v] = tf.split(tf.matMul(h, b.qkv), 3, 1).map(z => z.reshape([B,T,H,dh]).transpose([0,2,1,3]));
    const att = tf.softmax(tf.matMul(q, k, false, true).div(Math.sqrt(dh)).add(mask));
    const y = tf.matMul(att, v).transpose([0,2,1,3]).reshape([B*T, d]);
    x = x.add(tf.matMul(y, b.proj).reshape([B,T,d]));
    const m = ln(x, b.g2, b.n2).reshape([B*T, d]);
    x = x.add(tf.matMul(gelu(tf.matMul(m, b.w1).add(b.b1)), b.w2).add(b.b2).reshape([B,T,d]));
  }
  return tf.matMul(ln(x, P.g, P.b).reshape([B*T, d]), P.emb, false, true);
}
function windows(pool, n){
  const T = cfg.T, xs = new Int32Array(n*T), ys = new Int32Array(n*T);
  for(let i = 0; i < n; i++){
    const src = (pool && i % 2 === 0 && pool.length > T + 1) ? pool : data;
    const s = Math.floor(Math.random() * (src.length - T - 1));
    for(let j = 0; j < T; j++){ xs[i*T + j] = src[s + j]; ys[i*T + j] = src[s + j + 1]; }
  }
  return {xs, ys, n};
}
function trainStep(w){
  return tf.tidy(() => {
    const x = tf.tensor2d(w.xs, [w.n, cfg.T], "int32"), y = tf.oneHot(tf.tensor1d(w.ys, "int32"), 256);
    return opt.minimize(() => tf.losses.softmaxCrossEntropy(y, forward(x)), true, vars).dataSync()[0];
  });
}
function stats(){
  try {
    const avg = lossHist.length ? (lossHist.reduce((a, b) => a + b, 0) / lossHist.length).toFixed(2) : "-";
    $("state").textContent = learning ? "กำลังเรียน" : "พัก"; $("state").classList.toggle("on", learning);
    $("stats").textContent = (learning ? "● กำลังเรียน · " : "○ พัก · ") + seen.size + " หัวข้อ · " + docs.length + " บทความในความจำ · step " + step + " · loss " + avg;
  } catch(e){}
}
async function learn(){
  if(!P || learning) return;
  learning = true; stopFlag = false;
  try { $("learn").disabled = true; $("stop").disabled = false; } catch(e){}
  try {
    while(!stopFlag){
      let page = fresh.shift();
      if(!page){
        const list = hosts(); if(!list.length) break;
        const host = list[Math.floor(Math.random() * list.length)];
        try { page = await fetchPage(host, null); } catch(e){ fails[host] = (fails[host] || 0) + 1; await sleep(2000); continue; }
      }
      if(!page || page.text.length < 200){ await sleep(800); continue; }
      const key = page.host + "/" + page.title;
      if(seen.has(key)){ await sleep(400); continue; }
      seen.add(key);
      if(!addDoc({t:page.title, h:page.host, s:page.text})) continue;
      const bytes = new TextEncoder().encode(page.text);
      let last = 0;
      for(let i = 0; i < STEPS_PER_PAGE && !stopFlag; i++){ last = trainStep(windows(bytes, cfg.batch || BATCH)); step++; lossHist.push(last); if(lossHist.length > 60) lossHist.shift(); await tf.nextFrame(); }
      stats(); await saveAll(); await sleep(1500);
    }
  } catch(e){ log("ผิดพลาด: " + (e.message || e)); }
  learning = false; await saveAll(); stats();
  try { $("learn").disabled = false; $("stop").disabled = true; } catch(e){}
}
function selfTest(){
  let ok = 0; const fail = [];
  QUIZ.forEach(([q, keys]) => { const h = searchMemory(q)[0]; const good = h && h.score >= 0.5 && keys.every(k => h.p.text.toLowerCase().includes(k)); if(good) ok++; else fail.push(q); });
  return {text:"ข้อสอบความรู้พื้นฐาน: ตอบถูก " + ok + " จาก " + QUIZ.length + " ข้อ" + (fail.length ? "\nที่ยังตอบไม่ได้: " + fail.join(", ") : ""), ok};
}
