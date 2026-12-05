export interface StringSpec {
  /** Nombre de la nota, ej. "E2" */
  note: string;
  /** Semitonos respecto a A4 (A4 = 0) */
  semi: number;
}

export interface Tuning {
  id: string;
  name: string;
  /** Cuerdas de la más grave a la más aguda */
  strings: StringSpec[];
}

export interface Instrument {
  id: string;
  name: string;
  tunings: Tuning[];
}

export const NOTE_NAMES = ['C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B'];

const NOTE_INDEX: Record<string, number> = {
  C: 0, 'C#': 1, D: 2, 'D#': 3, E: 4, F: 5, 'F#': 6, G: 7, 'G#': 8, A: 9, 'A#': 10, B: 11,
};

/** "E2" → semitonos desde A4 (A4 = 0) */
export function noteToSemi(note: string): number {
  const m = note.match(/^([A-G]#?)(-?\d)$/);
  if (!m) throw new Error(`Nota inválida: ${note}`);
  const midi = NOTE_INDEX[m[1]] + (parseInt(m[2], 10) + 1) * 12;
  return midi - 69;
}

/** Semitonos desde A4 → nombre de nota, ej. -29 → "E2" */
export function semiToNote(semi: number): string {
  const midi = semi + 69;
  const name = NOTE_NAMES[((midi % 12) + 12) % 12];
  const octave = Math.floor(midi / 12) - 1;
  return `${name}${octave}`;
}

/** Frecuencia en Hz de una nota dada en semitonos desde A4, con calibración */
export function semiToFreq(semi: number, a4 = 440): number {
  return a4 * Math.pow(2, semi / 12);
}

function tuning(id: string, name: string, notes: string): Tuning {
  return {
    id,
    name,
    strings: notes.split(' ').map((n) => ({ note: n, semi: noteToSemi(n) })),
  };
}

export const INSTRUMENTS: Instrument[] = [
  {
    id: 'guitar',
    name: 'Guitarra',
    tunings: [
      tuning('standard', 'Estándar (E A D G B E)', 'E2 A2 D3 G3 B3 E4'),
      tuning('drop-d', 'Drop D (D A D G B E)', 'D2 A2 D3 G3 B3 E4'),
      tuning('eb-standard', 'Medio tono abajo (E♭)', 'D#2 G#2 C#3 F#3 A#3 D#4'),
      tuning('d-standard', 'Un tono abajo (D)', 'D2 G2 C3 F3 A3 D4'),
      tuning('drop-c', 'Drop C (C G C F A D)', 'C2 G2 C3 F3 A3 D4'),
      tuning('dadgad', 'DADGAD', 'D2 A2 D3 G3 A3 D4'),
      tuning('open-g', 'Open G (D G D G B D)', 'D2 G2 D3 G3 B3 D4'),
      tuning('open-d', 'Open D (D A D F# A D)', 'D2 A2 D3 F#3 A3 D4'),
      tuning('open-e', 'Open E (E B E G# B E)', 'E2 B2 E3 G#3 B3 E4'),
    ],
  },
  {
    id: 'ukulele',
    name: 'Ukelele',
    tunings: [
      tuning('standard', 'Estándar (G C E A, sol agudo)', 'G4 C4 E4 A4'),
      tuning('low-g', 'Low G (sol grave)', 'G3 C4 E4 A4'),
      tuning('baritone', 'Barítono (D G B E)', 'D3 G3 B3 E4'),
      tuning('d-tuning', 'Afinación en D (A D F# B)', 'A4 D4 F#4 B4'),
    ],
  },
];
