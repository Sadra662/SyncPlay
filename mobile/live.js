"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const host = location.hostname === "127.0.0.1" &&
    new URLSearchParams(location.search).get("invite") === "1";
  const info = key => I18n.text($("info"), key);
  let audio, socket, reconnect, listening = false;
  $("hostLive").hidden = !host;
  $("listen").hidden = host;
  $("listen").disabled = true;
  function send(type) {
    if (socket?.readyState === WebSocket.OPEN) socket.send(JSON.stringify({type}));
  }
  function connect() {
    socket = new WebSocket(location.origin.replace(/^http/, "ws") + location.pathname + "sync");
    socket.binaryType = "arraybuffer";
    socket.onopen = () => {
      $("listen").disabled = false;
      if (listening) send("listen");
    };
    socket.onmessage = event => {
      if (event.data instanceof ArrayBuffer) {
        if (listening) audio?.push(event.data);
        return;
      }
      let data;
      try { data = JSON.parse(event.data); } catch { return; }
      if (data.type !== "live") return;
      $("inviteLink").value = data.inviteUrl;
      I18n.text($("count"), t => t("دستگاه‌ها") + " · " + data.devices);
      info(host ? (data.audioDetected ? "در حال اشتراک صدای گوشی" : "هنوز صدایی دریافت نشده است. پخش را در برنامهٔ موسیقی شروع کنید.") : listening ? "در حال شنیدن صدای گوشی" : "برای شنیدن صدا دکمهٔ پخش را بزنید.");
    };
    socket.onclose = () => {
      $("listen").disabled = true;
      info("ارتباط با میزبان قطع شد. در حال تلاش دوباره…");
      reconnect = setTimeout(connect, 1800);
    };
  }
  $("listen").onclick = async () => {
    if (listening) {
      listening = false;
      send("mute");
      audio?.close(); audio = null;
      I18n.text($("listen"), "شنیدن صدای میزبان");
      return;
    }
    try {
      audio = new PhoneAudio();
      await audio.resume();
      listening = true;
      send("listen");
      I18n.text($("listen"), "قطع صدای زنده");
    } catch {
      audio?.close(); audio = null;
      info("این مرورگر نمی‌تواند صدای زنده را پخش کند.");
    }
  };
  $("copyInvite").onclick = async () => {
    const link = $("inviteLink");
    try { await navigator.clipboard.writeText(link.value); }
    catch {
      link.select();
      if (!document.execCommand("copy")) { I18n.text($("copyInvite"), "لینک را نگه دارید و کپی کنید"); return; }
    }
    I18n.text($("copyInvite"), "کپی شد");
  };
  window.nearbyDevices = devices => {
    const list = $("hostList");
    list.replaceChildren();
    for (const device of devices) {
      if (!/^[a-f0-9]{32}$/.test(device.id)) continue;
      const link = document.createElement("a");
      link.className = "peer";
      link.href = "device/" + device.id;
      const name = document.createElement("b"), action = document.createElement("small");
      name.textContent = device.name;
      I18n.text(action, "دعوت");
      link.append(name, action);
      list.append(link);
    }
  };
  window.addEventListener("pagehide", () => {
    clearTimeout(reconnect);
    if (socket) { socket.onclose = null; socket.close(); }
    audio?.close();
  });
  connect();
})();
