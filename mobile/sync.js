// Four timestamps cancel the clock origin difference. Prefer short round
// trips, so a queued Wi-Fi packet can't move the playback clock by seconds.
export class Session {
  constructor(callbacks) {
    this.events = callbacks;
    this.samples = [];
    this.rtt = null;
    this.offset = null;
    this.retry = 300;
    this.start();
    document.addEventListener("visibilitychange", () => {
      if (!document.hidden) this.refresh();
    });
    window.addEventListener("pageshow", e => { if (e.persisted) this.refresh(); });
    window.addEventListener("online", () => this.refresh());
    this.heartbeat = setInterval(() => {
      if (performance.now() - this.lastReply > 7500) this.disconnect();
      else this.ping();
    }, 1800);
  }
  start() {
    clearTimeout(this.timer);
    this.lastReply = performance.now();
    const url = new URL("sync", location.href);
    url.protocol = "ws:";
    const ws = this.ws = new WebSocket(url);
    ws.onopen = () => {
      if (this.ws !== ws) return;
      this.retry = 300;
      this.burst();
    };
    ws.onmessage = event => {
      if (this.ws !== ws) return;
      const now = this.lastReply = performance.now();
      const m = JSON.parse(event.data);
      if (m.type === "pong") {
        const rtt = Math.max(0, now - m.t - (m.sent - m.received));
        if (rtt > 2000) return;
        const offset = (m.received - m.t + m.sent - now) / 2;
        this.samples.push({rtt, offset});
        if (this.samples.length > 10) this.samples.shift();
        const best = [...this.samples].sort((a,b) => a.rtt - b.rtt).slice(0,3);
        this.offset = best.reduce((sum, s) => sum + s.offset, 0) / best.length;
        this.rtt = Math.round(rtt);
        this.events.clock();
      } else if (m.type === "state") {
        if (this.offset === null) this.offset = m.now - now;
        this.events.state(m);
      }
    };
    ws.onclose = ws.onerror = () => { if (this.ws === ws) this.disconnect(); };
  }
  get connected() { return this.ws?.readyState === WebSocket.OPEN; }
  get now() { return performance.now() + (this.offset ?? 0); }
  send(data) { if (this.connected) this.ws.send(JSON.stringify(data)); }
  ping() {
    if (this.connected && this.events.running?.() && this.offset!==null && this.samples.length>0) {
      // Keep the socket alive without a round trip or media position updates.
      if (performance.now()-(this.lastKeepAlive??-Infinity)>7000) {
        this.lastKeepAlive=performance.now();
        this.send({type:"keepalive"});
      }
      return;
    }
    if (this.connected) this.send({type:"ping", t:performance.now(), rtt:this.rtt, ...this.events.report()});
  }
  burst() {
    clearInterval(this.probes);
    let count = 0;
    this.ping();
    this.probes = setInterval(() => {
      this.ping();
      if (++count === 4) clearInterval(this.probes);
    }, 180);
  }
  refresh() {
    if (!this.connected || performance.now() - this.lastReply > 7500) {
      this.disconnect(true);
      return;
    }
    this.samples = [];
    this.offset = null;
    this.send({type:"hello"});
    this.burst();
  }
  disconnect(immediate = false) {
    if (!this.ws && !immediate) return;
    const old = this.ws;
    this.ws = null;
    old?.close();
    clearInterval(this.probes);
    clearTimeout(this.timer);
    this.samples = [];
    this.rtt = this.offset = null;
    this.events.offline();
    this.timer = setTimeout(() => this.start(), immediate ? 0 : this.retry);
    this.retry = Math.min(5000, this.retry * 1.7);
  }
}

export function target(state, now) {
  const a = state.next && now >= state.next.at ? state.next : state.current;
  const pos = a.pos + (a.playing ? Math.max(0, now - a.at) * a.rate : 0);
  return {...a, pos:Math.min(pos, state.media.duration), playing:a.playing && pos < state.media.duration};
}

export async function fingerprint(file) {
  const length = Math.min(32768, file.size);
  let hash = 2166136261;
  for (const pos of [0, Math.floor((file.size - length) / 2), file.size - length]) {
    const bytes = new Uint8Array(await file.slice(pos, pos + length).arrayBuffer());
    for (const byte of bytes) hash = Math.imul(hash ^ byte, 16777619);
  }
  return (hash >>> 0).toString(16).padStart(8, "0");
}
