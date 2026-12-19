"use strict";
(()=>{
const $=id=>document.getElementById(id), media=$("media"), file=$("file");
const info=key=>I18n.text($("info"), key);
function trackCard(audio, live = false) {
  $("roomMediaTitle").classList.toggle("live-card", audio);
  $("roomMediaTitle").querySelector(".music-icon").hidden = !audio;
  $("roomAudioType").hidden = !audio;
  $("roomAudioType").textContent = live ? "LIVE" : "MP3";
}
const guests=new Map(), prefix="syncplay-lan-14-";
let peer, host=false, control, key, src, remote, streamed, incoming, last, timer, start=0, latency=0;
const packaged = location.origin === "https://appassets.androidplatform.net";
let phoneSource = null;
$("phoneOnline").hidden = !packaged;
let preparedAudio = null;
$("phoneOnline").addEventListener("click", () => {
  if (!packaged || phoneSource || preparedAudio) return;
  try {
    preparedAudio = new PhoneAudio(true);
    preparedAudio.resume().catch(() => {});
  } catch {}
});
window.phoneAudioError = message => {
  preparedAudio?.close(); preparedAudio = null;
  info(message);
};
window.phoneAudioSignal = heard => I18n.text($("phoneStatus"), heard
  ? "در حال اشتراک صدای گوشی" : "هنوز صدایی دریافت نشده است. پخش را در برنامهٔ موسیقی شروع کنید.");
window.startPhoneAudio = async () => {
  if (!packaged || peer || phoneSource) return;
  try {
    phoneSource = preparedAudio || new PhoneAudio(true);
    preparedAudio = null;
    await phoneSource.resume();
    host = true;
    media.hidden = true;
    $("phoneHost").hidden = false;
    trackCard(true, true);
    I18n.text($("title"), "صدای زندهٔ گوشی");
    startPeer();
  } catch {
    location.href = "stop-audio";
  }
};
window.phoneAudioChunk = base64 => {
  if (!phoneSource) return;
  const raw = atob(base64), bytes = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i++) bytes[i] = raw.charCodeAt(i);
  phoneSource.push(bytes.buffer);
};
const alias=()=>$("alias").value.trim()||I18n.t("مهمان");
const digits=value=>value.replace(/[۰-۹٠-٩]/g,d=>String(d.charCodeAt(0)&15)).replace(/[^0-9]/g,"").slice(0,6);
$("number").oninput=e=>e.target.value=digits(e.target.value);
$("leave").onclick=()=>{
  if (phoneSource) { location.href = "stop-audio"; return; }
  if(peer||src) location.reload();else if(history.length>1)history.back();else window.close()
};
function code(){
  const data=new Uint32Array(1);
  do {crypto.getRandomValues(data)} while(data[0]>=4294800000);
  return String(100000+data[0]%900000);
}
function send(c,data){if(c?.open)c.send(data)}
function state(){
  return {type:"state",pos:media.currentTime,rate:media.playbackRate,playing:!media.paused&&!media.ended};
}
function publish(){
  if(!host||!Number.isFinite(media.duration))return;
  for(const [c,g] of guests)if(g.ok)send(c,state());
}
for(const type of ["play","pause","seeked","ratechange","ended"])media.addEventListener(type,publish);
function people(){
  const names=[...guests.values()].filter(g=>g.ok).map(g=>g.name);
  I18n.text($("people"), names.length ? t => t("همراهان ·")+" "+names.join(t("،")+" "):"کد را برای همراهانتان بفرستید.");
}
function sync(m){
  if(!remote || !Number.isFinite(m.pos) || !(m.rate>=.25&&m.rate<=4))return;
  last={...m,at:performance.now()};
  if(!src || streamed || !media.readyState)return;
  const pos=Math.min(media.duration,m.pos+(m.playing?latency*m.rate:0));
  if(!m.playing)media.pause();
  if(Math.abs(pos-media.currentTime)>.065)media.currentTime=pos;
  if(media.playbackRate!==m.rate)media.playbackRate=m.rate;
  if(m.playing && media.paused)play();
}
function play(){
  media.play().then(()=>{$("enable").hidden=true}).catch(()=>{$("enable").hidden=false});
}
$("enable").onclick=()=>{play(); if(!streamed)send(control,{type:"sync"})};
function disconnect(c){
  const g=guests.get(c);
  if(!g)return;
  guests.delete(c);g.row.remove();g.call?.close();clearTimeout(g.expiry);people();
}
function admission(c){
  if(!host || guests.size>=12){c.close();return}
  const name=String(c.metadata?.name||I18n.t("مهمان")).replace(/[\u0000-\u001f\u202a-\u202e]/g,"").slice(0,32);
  const row=document.createElement("div"),yes=document.createElement("button"),no=document.createElement("button");
  const g={name,row,ok:false};guests.set(c,g);
  c.on("close",()=>disconnect(c));c.on("error",()=>disconnect(c));
  c.on("open",()=>{
    if(!guests.has(c))return;
    const request = document.createElement("span");
    I18n.text(request, t => name + " " + t("درخواست ورود و دسترسی به پخش دارد.") + " ");
    row.append(request);
    I18n.text(yes, "پذیرش");I18n.text(no, "رد");
    row.append(yes,no);$("requests").append(row);
    no.onclick=()=>{send(c,{type:"denied"});setTimeout(()=>c.close(),300);disconnect(c)};
    g.expiry=setTimeout(no.onclick,45000);
    yes.onclick=()=>{
      if(!c.open)return;
      clearTimeout(g.expiry);g.ok=true;row.remove();people();
      send(c,{type:"ready",name:$("title").textContent,duration:phoneSource?1:media.duration,
        audio:!!phoneSource||media.classList.contains("audio"),live:!!phoneSource,
        capture:!!phoneSource||typeof media.captureStream==="function"||typeof media.mozCaptureStream==="function"});
      if (!phoneSource) send(c,state());
    };
  });
  c.on("data",m=>{
    if(!g.ok||!m||typeof m!=="object")return;
    if(m.type==="sync"&&!phoneSource)send(c,state());
    if(m.type==="probe")send(c,{type:"pong"});
    if(m.type==="local"){g.call?.close();g.call=null}
    if(m.type==="stream" && !g.call){
      try{
        const capture=media.captureStream||media.mozCaptureStream;
        const tracks=phoneSource ? phoneSource.destination.stream : capture.call(media);
        if(!tracks.getTracks().length)throw Error();
        const call=g.call=peer.call(c.peer,tracks);
        call.on("close",()=>{if(g.call===call)g.call=null});
        call.on("error",()=>{g.call=null;send(c,{type:"no-stream"})});
        info(phoneSource ? "در حال اشتراک صدای گوشی" : t => t("استریم برای")+" "+name+" "+t("آماده است. پخش را از اینجا کنترل کنید."));
      }catch{send(c,{type:"no-stream"})}
    }
  });
}
function connect(){
  info("در انتظار تأیید میزبان…");
  const c=control=peer.connect(prefix+key,{metadata:{name:alias()},serialization:"json",reliable:true});
  c.on("data",m=>{
    if(!m || typeof m!=="object")return;
    if(m.type==="denied"){fail("میزبان درخواست ورود را نپذیرفت.");return}
    if(m.type==="ready" && Number.isFinite(m.duration) && m.duration>0){
      clearTimeout(timer);
      remote=m;
      $("live").hidden=false;$("guest").hidden=false;
      $("title").textContent=String(m.name).slice(0,200);$("pin").textContent=key;
      media.classList.toggle("audio",!!m.audio);
      trackCard(!!m.audio, !!m.live);
      $("stream").hidden=!m.capture;
      $("localOnline").hidden=!!m.live;
      $("again").hidden=!!m.live;
      info(m.live?"برای شنیدن صدا دکمهٔ پخش را بزنید.":m.capture?"از میزبان استریم کنید یا همان فایل را انتخاب کنید.":"همان فایل را انتخاب کنید. مرورگر میزبان قابلیت ارسال استریم ندارد.");
      start=performance.now();send(c,{type:"probe"});
    }
    if(m.type==="pong")latency=Math.min(1,(performance.now()-start)/2000);
    if(m.type==="state")sync(m);
    if(m.type==="no-stream"){streamed=false;info("ابتدا میزبان پخش را شروع کند و دوباره امتحان کنید یا نسخهٔ محلی را انتخاب کنید.")}
  });
  c.on("close",()=>{if(control===c)fail("ارتباط با میزبان قطع شد. دوباره وارد شوید.")});
  c.on("error",()=>{if(control===c)fail("اتصال برقرار نشد. اینترنت و کد را بررسی کنید.")});
}
function fail(message){
  if (phoneSource) {
    phoneSource.close(); phoneSource=null;
    location.href = "stop-audio";
  }
  clearTimeout(timer);
  const old=peer;control=null;peer=null;remote=null;streamed=false;
  old?.destroy();media.pause();media.srcObject=null;media.removeAttribute("src");media.load();
  if(src)URL.revokeObjectURL(src);src=null;
  $("live").hidden=true;$("entry").hidden=false;$("guest").hidden=true;$("enable").hidden=true;
  I18n.text($("leave"), "بازگشت");info(message);
}
function startPeer(attempt=0){
  if(typeof Peer==="undefined")return fail("کتابخانهٔ اتصال بارگذاری نشد.");
  $("entry").hidden=true;I18n.text($("leave"), "خروج از اتاق");info("اتصال به سرویس اینترنتی…");
  clearTimeout(timer);
  timer=setTimeout(()=>fail("زمان اتصال تمام شد. اینترنت و کد را بررسی کنید."),host?20000:60000);
  if(host)key=code();
  const p=peer=new Peer(host?prefix+key:undefined,{secure:true});
  p.on("connection",admission);
  p.on("call",call=>{
    if(host||!remote||!streamed||call.peer!==control?.peer){call.close();return}
    incoming=call;
    call.on("stream",stream=>{
      if(!streamed||incoming!==call)return;
      media.srcObject=stream;play();info("پخش مستقیم از میزبان");
    });
    call.on("error",()=>info("استریم قطع شد. دوباره امتحان کنید."));
    call.answer();
  });
  p.on("open",()=>{
    if(p!==peer)return;
    if(!host){connect();return}
    clearTimeout(timer);$("live").hidden=false;$("pin").textContent=key;
    info(phoneSource?"در حال اشتراک صدای گوشی":"اتاق آماده است. فقط درخواست افراد مورد اعتماد را بپذیرید.");people();
  });
  p.on("error",e=>{
    if(p!==peer)return;
    if(host&&e.type==="unavailable-id"&&attempt<5){p.destroy();startPeer(attempt+1);return}
    if(host&&!$("live").hidden){info("مشکل در اتصال یک همراه. شبکه را بررسی کنید.");return}
    fail(e.type==="peer-unavailable"?"اتاق پیدا نشد. کد را بررسی کنید.":"اتصال به سرویس برقرار نشد. از شبکهٔ محلی یا اینترنت دیگری استفاده کنید.");
  });
}
$("create").onclick=()=>{host=true;file.click()};
$("join").onclick=()=>{key=digits($("number").value);if(key.length!==6)return info("کد ۶ رقمی را وارد کنید.");host=false;startPeer()};
$("localOnline").onclick=()=>file.click();
$("again").onclick=()=>{if(streamed)play();else send(control,{type:"sync"})};
$("stream").onclick=()=>{
  if(streamed && media.srcObject){play();return}
  streamed=true;
  media.pause();media.removeAttribute("src");media.srcObject=null;
  if(src)URL.revokeObjectURL(src);src=null;
  info("منتظر استریم میزبان…");send(control,{type:"stream"});
};
file.onchange=()=>{
  const selected=file.files[0];file.value="";
  if(!selected)return;
  const audio=/\.mp3$/i.test(selected.name);
  if(!/\.(mp3|mov|mp4)$/i.test(selected.name) || !selected.size || (!host&&audio!==!!remote?.audio))return info("نوع فایل را بررسی کنید.");
  if(!host){streamed=false;incoming?.close();send(control,{type:"local"})}
  if(src)URL.revokeObjectURL(src);
  media.srcObject=null;
  src=URL.createObjectURL(selected);
  media.classList.toggle("audio",audio);
  trackCard(audio);
  media.onloadedmetadata=()=>{
    if(!src || media.currentSrc!==src)return;
    if(!Number.isFinite(media.duration) || media.duration<=0)return info("مدت فایل قابل خواندن نیست.");
    if(host){$("title").textContent=selected.name;startPeer();return}
    if(!remote||Math.abs(media.duration-remote.duration)>1){
      media.removeAttribute("src");URL.revokeObjectURL(src);src=null;info("مدت فایل با نسخهٔ میزبان هم‌خوان نیست.");return;
    }
    info("فایل محلی آماده است. میزبان پخش را کنترل می‌کند.");send(control,{type:"sync"});
  };
  media.onerror=()=>{if(src)info("فایل در این مرورگر پخش نمی‌شود.")};
  media.src=src;media.load();
};
window.addEventListener("pagehide",()=>{preparedAudio?.close();phoneSource?.close();peer?.destroy()});
})();
