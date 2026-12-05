export interface MicInfo {
  deviceId: string;
  label: string;
}

// AudioWorklet que corre en el hilo de audio: acumula bloques de 128 muestras
// y envía paquetes de 1024 al hilo principal. Va inline como blob para no
// depender de rutas de despliegue ni del bundler.
const WORKLET_CODE = `
class CaptureProcessor extends AudioWorkletProcessor {
  constructor() {
    super();
    this._buf = new Float32Array(1024);
    this._len = 0;
  }
  process(inputs) {
    const ch = inputs[0] && inputs[0][0];
    if (ch) {
      let off = 0;
      while (off < ch.length) {
        const n = Math.min(ch.length - off, this._buf.length - this._len);
        this._buf.set(ch.subarray(off, off + n), this._len);
        this._len += n;
        off += n;
        if (this._len === this._buf.length) {
          this.port.postMessage(this._buf);
          this._len = 0;
        }
      }
    }
    return true;
  }
}
registerProcessor('capture-processor', CaptureProcessor);
`;

/**
 * Captura de micrófono con la señal más cruda que permite el navegador:
 * sin cancelación de eco, sin supresión de ruido y sin control automático
 * de ganancia (los tres distorsionan la altura tonal percibida).
 */
export class AudioEngine {
  private ctx: AudioContext | null = null;
  private stream: MediaStream | null = null;
  private source: MediaStreamAudioSourceNode | null = null;
  private worklet: AudioWorkletNode | null = null;
  private sink: GainNode | null = null;
  private workletUrl: string | null = null;

  onSamples: ((samples: Float32Array) => void) | null = null;

  get sampleRate(): number {
    return this.ctx?.sampleRate ?? 48000;
  }

  get running(): boolean {
    return this.ctx !== null;
  }

  async start(deviceId?: string): Promise<void> {
    await this.stop();

    this.stream = await navigator.mediaDevices.getUserMedia({
      audio: {
        deviceId: deviceId ? { exact: deviceId } : undefined,
        echoCancellation: false,
        noiseSuppression: false,
        autoGainControl: false,
        channelCount: 1,
      },
    });

    this.ctx = new AudioContext({ latencyHint: 'interactive' });
    this.workletUrl = URL.createObjectURL(
      new Blob([WORKLET_CODE], { type: 'application/javascript' }),
    );
    await this.ctx.audioWorklet.addModule(this.workletUrl);

    this.source = this.ctx.createMediaStreamSource(this.stream);
    this.worklet = new AudioWorkletNode(this.ctx, 'capture-processor', {
      numberOfInputs: 1,
      numberOfOutputs: 1,
      channelCount: 1,
    });
    this.worklet.port.onmessage = (e) => this.onSamples?.(e.data as Float32Array);

    // Un sink silencioso hacia destination garantiza que el grafo procese
    // en todos los navegadores (Safari no "tira" de nodos sueltos).
    this.sink = this.ctx.createGain();
    this.sink.gain.value = 0;
    this.source.connect(this.worklet);
    this.worklet.connect(this.sink);
    this.sink.connect(this.ctx.destination);

    await this.ctx.resume();
  }

  async resume(): Promise<void> {
    if (this.ctx && this.ctx.state === 'suspended') await this.ctx.resume();
  }

  async stop(): Promise<void> {
    if (this.worklet) {
      this.worklet.port.onmessage = null;
      this.worklet.disconnect();
    }
    this.source?.disconnect();
    this.sink?.disconnect();
    this.stream?.getTracks().forEach((t) => t.stop());
    if (this.workletUrl) URL.revokeObjectURL(this.workletUrl);
    if (this.ctx) await this.ctx.close().catch(() => {});
    this.ctx = null;
    this.stream = null;
    this.source = null;
    this.worklet = null;
    this.sink = null;
    this.workletUrl = null;
  }

  /** Micrófonos disponibles; las etiquetas reales solo aparecen tras conceder permiso */
  static async listMics(): Promise<MicInfo[]> {
    const devices = await navigator.mediaDevices.enumerateDevices();
    return devices
      .filter((d) => d.kind === 'audioinput')
      .map((d, i) => ({ deviceId: d.deviceId, label: d.label || `Micrófono ${i + 1}` }));
  }
}
