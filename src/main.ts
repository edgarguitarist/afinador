import './style.css';
import { registerSW } from 'virtual:pwa-register';
import { AudioEngine } from './audio/engine';
import { SlidingBuffer, YinDetector, type PitchResult } from './dsp/yin';
import { INSTRUMENTS, semiToFreq, semiToNote, type Tuning } from './tunings';

registerSW({ immediate: true });

// ── Preferencias persistentes ─────────────────────────────────

interface Prefs {
  instrumentId: string;
  tuningByInstrument: Record<string, string>;
  a4: number;
  micId: string;
}

const PREFS_KEY = 'afinador-prefs';
const CHROMATIC = 'chromatic';

function defaultPrefs(): Prefs {
  return { instrumentId: 'guitar', tuningByInstrument: {}, a4: 440, micId: '' };
}

function loadPrefs(): Prefs {
  try {
    const raw = localStorage.getItem(PREFS_KEY);
    if (raw) return { ...defaultPrefs(), ...JSON.parse(raw) };
  } catch {
    /* prefs corruptas: usar valores por defecto */
  }
  return defaultPrefs();
}

const prefs = loadPrefs();

function savePrefs(): void {
  localStorage.setItem(PREFS_KEY, JSON.stringify(prefs));
}

// ── Referencias al DOM ────────────────────────────────────────

function $<T extends HTMLElement>(id: string): T {
  return document.getElementById(id) as T;
}

const tabsEl = $<HTMLElement>('instrument-tabs');
const tuningSelect = $<HTMLSelectElement>('tuning-select');
const micSelect = $<HTMLSelectElement>('mic-select');
const gaugeWrap = $<HTMLDivElement>('gauge-wrap');
const ticksGroup = document.getElementById('gauge-ticks') as unknown as SVGGElement;
const needleGroup = document.getElementById('needle-group') as unknown as SVGGElement;
const noteNameEl = $<HTMLDivElement>('note-name');
const centsLabel = $<HTMLSpanElement>('cents-label');
const freqLabel = $<HTMLSpanElement>('freq-label');
const tuneBadge = $<HTMLDivElement>('tune-badge');
const stringsEl = $<HTMLDivElement>('strings');
const hintEl = $<HTMLParagraphElement>('hint');
const toggleBtn = $<HTMLButtonElement>('toggle');
const statusEl = $<HTMLParagraphElement>('status');
const a4Value = $<HTMLSpanElement>('a4-value');

// ── Estado en tiempo de ejecución ─────────────────────────────

const engine = new AudioEngine();
let detector: YinDetector | null = null;
let sliding: SlidingBuffer | null = null;
let sinceLastAnalysis = 0;
const HOP = 1024;

let manualString: number | null = null;
let tunedStrings = new Set<number>();
let lastValidAt = 0;
let displayCents = 0;
let currentTargetKey = '';
let inTuneSince = 0;
let vibrated = false;
let wakeLock: WakeLockSentinel | null = null;

const MIN_RMS = 0.0025;
const MIN_CLARITY = 0.6;
const IN_TUNE_CENTS = 5;
const NEAR_CENTS = 15;

// ── Utilidades ────────────────────────────────────────────────

function currentInstrument() {
  return INSTRUMENTS.find((i) => i.id === prefs.instrumentId) ?? null;
}

function currentTuning(): Tuning | null {
  const inst = currentInstrument();
  if (!inst) return null;
  const id = prefs.tuningByInstrument[inst.id];
  return inst.tunings.find((t) => t.id === id) ?? inst.tunings[0];
}

const isChromatic = () => prefs.instrumentId === CHROMATIC;

function median(values: number[]): number {
  const sorted = [...values].sort((a, b) => a - b);
  return sorted[Math.floor(sorted.length / 2)];
}

function centsBetween(f1: number, f2: number): number {
  return 1200 * Math.log2(f1 / f2);
}

// Mediana móvil de las últimas lecturas; se reinicia ante saltos grandes
// (cambio de cuerda) para responder al instante.
const freqHistory: number[] = [];

function smoothFreq(freq: number): number {
  if (freqHistory.length && Math.abs(centsBetween(freq, median(freqHistory))) > 80) {
    freqHistory.length = 0;
  }
  freqHistory.push(freq);
  if (freqHistory.length > 5) freqHistory.shift();
  return median(freqHistory);
}

// ── Gauge SVG ─────────────────────────────────────────────────

const CX = 110;
const CY = 118;
const R = 96;
const SVG_NS = 'http://www.w3.org/2000/svg';

/** Punto sobre el arco para un valor en cents (±50 → ±55°) */
function polar(cents: number, radius: number): [number, number] {
  const a = (cents * 1.1 * Math.PI) / 180;
  return [CX + radius * Math.sin(a), CY - radius * Math.cos(a)];
}

function renderTicks(): void {
  for (let c = -50; c <= 50; c += 5) {
    const major = c % 10 === 0;
    const len = c === 0 ? 14 : major ? 10 : 6;
    const [x1, y1] = polar(c, R);
    const [x2, y2] = polar(c, R - len);
    const line = document.createElementNS(SVG_NS, 'line');
    line.setAttribute('x1', x1.toFixed(2));
    line.setAttribute('y1', y1.toFixed(2));
    line.setAttribute('x2', x2.toFixed(2));
    line.setAttribute('y2', y2.toFixed(2));
    line.setAttribute('class', c === 0 ? 'tick tick-zero' : major ? 'tick tick-major' : 'tick');
    ticksGroup.appendChild(line);
  }
  for (const [cents, symbol] of [
    [-62, '♭'],
    [62, '♯'],
  ] as const) {
    const [x, y] = polar(cents, R - 22);
    const text = document.createElementNS(SVG_NS, 'text');
    text.setAttribute('x', x.toFixed(2));
    text.setAttribute('y', y.toFixed(2));
    text.setAttribute('class', 'gauge-label');
    text.textContent = symbol;
    ticksGroup.appendChild(text);
  }
}

function setNeedle(cents: number): void {
  const clamped = Math.max(-50, Math.min(50, cents));
  needleGroup.setAttribute('transform', `rotate(${(clamped * 1.1).toFixed(2)} ${CX} ${CY})`);
}

// ── Render de la interfaz ─────────────────────────────────────

function renderTabs(): void {
  tabsEl.innerHTML = '';
  const tabs = [
    ...INSTRUMENTS.map((i) => ({ id: i.id, name: i.name })),
    { id: CHROMATIC, name: 'Cromático' },
  ];
  for (const tab of tabs) {
    const btn = document.createElement('button');
    btn.textContent = tab.name;
    btn.className = tab.id === prefs.instrumentId ? 'selected' : '';
    btn.onclick = () => {
      if (prefs.instrumentId === tab.id) return;
      prefs.instrumentId = tab.id;
      manualString = null;
      tunedStrings = new Set();
      savePrefs();
      renderTabs();
      renderTunings();
      renderStrings();
      resetReadout();
    };
    tabsEl.appendChild(btn);
  }
}

function renderTunings(): void {
  tuningSelect.innerHTML = '';
  const inst = currentInstrument();
  if (!inst) {
    const opt = document.createElement('option');
    opt.textContent = 'Todas las notas';
    tuningSelect.appendChild(opt);
    tuningSelect.disabled = true;
    return;
  }
  tuningSelect.disabled = false;
  for (const t of inst.tunings) {
    const opt = document.createElement('option');
    opt.value = t.id;
    opt.textContent = t.name;
    tuningSelect.appendChild(opt);
  }
  tuningSelect.value = currentTuning()!.id;
}

function renderStrings(): void {
  stringsEl.innerHTML = '';
  const tuning = currentTuning();
  if (!tuning) {
    stringsEl.hidden = true;
    return;
  }
  stringsEl.hidden = false;

  const autoBtn = document.createElement('button');
  autoBtn.textContent = 'AUTO';
  autoBtn.className = 'string-btn auto' + (manualString === null ? ' selected' : '');
  autoBtn.onclick = () => {
    manualString = null;
    renderStrings();
  };
  stringsEl.appendChild(autoBtn);

  const total = tuning.strings.length;
  tuning.strings.forEach((s, i) => {
    const btn = document.createElement('button');
    const done = tunedStrings.has(i);
    btn.className =
      'string-btn' + (manualString === i ? ' selected' : '') + (done ? ' done' : '');
    btn.innerHTML =
      `<span class="string-num">${total - i}ª</span>` +
      `<span class="string-note">${s.note}</span>` +
      (done ? '<span class="string-check">✓</span>' : '');
    btn.onclick = () => {
      manualString = manualString === i ? null : i;
      renderStrings();
    };
    stringsEl.appendChild(btn);
  });
}

function markTargetString(idx: number | null): void {
  const btns = stringsEl.querySelectorAll('.string-btn:not(.auto)');
  btns.forEach((b, i) => b.classList.toggle('target', i === idx));
}

async function populateMics(): Promise<void> {
  if (!navigator.mediaDevices?.enumerateDevices) return;
  const mics = await AudioEngine.listMics();
  micSelect.innerHTML = '';
  const def = document.createElement('option');
  def.value = '';
  def.textContent = 'Micrófono predeterminado';
  micSelect.appendChild(def);
  for (const m of mics) {
    if (!m.deviceId) continue;
    const opt = document.createElement('option');
    opt.value = m.deviceId;
    opt.textContent = m.label;
    micSelect.appendChild(opt);
  }
  micSelect.value = mics.some((m) => m.deviceId === prefs.micId) ? prefs.micId : '';
}

function renderA4(): void {
  a4Value.textContent = `A4 = ${prefs.a4} Hz`;
}

function setStatus(msg: string): void {
  statusEl.textContent = msg;
}

function formatNote(note: string): string {
  const m = note.match(/^([A-G]#?)(-?\d)$/);
  return m ? `${m[1]}<span class="oct">${m[2]}</span>` : note;
}

function resetReadout(): void {
  gaugeWrap.classList.remove('tuned', 'near', 'far');
  gaugeWrap.classList.add('idle');
  setNeedle(0);
  noteNameEl.textContent = '—';
  centsLabel.textContent = '·';
  freqLabel.textContent = '·';
  tuneBadge.classList.remove('show');
  markTargetString(null);
  freqHistory.length = 0;
  currentTargetKey = '';
  inTuneSince = 0;
  hintEl.textContent = engine.running
    ? 'Toca una cuerda…'
    : 'Elige tu instrumento y pulsa Iniciar';
}

// ── Detección → pantalla ──────────────────────────────────────

function handlePitch(result: PitchResult | null): void {
  if (!result || result.rms < MIN_RMS || result.clarity < MIN_CLARITY) return;
  lastValidAt = performance.now();
  updateDisplay(smoothFreq(result.freq));
}

function updateDisplay(freq: number): void {
  const a4 = prefs.a4;
  let targetFreq: number;
  let noteLabel: string;
  let targetKey: string;
  let stringIndex: number | null = null;

  if (isChromatic()) {
    const semi = Math.round(12 * Math.log2(freq / a4));
    targetFreq = semiToFreq(semi, a4);
    noteLabel = semiToNote(semi);
    targetKey = `chr:${semi}`;
  } else {
    const tuning = currentTuning()!;
    let idx = manualString ?? 0;
    if (manualString === null) {
      let best = Infinity;
      tuning.strings.forEach((s, i) => {
        const d = Math.abs(centsBetween(freq, semiToFreq(s.semi, a4)));
        if (d < best) {
          best = d;
          idx = i;
        }
      });
    }
    const s = tuning.strings[idx];
    targetFreq = semiToFreq(s.semi, a4);
    noteLabel = s.note;
    targetKey = `str:${idx}`;
    stringIndex = idx;
  }

  const cents = centsBetween(freq, targetFreq);

  if (targetKey !== currentTargetKey) {
    currentTargetKey = targetKey;
    displayCents = cents;
    inTuneSince = 0;
    vibrated = false;
  } else {
    displayCents += (cents - displayCents) * 0.4;
  }

  // Estado de color según desviación
  const absCents = Math.abs(cents);
  gaugeWrap.classList.remove('idle', 'tuned', 'near', 'far');
  gaugeWrap.classList.add(absCents <= IN_TUNE_CENTS ? 'tuned' : absCents <= NEAR_CENTS ? 'near' : 'far');

  setNeedle(displayCents);
  noteNameEl.innerHTML = formatNote(noteLabel);
  centsLabel.textContent = `${cents >= 0 ? '+' : ''}${cents.toFixed(0)}¢`;
  freqLabel.textContent = `${freq.toFixed(1)} Hz`;
  markTargetString(stringIndex);

  // "Afinada": dentro de ±5¢ sostenido durante 600 ms
  const now = performance.now();
  if (absCents <= IN_TUNE_CENTS) {
    if (!inTuneSince) inTuneSince = now;
    if (now - inTuneSince > 600) {
      tuneBadge.classList.add('show');
      if (stringIndex !== null && !tunedStrings.has(stringIndex)) {
        tunedStrings.add(stringIndex);
        renderStrings();
        markTargetString(stringIndex);
      }
      if (!vibrated && 'vibrate' in navigator) {
        navigator.vibrate(60);
        vibrated = true;
      }
    }
  } else {
    inTuneSince = 0;
    tuneBadge.classList.remove('show');
  }

  if (isChromatic()) {
    hintEl.textContent = 'Modo cromático: detecta cualquier nota';
  } else if (manualString !== null) {
    const total = currentTuning()!.strings.length;
    hintEl.textContent = `Cuerda fijada: ${total - manualString}ª (${noteLabel}) — pulsa AUTO para liberar`;
  } else if (stringIndex !== null) {
    const total = currentTuning()!.strings.length;
    hintEl.textContent = `Cuerda detectada: ${total - stringIndex}ª (${noteLabel})`;
  }
}

// Sin señal válida durante un rato → volver a estado de espera
setInterval(() => {
  if (engine.running && performance.now() - lastValidAt > 700) resetReadout();
}, 250);

// ── Arranque y parada del motor ───────────────────────────────

engine.onSamples = (samples) => {
  if (!sliding || !detector) return;
  sliding.push(samples);
  sinceLastAnalysis += samples.length;
  if (sinceLastAnalysis >= HOP && sliding.isFull) {
    sinceLastAnalysis = 0;
    handlePitch(detector.analyze(sliding.data));
  }
};

function errorMessage(err: unknown): string {
  if (err instanceof DOMException) {
    switch (err.name) {
      case 'NotAllowedError':
        return 'Permiso de micrófono denegado. Habilítalo en la configuración del navegador.';
      case 'NotFoundError':
        return 'No se encontró ningún micrófono.';
      case 'NotReadableError':
        return 'El micrófono está en uso por otra aplicación.';
      case 'OverconstrainedError':
        return 'El micrófono elegido ya no está disponible.';
    }
  }
  return `No se pudo iniciar el micrófono: ${err instanceof Error ? err.message : String(err)}`;
}

async function requestWakeLock(): Promise<void> {
  try {
    if ('wakeLock' in navigator && engine.running) {
      wakeLock = await navigator.wakeLock.request('screen');
    }
  } catch {
    /* sin soporte o denegado: no es crítico */
  }
}

async function startTuner(): Promise<void> {
  toggleBtn.disabled = true;
  setStatus('Solicitando acceso al micrófono…');
  try {
    await engine.start(prefs.micId || undefined);
    detector = new YinDetector(engine.sampleRate);
    sliding = new SlidingBuffer(detector.requiredSamples);
    sinceLastAnalysis = 0;
    tunedStrings = new Set();
    renderStrings();
    await populateMics(); // con permiso concedido ya hay etiquetas reales
    toggleBtn.textContent = '⏹ Detener';
    toggleBtn.classList.add('running');
    setStatus('');
    resetReadout();
    await requestWakeLock();
  } catch (err) {
    setStatus(errorMessage(err));
    await engine.stop();
  } finally {
    toggleBtn.disabled = false;
  }
}

async function stopTuner(): Promise<void> {
  await engine.stop();
  await wakeLock?.release().catch(() => {});
  wakeLock = null;
  toggleBtn.textContent = '🎤 Iniciar afinador';
  toggleBtn.classList.remove('running');
  resetReadout();
}

// ── Eventos ───────────────────────────────────────────────────

toggleBtn.onclick = () => (engine.running ? stopTuner() : startTuner());

tuningSelect.onchange = () => {
  const inst = currentInstrument();
  if (!inst) return;
  prefs.tuningByInstrument[inst.id] = tuningSelect.value;
  manualString = null;
  tunedStrings = new Set();
  savePrefs();
  renderStrings();
  resetReadout();
};

micSelect.onchange = () => {
  prefs.micId = micSelect.value;
  savePrefs();
  if (engine.running) startTuner();
};

$<HTMLButtonElement>('a4-up').onclick = () => {
  prefs.a4 = Math.min(466, prefs.a4 + 1);
  savePrefs();
  renderA4();
};

$<HTMLButtonElement>('a4-down').onclick = () => {
  prefs.a4 = Math.max(415, prefs.a4 - 1);
  savePrefs();
  renderA4();
};

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'visible' && engine.running) {
    engine.resume();
    requestWakeLock();
  }
});

navigator.mediaDevices?.addEventListener?.('devicechange', () => {
  populateMics();
});

// ── Inicio ────────────────────────────────────────────────────

if (!navigator.mediaDevices?.getUserMedia) {
  toggleBtn.disabled = true;
  setStatus('Este navegador no permite capturar audio (se requiere HTTPS o un navegador moderno).');
}

renderTicks();
renderTabs();
renderTunings();
renderStrings();
renderA4();
resetReadout();
populateMics();
