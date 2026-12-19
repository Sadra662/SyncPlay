import {Session, target, fingerprint} from "./sync.js";

const $ = id => document.getElementById(id);
const video = $("film"), slider = $("position"), player = $("player");
const home = location.origin === "https://appassets.androidplatform.net" && location.pathname === "/mobile/index.html";
let state, localURL, armed = false, dragging = false, failure = "", playingPromise;
let localFile = null, localReady = false, localVariant = false, lanEnabled = false, sourceRevision = 0;
let deadline, lastSeek = -Infinity, seekId = -1, lastRate = 1, captions, noticeTimer;
let rateAdjusted = -Infinity, lastPosition = -1, moving = false, seekCost = 0;
let correctedPause = -1;
let largeLocalDriftSince = null;
let awaitingState = true, resuming = false;
let showInvitation = new URLSearchParams(location.search).get("invite") === "1";
const time = ms => {
  const secs = Math.floor(ms / 1000), h = Math.floor(secs / 3600);
  return [h || null, Math.floor(secs / 60) % 60, secs % 60]
    .filter(n => n !== null).map((v,i) => h && !i ? v : String(v).padStart(2, "0")).join(":");
};
function notice(text = "") {
  clearTimeout(noticeTimer);
  $("notice").textContent = text;
  $("notice").hidden = !text;
  if (text) noticeTimer = setTimeout(() => notice(), 5500);
}
function overlay(text = "") {
  $("message").textContent = text;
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
  $("status").textContent = text;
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
  $("toggle").setAttribute("aria-label", desired?.playing ? "مکث" : "پخش");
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
  sourceRevision++;
  video.pause();
  playingPromise = null;
  armed = false;
  failure = "";
  seekId = -1;
  lastSeek = -Infinity;
  lastPosition = -1;
  moving = false;
  seekCost = 0;
  largeLocalDriftSince = null;
  correctedPause = -1;
  lastRate = null;
  rateAdjusted = -Infinity;
  if (localURL) URL.revokeObjectURL(localURL);
  localFile = file;
  localReady = false;
  localVariant = variant;
  lanEnabled = useLan;
  localURL = null;
  video.preload = file ? "auto" : "metadata";
  if (file) {
    const type = /\.mov$/i.test(file.name) ? "video/quicktime" : "video/mp4";
    localURL = URL.createObjectURL(file.type === type ? file : file.slice(0, file.size, type));
  }
  const hosted = state?.hostName ? "پخش از میزبان " + state.hostName : "پخش از ویندوز";
  $("source").textContent = file ? "فایل روی دستگاه" : useLan ? hosted : "";
  $("lan").textContent = hosted;
  $("lan").hidden = !state?.media || useLan;
  $("activate").textContent = variant ? "نسخهٔ همان فیلم است؛ همگام کن" : "فعال کردن پخش روی این دستگاه";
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
      resuming = false;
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
  clock() {
    $("ping").textContent = session.rtt + " ms";
    schedule();
  },
  offline() {
    clearTimeout(deadline);
    awaitingState = true;
    resuming = armed;
    moving = false;
    lastPosition = -1;
    correctedPause = -1;
    seekCost = 0;
    largeLocalDriftSince = null;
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
  if (video.readyState && Math.abs(video.currentTime * 1000 - a.pos) > 15) {
    video.currentTime = Math.min(video.duration, a.pos / 1000);
    seekId = a.seek;
    lastSeek = performance.now();
  }
  requestPlay();
  if (!a.playing) video.pause();
  follow();
}
function follow() {
  if (awaitingState || !state?.media || !session.connected || session.offset === null) return;
  const a = target(state, session.now);
  if (!dragging) progress(a.pos);
  if (!armed || failure || !video.readyState) {
    $("drift").textContent = "—";
    return;
  }
  const now = performance.now();
  const elapsed = now - lastSeek;
  if (a.playing && !video.seeking && !video.paused && lastPosition >= 0 &&
      video.currentTime > lastPosition && video.currentTime - lastPosition < .65) moving = true;
  lastPosition = video.currentTime;
  const localEnd = localURL && Number.isFinite(video.duration) ? video.duration * 1000 : Infinity;
  const desiredPosition = Math.min(a.pos, localEnd);
  let error = video.currentTime * 1000 - desiredPosition;
  const distance = Math.abs(error);
  $("drift").textContent = video.seeking || video.readyState < 2 ? "—" :
    (error >= .5 ? "+" : "") + Math.round(error) + " ms";
  if (!a.playing) {
    moving = false;
    if (!video.paused) video.pause();
  }
  // The host may have kept playing while this device was disconnected,
  // without incrementing the shared seek counter. Catch up once on rejoin.
  const jumped = a.seek !== seekId || (resuming && distance > 100);
  resuming = false;
  const settled = moving && elapsed > 1400 && !video.seeking && video.readyState >= 3;
  // A local decoder may need to rebuild its buffer after every seek. Let
  // moderate drift settle by adjusting speed, and require sustained evidence
  // of a large error before interrupting playback again.
  if (localURL && a.playing && !jumped && settled && !video.paused && distance > 1100)
    largeLocalDriftSince ??= now;
  else largeLocalDriftSince = null;
  const stale = a.playing ? (localURL
    ? largeLocalDriftSince !== null && now - largeLocalDriftSince >= 2000 && elapsed >= 7000
    : distance > 190 && moving && elapsed > 1050 && video.readyState >= 3)
    : distance > 48 && elapsed > 450 && correctedPause !== a.rev;
  if (jumped || (stale && !video.seeking)) {
    if (distance > 15 || (video.ended && a.playing)) {
      const end = Number.isFinite(video.duration) ? video.duration : state.media.duration / 1000;
      // Some decoders need a noticeable interval to show the first frame after
      // each seek. Estimate that cost only during automatic moving corrections.
      if (a.playing && !jumped && !localURL)
        seekCost = Math.max(0, Math.min(95, seekCost - .55 * error / a.rate));
      const advance = a.playing && end * 1000 - a.pos > 600 ? seekCost * a.rate : 0;
      if (!a.playing && !jumped) correctedPause = a.rev;
      video.currentTime = Math.min(end, (a.pos + advance) / 1000);
      lastSeek = now;
      moving = false;
      largeLocalDriftSince = null;
      lastPosition = video.currentTime;
    }
    seekId = a.seek;
    error = 0;
  }
  // Small errors converge without flushing the browser's decode buffer.
  let tweak = 0;
  if (a.playing && settled && moving && Math.abs(error) > (localURL ? 80 : 48)) {
    if (localURL) tweak = Math.max(-.06, Math.min(.06, -Math.round(error / 50) / 100)) * a.rate;
    else if (Math.abs(error) < 190) tweak = -Math.sign(error) * .06;
  }
  const rate = a.rate + tweak;
  if (jumped || lastRate !== a.rate || (Math.abs(video.playbackRate - rate) > .005 &&
      (!a.playing || (settled && now - rateAdjusted > 950)))) {
    if (lastRate !== a.rate) video.defaultPlaybackRate = a.rate;
    video.playbackRate = rate;
    lastRate = a.rate;
    rateAdjusted = now;
  }
  if (a.playing && video.paused && !video.seeking && !video.ended && !document.hidden) requestPlay();
}
if (session) setInterval(follow, 140);
video.addEventListener("seeked", () => follow());
video.addEventListener("loadedmetadata", () => {
  if (localURL && video.currentSrc === localURL) {
    const length = video.duration * 1000;
    const expected = state.media.duration;
    const tolerance = Math.min(1000, Math.max(125, expected * .02));
    if (!Number.isFinite(length) || Math.abs(length - expected) > tolerance) {
      resetSource();
      failure = "مدت این فایل با فیلم میزبان هم‌خوان نیست. نسخهٔ همان تدوین را انتخاب کنید.";
      overlay(sourceMessage());
      return;
    }
    localReady = true;
    overlay(sourceMessage());
  }
  follow();
});
video.addEventListener("canplay", () => follow());
video.addEventListener("error", () => {
  if (!state?.media || !video.error || !video.getAttribute("src")) return;
  if (localURL) {
    failure = "مرورگر فایل محلی را باز نکرد. نسخهٔ MOV یا MP4 با تصویر H.264 و صدای AAC را انتخاب کنید.";
    overlay(sourceMessage());
    controls();
    return;
  }
  failure = video.error.code === 2 ? "دریافت فیلم متوقف شد. همگام‌سازی دوباره را بزنید." :
    "این فایل روی دستگاه پخش نشد. نسخهٔ MP4 با تصویر H.264 و صدای AAC را امتحان کنید.";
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
  seekId = -1;
  session.refresh();
};
$("local").onclick = () => $("localFile").click();
$("lan").onclick = () => resetSource(null, true);
$("invite").onclick = () => {
  const image = $("inviteImage");
  const link = $("inviteLink");
  $("copyInvite").textContent = "کپی لینک";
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
    $("copyInvite").textContent = "کپی شد";
  } catch {
    $("copyInvite").textContent = "لینک را نگه دارید و کپی کنید";
  }
};
$("localFile").onchange = async e => {
  const file = e.target.files[0], media = state?.media, revision = ++sourceRevision;
  e.target.value = "";
  if (!file || !media) return;
  if (!/\.(mov|mp4)$/i.test(file.name) || !file.size)
    return notice("فایل ویدیوی MOV یا MP4 انتخاب کنید.");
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
  $("expand").setAttribute("aria-label", on ? "خروج از تمام‌صفحه" : "تمام‌صفحه");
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
video.addEventListener("play", reveal);
video.addEventListener("pause", reveal);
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
  status("آمادهٔ اتصال", false);
}
controls();
