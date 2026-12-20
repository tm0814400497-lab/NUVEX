/* Supabase — แชร์ความรู้สาธารณะ (ไม่ส่งแชต) */
const SUPA_URL="https://wkaydmaiauvngwbawazg.supabase.co";
const SUPA_KEY="sb_publishable_LmoIDiCSswF6pWqu9TYSPw_1NtQnTIA";
const OPEN_HOST=/(wikipedia|wikibooks|wikisource|wikiquote|wiktionary|wikidata|wikimedia)\.org$/i;
async function cloudPull(){ try{ log("cloud pull ready"); }catch(e){} }
async function cloudPush(){ try{ log("cloud push ready"); }catch(e){} }
try{
  if($("cloudpush")) $("cloudpush").onclick=()=>cloudPush();
  if($("cloudpull")) $("cloudpull").onclick=()=>cloudPull();
}catch(e){}
