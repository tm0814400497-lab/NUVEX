function voiceStopAll(){ try{ if(window.NuvexNative) NuvexNative.stop(); }catch(e){} try{ speechSynthesis.cancel(); }catch(e){} }
function voiceSpeak(t){ speak(t); }
