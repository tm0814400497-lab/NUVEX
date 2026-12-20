/* จอติดตามการทำงาน */
let monTimer=0;
function monDraw(){
  try{
    $("mdevice").textContent="เวลา: "+new Date().toLocaleString("th-TH")+"\nอินเทอร์เน็ต: "+(navigator.onLine?"ออนไลน์":"ออฟไลน์");
    $("mlearn").textContent="บทความในความจำ: "+(docs?docs.length:0)+"\nstep: "+(typeof step!=="undefined"?step:0);
  }catch(e){}
}
try{
  $("worldbtn").onclick=()=>{ $("world").hidden=false; clearInterval(monTimer); monTimer=setInterval(monDraw,500); monDraw(); };
  $("wclose").onclick=()=>{ $("world").hidden=true; clearInterval(monTimer); };
}catch(e){}
setTimeout(()=>{ const s=$("splash"); if(s) s.remove(); },3400);
