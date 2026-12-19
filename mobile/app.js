import {Session, target, fingerprint} from "./sync.js";

const $ = id => document.getElementById(id);
const video = $("film"), slider = $("position"), player = $("player");
const home = location.origin === "https://appassets.androidplatform.net" && location.pathname === "/mobile/index.html";
let state, localURL, armed = false, dragging = false, failure = "", playingPromise;
let localFile = null, localReady = false, localVariant = false, lanEnabled = false, sourceRevision = 0;
let deadline, applied, captions, noticeTimer, audioStart;
let awaitingState = true;
const native = new URLSearchParams(location.search).get("native")==="1";
$("onlineLink").hidden=native;
let showInvitation = new URLSearchParams(location.search).get("invite") === "1";
const time = ms => {
  const secs = Math.floor(ms / 1000), h = Math.floor(secs / 3600);
  return [h || null, Math.floor(secs / 60) % 60, secs % 60]
    .filter(n => n !== null).map((v,i) => h && !i ? v : String(v).padStart(2, "0")).join(":");
};
function notice(text = "") {
  clearTimeout(noticeTimer);
  I18n.text($("notice"), text);
  $("notice").hidden = !text;
  if (text) noticeTimer = setTimeout(() => notice(), 5500);
}
function overlay(text = "") {
  I18n.text($("message"), text);
  $("message").hidden = !text;
  const ready = localURL ? localReady : lanEnabled;
  $("activate").hidden = !!text || armed || !state?.media || !ready;
}
function sourceMessage() {
  if (!state?.media) return "منتظر انتخاب فیلم روی میزبان";
  if (failure) return failure;
  if (localURL) return localReady ? "" : "در حال خواندن فایل روی دستگاه…";
  return lanEnabled ? "" : "نسخهٔ همین فیلم را از Files انتخاب کنید.";
}
function status(text, online) {
  I18n.text($("status"), text);
  $("status").classList.toggle("online", !!online);
}
function progress(pos) {
  slider.value = pos;
  slider.style.setProperty("--percent", (100 * pos / Number(slider.max)) + "%");
  $("elapsed").textContent = time(pos);
}
function controls() {
  const allow = !awaitingState && state?.shared && state.media && armed && !failure && session?.connected;
  for (const id of ["toggle","back","ahead","position","rates"]) $(id).disabled = !allow;
  const desired = state?.next ?? state?.current;
  $("toggle").classList.toggle("playing", !!desired?.playing);
  $("music").classList.toggle("music-playing", !video.paused && !video.ended);
  I18n.label($("toggle"), desired?.playing ? "مکث" : "پخش");
  $("rateLabel").textContent = (desired?.rate ?? 1) + "×";
  $("rates").value = desired?.rate ?? 1;
  $("devices").textContent = awaitingState ? "—" : state?.devices ?? "—";
  $("local").disabled = !state?.media;
  $("cc").disabled = !state?.media;
  $("expand").disabled = $("sound").disabled = !state?.media;
  $("align").disabled = !session;
  $("invite").disabled = !state || !session.connected;
  if (!allow) dragging = false;
}
function resetSource(file = null, useLan = false, variant = false) {
  audioStart=null;
  sourceRevision++;
  video.pause();
  playingPromise = null;
  armed = false;
  failure = "";
  applied = null;
  if (localURL) URL.revokeObjectURL(localURL);
  localFile = file;
  localReady = false;
  localVariant = variant;
  lanEnabled = useLan;
  localURL = null;
  video.preload = file ? "auto" : "metadata";
  if (file) {
    const type = /\.mp3$/i.test(file.name) ? "audio/mpeg" : /\.mov$/i.test(file.name) ? "video/quicktime" : "video/mp4";
    localURL = URL.createObjectURL(file.type === type ? file : file.slice(0, file.size, type));
  }
  const audio = state?.media?.contentType === "audio/mpeg";
  $("screen").classList.toggle("audio",audio);
  $("music").hidden = !audio;
  $("track").textContent = audio ? (file?.name ?? state.media.name).replace(/\.mp3$/i,"") : "";
  $("cc").hidden = $("expand").hidden = audio;
  $("localFile").accept = audio ? ".mp3,audio/mpeg" : ".mp4,.mov,video/mp4,video/quicktime";
  const hostName = state?.hostName;
  const hosted = hostName ? t => t("پخش از میزبان") + " " + t(hostName) : "پخش از ویندوز";
  I18n.text($("source"), file ? "فایل روی دستگاه" : useLan ? hosted : "");
  I18n.text($("lan"), hosted);
  $("lan").hidden = !state?.media || useLan;
  I18n.text($("activate"), variant ? "این همان نسخه است؛ همگام کن" : file ? "فعال کردن فایل محلی" : "فعال کردن پخش از میزبان");
  if (state?.media) {
    if (localURL) video.src = localURL;
    else video.removeAttribute("src");
    slider.max = state.media.duration;
    $("duration").textContent = time(state.media.duration);
    $("fileName").textContent = file?.name ?? state.media.name;
  } else {
    video.removeAttribute("src");
    $("fileName").textContent = "SyncPlay";
    $("duration").textContent = "00:00";
    progress(0);
  }
  overlay(sourceMessage());
  video.load();
  controls();
}

const session = home ? null : new Session({
  state(data) {
    const changed = !state || state.id !== data.id;
    if (!changed && state.media) data.media ??= state.media;
    if (data.id && !data.media) { session.send({type:"hello"}); return; }
    state = data;
    awaitingState = false;
    if (changed) {
      clearCaptions();
      // Start Matroska rooms without a media request. Safari can join with a
      // matching local edit while VLC plays the original.
      resetSource(null, !!data.media && !/\.mkv$/i.test(data.media.name));
    }
    if (native && changed && lanEnabled) {
      armed=true;
      I18n.text($("source"), "آمادهٔ پخش از میزبان");
    }
    status(data.shared ? "متصل" : "فقط تماشا", true);
    overlay(sourceMessage());
    controls();
    if (showInvitation && data.hostName === "اندروید") {
      showInvitation = false;
      $("invite").click();
    }
    schedule();
  },
  running() { return armed && !video.paused && !video.ended; },
  clock() {
    $("ping").textContent = session.rtt + " ms";
  },
  offline() {
    audioStart=null;
    clearTimeout(deadline);
    awaitingState = true;
    applied = null;
    status("اتصال دوباره…", false);
    overlay("ارتباط با میزبان قطع شد. در حال تلاش دوباره…");
    $("ping").textContent = $("drift").textContent = $("devices").textContent = "—";
    video.pause();
    controls();
  },
  report() {
    const phase = failure ? "error" : !armed ? "blocked" : video.readyState < 3 || video.seeking
      ? "waiting" : video.paused ? "paused" : "playing";
    const drift = state?.media && armed && video.readyState >= 2 && session.offset !== null
      ? Math.round(video.currentTime * 1000 - target(state, session.now).pos) : null;
    return {phase, drift, mode:localURL ? "local" : "lan"};
  }
});
function schedule() {
  clearTimeout(deadline);
  if (awaitingState || !state?.media || session.offset === null) return;
  if(native && armed && lanEnabled && !video.getAttribute("src") &&
     (state.current.playing || state.next?.playing || state.current.pos>0 || state.next?.pos>0)) {
    video.preload="auto";
    video.src="movie/"+state.id;
    I18n.text($("source"), "پخش از میزبان");
  }
  const wait = state.next?.at - session.now;
  if (wait > 0) deadline = setTimeout(schedule, Math.ceil(wait));
  follow();
}

function requestPlay() {
  if (playingPromise) return;
  const task = video.play();
  playingPromise = task;
  task.catch(e => {
    if (e.name === "AbortError" || playingPromise !== task) return;
    armed = false;
    overlay(failure);
    controls();
  }).finally(() => { if (playingPromise === task) playingPromise = null; });
}
function activate() {
  if (!state?.media || failure || !session.connected || session.offset === null) return;
  if (localURL ? !localReady : !lanEnabled) return;
  // Defer every hosted video request until the user actually chooses to
  // play it. Joining a room and selecting a local file only use control data.
  if (lanEnabled && !video.getAttribute("src")) video.src = "movie/" + state.id;
  armed = true;
  overlay();
  controls();
  // Safari grants audible playback in a direct user gesture. Prime only this
  // element, leaving the room timeline unchanged when someone joins.
  const a = target(state, session.now);
  applied = null;
  requestPlay();
  if (!a.playing) video.pause();
  follow();
}
// Only a transport change, a source change or an explicit resync may touch the decoder.
// Pongs, device lists, progress updates and VLC clock reanchors are read-only.
function follow() {
  if (awaitingState || !state?.media || !session.connected || session.offset === null ||
      !armed || failure || !video.readyState) return;
  const a = target(state, session.now);
  const old = applied;
  if (old && old.seek===a.seek && old.rate===a.rate && old.playing===a.playing) return;
  applied = a;
  const starting = a.playing && !old?.playing;
  const move = !old || old.seek!==a.seek || (old.playing && !a.playing) || starting;
  // Capture the scheduled position at the start command. Audio devices can
  // open late, so measure startup once, independent of all later clock probes.
  audioStart = starting && state.media.contentType==="audio/mpeg"
    ? {anchor:a, at:performance.now()} : null;
  if (!a.playing && !video.paused) video.pause();
  if (move) {
    const end = Number.isFinite(video.duration) ? video.duration : state.media.duration/1000;
    const pos = Math.min(end,a.pos/1000);
    if (Math.abs(video.currentTime-pos) > .035 || (video.ended && a.playing)) video.currentTime = pos;
  }
  if (video.defaultPlaybackRate!==a.rate) video.defaultPlaybackRate=a.rate;
  if (video.playbackRate!==a.rate) video.playbackRate=a.rate;
  if (a.playing && video.paused && !video.ended && !document.hidden) requestPlay();
}
video.addEventListener("playing",()=>{
  const start=audioStart;
  audioStart=null;
  if (!start) return;
  setTimeout(()=>{
    if(applied!==start.anchor || !armed || awaitingState || failure || video.paused || video.seeking || video.ended) return;
    const wanted=(start.anchor.pos + (performance.now()-start.at)*start.anchor.rate)/1000;
    if(wanted<video.duration-.45 && Math.abs(video.currentTime-wanted)>.095) video.currentTime=wanted;
  },240);
});
function displayTime(){
  if (awaitingState || !state?.media || session.offset===null) return;
  const a=target(state,session.now);
  if (!video.paused) $("ping").textContent="—";
  if(!dragging) progress(armed && video.readyState>=2 ? Math.min(state.media.duration,video.currentTime*1000) : a.pos);
  const delta=Math.round(video.currentTime*1000-a.pos);
  $("drift").textContent=!armed||video.seeking||video.readyState<2 ? "—" : (delta>0?"+":"")+delta+" ms";
}
if (session) {
  if ("mediaSession" in navigator) {
    for (const [action,handler] of Object.entries({
      play:()=>command("play"),pause:()=>command("pause"),
      seekbackward:()=>command("skip",-10000),seekforward:()=>command("skip",10000),
      seekto:details=>command("seek",details.seekTime*1000)
    })) { try {navigator.mediaSession.setActionHandler(action,handler)}catch{} }
  }
  setInterval(displayTime,250);
  document.addEventListener("visibilitychange",()=>{if(!document.hidden) applied=null;});
}
video.addEventListener("seeked", () => {
  if (applied?.playing && armed && video.paused && !video.ended && !document.hidden && !awaitingState) requestPlay();
});
video.addEventListener("loadedmetadata", () => {
  if (localURL && video.currentSrc === localURL) {
    const length = video.duration * 1000;
    const expected = state.media.duration;
    const tolerance = Math.min(1000, Math.max(125, expected * .02));
    if (!Number.isFinite(length) || Math.abs(length - expected) > tolerance) {
      resetSource();
      failure = "مدت این فایل با فایل میزبان هم‌خوان نیست. همان نسخه را انتخاب کنید.";
      overlay(sourceMessage());
      return;
    }
    localReady = true;
    if(native && !localVariant) { armed=true; controls(); }
    overlay(sourceMessage());
  }
  follow();
});
video.addEventListener("canplay", () => follow());
video.addEventListener("error", () => {
  if (!state?.media || !video.error || !video.getAttribute("src")) return;
  if (localURL) {
    failure = state.media.contentType==="audio/mpeg" ? "فایل MP3 قابل پخش نیست." : "مرورگر فایل محلی را باز نکرد. نسخهٔ MOV یا MP4 با تصویر H.264 و صدای AAC را انتخاب کنید.";
    overlay(sourceMessage());
    controls();
    return;
  }
  failure = video.error.code === 2 ? "دریافت فایل متوقف شد. همگام‌سازی دوباره را بزنید." :
    state.media.contentType==="audio/mpeg" ? "این فایل MP3 روی دستگاه پخش نشد." : "این فایل روی دستگاه پخش نشد. نسخهٔ MP4 با تصویر H.264 و صدای AAC را امتحان کنید.";
  overlay(failure);
  controls();
});
$("activate").onclick = activate;
function command(op, value = 0) {
  if (state?.shared && state.media && armed && session.connected)
    session.send({type:"cmd", id:state.id, op, value});
}
$("toggle").onclick = () => command((state.next ?? state.current).playing ? "pause" : "play");
$("back").onclick = () => command("skip", -10000);
$("ahead").onclick = () => command("skip", 10000);
$("rates").onchange = e => command("rate", Number(e.target.value));
slider.oninput = () => { dragging = true; progress(Number(slider.value)); };
slider.onchange = () => { dragging = false; command("seek", Number(slider.value)); };
slider.onpointercancel = slider.onblur = () => { dragging = false; };
$("sound").onclick = () => {
  video.muted = !video.muted;
  $("sound").setAttribute("aria-pressed", video.muted);
};
$("align").onclick = () => {
  if (!session) return;
  $("align").classList.add("flash");
  setTimeout(() => $("align").classList.remove("flash"), 500);
  if (failure) resetSource(localFile, lanEnabled, localVariant);
  applied = null;
  session.refresh();
};
$("local").onclick = () => $("localFile").click();
$("lan").onclick = () => resetSource(null, true);
$("invite").onclick = () => {
  const image = $("inviteImage");
  const link = $("inviteLink");
  I18n.text($("copyInvite"), "کپی لینک");
  link.value = state.inviteUrl || new URL(".", location.href).href;
  $("inviteError").hidden = true;
  image.onerror = () => { image.hidden = true; $("inviteError").hidden = false; };
  image.onload = () => { image.hidden = false; };
  if (image.complete && !image.naturalWidth) image.removeAttribute("src");
  if (!image.hasAttribute("src")) image.src = "invite.png";
  $("inviteDialog").showModal();
};
$("copyInvite").onclick = async () => {
  const link = $("inviteLink");
  link.focus();
  link.select();
  link.setSelectionRange(0, link.value.length);
  try {
    // LAN HTTP pages normally have no asynchronous Clipboard API.
    if (navigator.clipboard?.writeText) await navigator.clipboard.writeText(link.value);
    else if (!document.execCommand("copy")) throw Error();
    I18n.text($("copyInvite"), "کپی شد");
  } catch {
    I18n.text($("copyInvite"), "لینک را نگه دارید و کپی کنید");
  }
};
$("localFile").onchange = async e => {
  const file = e.target.files[0], media = state?.media, revision = ++sourceRevision;
  e.target.value = "";
  if (!file || !media) return;
  const audio=media.contentType==="audio/mpeg";
  if (!(audio ? /\.mp3$/i : /\.(mov|mp4)$/i).test(file.name) || !file.size)
    return notice(audio ? "آهنگ MP3 انتخاب کنید." : "فایل ویدیوی MOV یا MP4 انتخاب کنید.");
  try {
    const sameFile = file.size === media.size && await fingerprint(file) === media.fingerprint;
    if (revision === sourceRevision && state?.id === media.id) resetSource(file, false, !sameFile);
  } catch {
    if (revision === sourceRevision) notice("خواندن فایل ممکن نشد.");
  }
};

function clearCaptions() {
  if (captions) {
    captions.mode = "hidden";
    for (const cue of Array.from(captions.cues ?? [])) captions.removeCue(cue);
    captions.mode = "disabled";
  }
  $("cc").setAttribute("aria-pressed", "false");
}
$("cc").onclick = () => {
  if (captions?.mode === "showing") clearCaptions();
  else $("subFile").click();
};
$("subFile").onchange = async e => {
  const file = e.target.files[0], id = state?.id;
  e.target.value = "";
  if (!file) return;
  try {
    if (file.size > 4 * 1024 * 1024) throw Error();
    const text = (await file.text()).replace(/\r/g, "");
    if (id !== state?.id) return;
    const seconds = stamp => stamp.replace(",", ".").split(":").reduce((v,p) => v * 60 + Number(p), 0);
    captions ??= video.addTextTrack("subtitles", "Local", "fa");
    captions.mode = "showing";
    for (const part of text.split(/\n\s*\n/)) {
      const m = part.match(/([\d:.,]+)\s*-->\s*([\d:.,]+)[^\n]*\n([\s\S]+)/);
      if (!m) continue;
      const start = seconds(m[1]), end = seconds(m[2]);
      if (start >= 0 && end > start) captions.addCue(new VTTCue(start, end, m[3].trim()));
    }
    if (!captions.cues?.length) throw Error();
    $("cc").setAttribute("aria-pressed", "true");
  } catch {
    clearCaptions();
    notice("زیرنویس SRT یا VTT با کدگذاری UTF-8 انتخاب کنید.");
  }
};

let hideTimer;
function reveal() {
  clearTimeout(hideTimer);
  player.classList.remove("quiet");
  if (player.classList.contains("full") && armed && !video.paused)
    hideTimer = setTimeout(() => player.classList.add("quiet"), 3200);
}
function fullscreen(on) {
  player.classList.toggle("full", on);
  $("expand").setAttribute("aria-pressed", on);
  I18n.label($("expand"), on ? "خروج از تمام‌صفحه" : "تمام‌صفحه");
  reveal();
}
$("expand").onclick = async () => {
  const on = !player.classList.contains("full");
  fullscreen(on);
  try {
    if (on) await player.requestFullscreen?.();
    else if (document.fullscreenElement) await document.exitFullscreen();
  } catch { /* iPhone fallback keeps the custom controls in a fixed viewport. */ }
};
document.addEventListener("fullscreenchange", () => fullscreen(!!document.fullscreenElement));
player.addEventListener("pointerdown", reveal);
player.addEventListener("pointermove", reveal);
video.addEventListener("play", () => { $("music").classList.add("music-playing"); reveal(); });
video.addEventListener("pause", () => { $("music").classList.remove("music-playing"); reveal(); });
video.addEventListener("ended", () => $("music").classList.remove("music-playing"));
document.addEventListener("keydown", e => {
  if (e.key === "Escape") fullscreen(false);
  if (["BUTTON","SELECT","INPUT"].includes(e.target.tagName)) return;
  const control = {" ":"toggle",ArrowLeft:"back",ArrowRight:"ahead",m:"sound",f:"expand"}[e.key];
  if (control) { e.preventDefault(); $(control).click(); }
});
if (home) {
  document.body.classList.add("app-home");
  $("homeScan").hidden = false;
  $("homeActions").hidden = false;
  status("آمادهٔ اتصال", true);
}
controls();

let lastList="";
window.nearbyDevices=(devices,me,hosting)=>{
  const signature=JSON.stringify([devices,me,hosting]);
  if(signature===lastList)return;
  lastList=signature;
  I18n.text($("myDevice"), t => t("این دستگاه ·") + " " + me);
  $("nearEmpty").hidden=devices.length>0;
  const list=$(hosting?"hostList":"nearList");
  list.replaceChildren();
  for(const d of devices) {
    if(!/^[a-f0-9]{32}$/.test(d.id))continue;
    const row=document.createElement("a"),name=document.createElement("b"),action=document.createElement("small");
    row.className="peer";
    row.href=(hosting?"device/":"/action/device/")+d.id;
    name.dir="auto";name.textContent=d.name;
    I18n.text(action, hosting?"دعوت":d.host?"پیوستن":"ساخت و دعوت");
    row.append(name,action);list.append(row);
  }
};
