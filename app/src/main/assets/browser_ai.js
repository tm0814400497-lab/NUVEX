/* NUVEX Browser AI command bridge */
(function(){
 const $=id=>document.getElementById(id);
 const panel=$("nuvexBrowserPanel");
 function status(t){const n=$("nuvexBrowserStatus");if(n)n.textContent=t;}
 function open(url){
   if(!window.NuvexNative||!NuvexNative.openBrowser){status("ต้องเปิดผ่านแอป Android เพื่อใช้ Browser");return false;}
   try{NuvexNative.openBrowser(url||"https://www.google.com");status("เปิด Browser แล้ว");return true;}
   catch(e){status("เปิด Browser ไม่สำเร็จ: "+e.message);return false;}
 }
 window.nuvexHandleBrowserCommand=function(q){
   const s=String(q||"").trim();
   if(/^(เปิดเบราว์เซอร์|เปิดบราวเซอร์|เปิด browser|browser)$/i.test(s)){open("https://www.google.com");return "เปิด NUVEX Browser แล้วครับ";}
   const m=s.match(/^(?:เปิดเว็บ|เข้าเว็บ|เปิดเว็บไซต์|browse to|open website|open url)\s+(https?:\/\/\S+|[a-z0-9.-]+\.[a-z]{2,}(?:\/\S*)?)$/i);
   if(m){const u=/^https?:\/\//i.test(m[1])?m[1]:"https://"+m[1];open(u);return "กำลังเปิดเว็บไซต์ "+u+" ใน NUVEX Browser ครับ";}
   if(/^(ย้อนกลับ|กลับหน้าเดิม|browser back)$/i.test(s)){status("ใช้ปุ่มย้อนกลับใน Browser");return "กดปุ่มย้อนกลับในแถบ Browser ได้เลยครับ";}
   return null;
 };
 if(!panel)return;
 $("nuvexBrowserGo").onclick=()=>open($("nuvexBrowserUrl").value);
 $("nuvexBrowserUrl").addEventListener("keydown",e=>{if(e.key==="Enter")open(e.target.value)});
 $("nuvexBrowserClose").onclick=()=>{panel.style.display="none";};
 $("nuvexBrowserBack").onclick=()=>status("ใช้ปุ่มย้อนกลับในหน้าต่าง Browser");
 $("nuvexBrowserForward").onclick=()=>status("ใช้ปุ่มถัดไปในหน้าต่าง Browser");
 $("nuvexBrowserReload").onclick=()=>status("ใช้ปุ่มโหลดใหม่ในหน้าต่าง Browser");
 $("nuvexBrowserCapture").onclick=()=>status("กดจับภาพจากหน้าต่าง Browser เพื่อบันทึกภาพหน้าปัจจุบัน");
 window.nuvexBrowserOpen=open;
})();
