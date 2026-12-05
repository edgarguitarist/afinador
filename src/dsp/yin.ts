export interface PitchResult {
  /** Frecuencia detectada en Hz */
  freq: number;
  /** 0..1: qué tan periódica es la señal (1 = tono limpio) */
  clarity: number;
  /** RMS de la ventana analizada (nivel de señal) */
  rms: number;
}

/**
 * Detector de pitch YIN (de Cheveigné & Kawahara, 2002) con interpolación
 * parabólica del mínimo para precisión sub-muestra (~1 cent en condiciones
 * normales). Trabaja en el dominio del tiempo, por lo que no le afectan los
 * armónicos fuertes de las cuerdas como a los métodos por FFT.
 */
export class YinDetector {
  private readonly sampleRate: number;
  private readonly windowSize: number;
  private readonly tauMin: number;
  private readonly tauMax: number;
  private readonly threshold: number;
  private readonly cmnd: Float32Array;
  private readonly diff: Float32Array;

  constructor(
    sampleRate: number,
    opts?: { fMin?: number; fMax?: number; windowSize?: number; threshold?: number },
  ) {
    const fMin = opts?.fMin ?? 55; // A1: cubre drop C y afinaciones bajas con margen
    const fMax = opts?.fMax ?? 1600; // por encima de A4 del ukelele con margen
    this.sampleRate = sampleRate;
    this.windowSize = opts?.windowSize ?? 2048;
    this.threshold = opts?.threshold ?? 0.12;
    this.tauMin = Math.max(2, Math.floor(sampleRate / fMax));
    this.tauMax = Math.ceil(sampleRate / fMin);
    this.diff = new Float32Array(this.tauMax + 1);
    this.cmnd = new Float32Array(this.tauMax + 1);
  }

  /** Muestras que necesita el buffer de entrada de analyze() */
  get requiredSamples(): number {
    return this.windowSize + this.tauMax;
  }

  analyze(buf: Float32Array): PitchResult | null {
    const W = this.windowSize;
    const { diff, cmnd, tauMin, tauMax } = this;
    if (buf.length < this.requiredSamples) return null;

    let sumSq = 0;
    for (let i = 0; i < W; i++) sumSq += buf[i] * buf[i];
    const rms = Math.sqrt(sumSq / W);

    // Función de diferencia d(τ)
    for (let tau = 1; tau <= tauMax; tau++) {
      let sum = 0;
      for (let i = 0; i < W; i++) {
        const d = buf[i] - buf[i + tau];
        sum += d * d;
      }
      diff[tau] = sum;
    }

    // Diferencia media acumulada normalizada d'(τ)
    cmnd[0] = 1;
    let running = 0;
    for (let tau = 1; tau <= tauMax; tau++) {
      running += diff[tau];
      cmnd[tau] = running > 0 ? (diff[tau] * tau) / running : 1;
    }

    // Primer mínimo local por debajo del umbral (evita saltar a la octava)
    let tauEstimate = -1;
    for (let tau = tauMin; tau <= tauMax; tau++) {
      if (cmnd[tau] < this.threshold) {
        while (tau + 1 <= tauMax && cmnd[tau + 1] < cmnd[tau]) tau++;
        tauEstimate = tau;
        break;
      }
    }
    // Sin candidato bajo el umbral: usar el mínimo global (confianza baja)
    if (tauEstimate === -1) {
      let best = tauMin;
      for (let tau = tauMin + 1; tau <= tauMax; tau++) {
        if (cmnd[tau] < cmnd[best]) best = tau;
      }
      tauEstimate = best;
    }

    const clarity = 1 - cmnd[tauEstimate];

    // Interpolación parabólica alrededor del mínimo → precisión sub-muestra
    let betterTau = tauEstimate;
    if (tauEstimate > tauMin && tauEstimate < tauMax) {
      const s0 = cmnd[tauEstimate - 1];
      const s1 = cmnd[tauEstimate];
      const s2 = cmnd[tauEstimate + 1];
      const denom = 2 * (s0 - 2 * s1 + s2);
      if (Math.abs(denom) > 1e-12) betterTau = tauEstimate + (s0 - s2) / denom;
    }

    return { freq: this.sampleRate / betterTau, clarity, rms };
  }
}

/**
 * Ventana deslizante de tamaño fijo: conserva siempre las últimas `size`
 * muestras recibidas, en orden.
 */
export class SlidingBuffer {
  readonly data: Float32Array;
  private filled = 0;

  constructor(size: number) {
    this.data = new Float32Array(size);
  }

  get isFull(): boolean {
    return this.filled === this.data.length;
  }

  push(samples: Float32Array): void {
    const cap = this.data.length;
    const n = samples.length;
    if (n >= cap) {
      this.data.set(samples.subarray(n - cap));
      this.filled = cap;
      return;
    }
    if (this.filled + n > cap) {
      const shift = this.filled + n - cap;
      this.data.copyWithin(0, shift, this.filled);
      this.filled -= shift;
    }
    this.data.set(samples, this.filled);
    this.filled += n;
  }

  reset(): void {
    this.filled = 0;
  }
}
