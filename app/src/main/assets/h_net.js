/* ---------- ดึง URL: ผ่านฝั่ง Android ก่อน (ไม่ติด CORS) ถ้าไม่มีสะพานก็ใช้ fetch ปกติ ---------- */
const __nvp = {}; let __nvn = 0;
window.__nvf = function(id, code, body){
  const p = __nvp[id]; if(!p) return;
  delete __nvp[id]; clearTimeout(p.t);
  p.res({ok:code >= 200 && code < 300, status:code, text:body || ""});
};
function nvGet(url, ms){
  ms = ms || 9000;
  return new Promise(res => {
    if(window.NuvexNative && NuvexNative.fetch){
      const id = "f" + (++__nvn);
      const t = setTimeout(() => { delete __nvp[id]; res({ok:false, status:0, text:"", err:"หมดเวลา"}); }, ms);
      __nvp[id] = {res, t};
      try { NuvexNative.fetch(id, url); } catch(e){ clearTimeout(t); delete __nvp[id]; res({ok:false, status:0, text:"", err:e.message}); }
      return;
    }
    const c = new AbortController(), t = setTimeout(() => c.abort(), ms);
    fetch(url, {signal:c.signal}).then(async r => { clearTimeout(t); res({ok:r.ok, status:r.status, text:await r.text()}); })
      .catch(e => { clearTimeout(t); res({ok:false, status:0, text:"", err:e.message}); });
  });
}
async function nvJson(url, ms){
  const r = await nvGet(url, ms);
  if(!r.ok) return {ok:false, status:r.status, err:r.err || ("HTTP " + r.status)};
  try { return {ok:true, data:JSON.parse(r.text), raw:r.text}; } catch(e){ return {ok:true, data:null, raw:r.text}; }
}
