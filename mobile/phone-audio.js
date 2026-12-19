// Shared PCM decoder for LAN listening and the online WebRTC sender.
window.PhoneAudio = class {
  constructor(forBroadcast = false) {
    const Context = window.AudioContext || window.webkitAudioContext;
    this.context = new Context({sampleRate: 48000});
    this.destination = forBroadcast ? this.context.createMediaStreamDestination() : this.context.destination;
    this.next = 0;
  }

  resume() { return this.context.resume(); }

  push(bytes) {
    const ctx = this.context;
    if (ctx.state !== "running" || bytes.byteLength % 4 || !bytes.byteLength) return;
    // Drop excess buffered audio instead of continually increasing the delay.
    if (this.next > ctx.currentTime + 0.3) return;
    if (this.next < ctx.currentTime + 0.01) this.next = ctx.currentTime + 0.10;
    const frames = bytes.byteLength / 4;
    const pcm = new DataView(bytes);
    const buffer = ctx.createBuffer(2, frames, 48000);
    const left = buffer.getChannelData(0), right = buffer.getChannelData(1);
    for (let i = 0; i < frames; i++) {
      left[i] = pcm.getInt16(i * 4, true) / 32768;
      right[i] = pcm.getInt16(i * 4 + 2, true) / 32768;
    }
    const source = ctx.createBufferSource();
    source.buffer = buffer;
    source.connect(this.destination);
    source.onended = () => source.disconnect();
    source.start(this.next);
    this.next += buffer.duration;
  }

  close() {
    this.destination.stream?.getTracks().forEach(track => track.stop());
    this.context.close().catch(() => {});
  }
};
