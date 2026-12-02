// Utilidad de audio Web Audio API para Smart TV, Tablet KDS, PC y Teléfono en cocina:
// Reproduce alertas intensas de 15 segundos con múltiples tonos configurables cuando llega un nuevo pedido (EN_COCINA).

export type KitchenAudioProfile = 'MOBILE' | 'KDS' | 'TV';

export type KitchenAlertTone =
  | 'AUTO'
  | 'SIRENA_TV'
  | 'CAMPANA_DOBLE'
  | 'ALERTA_TURBO'
  | 'MARIMBA_BRASA'
  | 'CARILLON_SUAVE';

export interface KitchenToneOption {
  id: KitchenAlertTone;
  label: string;
  shortLabel: string;
  description: string;
}

export const KITCHEN_TONE_OPTIONS: KitchenToneOption[] = [
  {
    id: 'AUTO',
    label: 'Automático (Smart TV / Móvil)',
    shortLabel: 'Auto',
    description: 'Usa Sirena Fanfarria en modo Smart TV y Campana Doble en PC, tablet o teléfono.'
  },
  {
    id: 'SIRENA_TV',
    label: 'Sirena Fanfarria Smart TV',
    shortLabel: 'Sirena TV',
    description: 'Fanfarria ascendente intensa de alta proyección a distancia (15s).'
  },
  {
    id: 'CAMPANA_DOBLE',
    label: 'Campana Doble Cocina',
    shortLabel: 'Campana',
    description: 'Timbre clásico brillante de doble golpe para barra y pase (15s).'
  },
  {
    id: 'ALERTA_TURBO',
    label: 'Alerta Turbo Urgente',
    shortLabel: 'Turbo',
    description: 'Pulso rítmico rápido de triple golpe para horas pico (15s).'
  },
  {
    id: 'MARIMBA_BRASA',
    label: 'Marimba Brasa (Musical)',
    shortLabel: 'Marimba',
    description: 'Melodía alegre tipo marimba tropical con armónicos cálidos (15s).'
  },
  {
    id: 'CARILLON_SUAVE',
    label: 'Carillón Prolongado',
    shortLabel: 'Carillón',
    description: 'Campanadas armónicas claras estilo Westminster (15s).'
  }
];

const TONE_STORAGE_KEY = 'parrilla200_kitchen_tone_v1';

export function normalizeKitchenAlertTone(raw: string | null | undefined): KitchenAlertTone {
  const clean = (raw || '').trim().toUpperCase();
  const match = KITCHEN_TONE_OPTIONS.find((opt) => opt.id === clean);
  return match ? match.id : 'AUTO';
}

export function getSavedKitchenAlertTone(): KitchenAlertTone {
  if (typeof window === 'undefined') return 'AUTO';
  try {
    return normalizeKitchenAlertTone(window.localStorage.getItem(TONE_STORAGE_KEY));
  } catch {
    return 'AUTO';
  }
}

export function setSavedKitchenAlertTone(tone: KitchenAlertTone): KitchenAlertTone {
  const normalized = normalizeKitchenAlertTone(tone);
  if (typeof window !== 'undefined') {
    try {
      window.localStorage.setItem(TONE_STORAGE_KEY, normalized);
    } catch {
      // ignore storage errors
    }
  }
  return normalized;
}

interface SongNote {
  freq: number;
  dur: number;
}

// 1. SIRENA_TV: 5 ciclos x 3.00s = 15.00 segundos
const TV_CYCLE_NOTES: SongNote[] = [
  { freq: 880.0, dur: 0.22 },
  { freq: 1318.51, dur: 0.22 },
  { freq: 1567.98, dur: 0.26 },
  { freq: 1760.0, dur: 0.36 },
  { freq: 0, dur: 0.12 },
  { freq: 1318.51, dur: 0.20 },
  { freq: 1760.0, dur: 0.28 },
  { freq: 1567.98, dur: 0.22 },
  { freq: 1760.0, dur: 0.42 },
  { freq: 0, dur: 0.14 },
  { freq: 987.77, dur: 0.18 },
  { freq: 1318.51, dur: 0.18 },
  { freq: 0, dur: 0.20 }
];

// 2. CAMPANA_DOBLE: 6 ciclos x 2.50s = 15.00 segundos
const MOBILE_CYCLE_NOTES: SongNote[] = [
  { freq: 659.25, dur: 0.16 },
  { freq: 987.77, dur: 0.16 },
  { freq: 1318.51, dur: 0.24 },
  { freq: 0, dur: 0.14 },
  { freq: 783.99, dur: 0.16 },
  { freq: 1174.66, dur: 0.16 },
  { freq: 1567.98, dur: 0.30 },
  { freq: 0, dur: 0.18 },
  { freq: 1318.51, dur: 0.18 },
  { freq: 1567.98, dur: 0.28 },
  { freq: 1174.66, dur: 0.22 },
  { freq: 0, dur: 0.32 }
];

// 3. ALERTA_TURBO: 6 ciclos x 2.50s = 15.00 segundos
const TURBO_CYCLE_NOTES: SongNote[] = [
  { freq: 1046.5, dur: 0.12 },
  { freq: 1567.98, dur: 0.12 },
  { freq: 2093.0, dur: 0.16 },
  { freq: 0, dur: 0.10 },
  { freq: 1046.5, dur: 0.12 },
  { freq: 1567.98, dur: 0.12 },
  { freq: 2093.0, dur: 0.16 },
  { freq: 0, dur: 0.10 },
  { freq: 1760.0, dur: 0.18 },
  { freq: 1975.53, dur: 0.18 },
  { freq: 2093.0, dur: 0.34 },
  { freq: 0, dur: 0.16 },
  { freq: 1567.98, dur: 0.16 },
  { freq: 2093.0, dur: 0.24 },
  { freq: 0, dur: 0.24 }
];

// 4. MARIMBA_BRASA: 5 ciclos x 3.00s = 15.00 segundos
const MARIMBA_CYCLE_NOTES: SongNote[] = [
  { freq: 523.25, dur: 0.18 },
  { freq: 659.25, dur: 0.18 },
  { freq: 783.99, dur: 0.18 },
  { freq: 880.0, dur: 0.22 },
  { freq: 1046.5, dur: 0.28 },
  { freq: 783.99, dur: 0.18 },
  { freq: 0, dur: 0.12 },
  { freq: 659.25, dur: 0.18 },
  { freq: 783.99, dur: 0.18 },
  { freq: 1046.5, dur: 0.24 },
  { freq: 1174.66, dur: 0.22 },
  { freq: 1046.5, dur: 0.32 },
  { freq: 880.0, dur: 0.18 },
  { freq: 783.99, dur: 0.20 },
  { freq: 0, dur: 0.14 }
];

// 5. CARILLON_SUAVE: 5 ciclos x 3.00s = 15.00 segundos
const CARILLON_CYCLE_NOTES: SongNote[] = [
  { freq: 659.25, dur: 0.32 },
  { freq: 523.25, dur: 0.32 },
  { freq: 587.33, dur: 0.32 },
  { freq: 392.0, dur: 0.54 },
  { freq: 0, dur: 0.16 },
  { freq: 392.0, dur: 0.30 },
  { freq: 587.33, dur: 0.30 },
  { freq: 659.25, dur: 0.30 },
  { freq: 523.25, dur: 0.44 }
];

export const KITCHEN_SONG_NOTES: SongNote[] = Array.from({ length: 5 }, () => TV_CYCLE_NOTES).flat();

const NOTES_BY_TONE: Record<Exclude<KitchenAlertTone, 'AUTO'>, SongNote[]> = {
  SIRENA_TV: KITCHEN_SONG_NOTES,
  CAMPANA_DOBLE: Array.from({ length: 6 }, () => MOBILE_CYCLE_NOTES).flat(),
  ALERTA_TURBO: Array.from({ length: 6 }, () => TURBO_CYCLE_NOTES).flat(),
  MARIMBA_BRASA: Array.from({ length: 5 }, () => MARIMBA_CYCLE_NOTES).flat(),
  CARILLON_SUAVE: Array.from({ length: 5 }, () => CARILLON_CYCLE_NOTES).flat()
};

export const KITCHEN_SONG_DURATION_MS = 15000;

let sharedAudioCtx: AudioContext | null = null;
let activeSongCancel: (() => void) | null = null;

function getAudioContextCtor(): typeof AudioContext | null {
  if (typeof window === 'undefined') return null;
  return (
    window.AudioContext ||
    (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext ||
    null
  );
}

export function getOrCreateKitchenAudioContext(): AudioContext | null {
  const AudioCtx = getAudioContextCtor();
  if (!AudioCtx) return null;
  if (!sharedAudioCtx || sharedAudioCtx.state === 'closed') {
    sharedAudioCtx = new AudioCtx();
  }
  return sharedAudioCtx;
}

export function isKitchenAudioUnlocked(): boolean {
  if (!sharedAudioCtx) return false;
  return sharedAudioCtx.state === 'running';
}

export async function unlockKitchenAudio(): Promise<boolean> {
  try {
    const ctx = getOrCreateKitchenAudioContext();
    if (!ctx) return false;
    if (ctx.state === 'suspended') {
      await ctx.resume();
    }
    return ctx.state === 'running';
  } catch {
    return false;
  }
}

export function stopKitchenNewOrderSong(): void {
  if (activeSongCancel) {
    try {
      activeSongCancel();
    } catch {
      // ignore cleanup failures
    }
    activeSongCancel = null;
  }
}

export function playKitchenReleaseChime(): void {
  try {
    const ctx = getOrCreateKitchenAudioContext();
    if (!ctx) return;
    if (ctx.state === 'suspended') {
      void ctx.resume();
    }
    const now = ctx.currentTime;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(660, now);
    osc.frequency.exponentialRampToValueAtTime(990, now + 0.14);
    gain.gain.setValueAtTime(0.18, now);
    gain.gain.exponentialRampToValueAtTime(0.001, now + 0.24);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start(now);
    osc.stop(now + 0.25);
  } catch {
    // ignore WebAudio restrictions on TV browsers
  }
}

function resolveEffectiveTone(
  profile: KitchenAudioProfile,
  tone: KitchenAlertTone
): Exclude<KitchenAlertTone, 'AUTO'> {
  if (tone === 'AUTO') {
    return profile === 'TV' ? 'SIRENA_TV' : 'CAMPANA_DOBLE';
  }
  return tone;
}

export async function playKitchenNewOrderSong(
  profileOrCallback?: KitchenAudioProfile | (() => void),
  toneOrCallback?: KitchenAlertTone | (() => void),
  maybeOnComplete?: () => void
): Promise<boolean> {
  const profile: KitchenAudioProfile =
    typeof profileOrCallback === 'string' ? profileOrCallback : 'TV';
  const requestedTone: KitchenAlertTone =
    typeof toneOrCallback === 'string' ? toneOrCallback : getSavedKitchenAlertTone();
  const onComplete =
    typeof profileOrCallback === 'function'
      ? profileOrCallback
      : typeof toneOrCallback === 'function'
        ? toneOrCallback
        : maybeOnComplete;

  const effectiveTone = resolveEffectiveTone(profile, requestedTone);

  try {
    const ctx = getOrCreateKitchenAudioContext();
    if (!ctx) return false;
    if (ctx.state === 'suspended') {
      try {
        await ctx.resume();
      } catch {
        // Autoplay may still be blocked until user taps or presses a key
      }
    }
    if (ctx.state !== 'running') {
      return false;
    }

    stopKitchenNewOrderSong();

    const masterGain = ctx.createGain();
    const masterLevel =
      effectiveTone === 'SIRENA_TV' || effectiveTone === 'ALERTA_TURBO' ? 0.46 : 0.38;
    masterGain.gain.setValueAtTime(masterLevel, ctx.currentTime);
    masterGain.connect(ctx.destination);

    const notes = NOTES_BY_TONE[effectiveTone];
    const nodes: OscillatorNode[] = [];
    let cursor = ctx.currentTime + 0.04;

    for (const note of notes) {
      if (note.freq > 0) {
        const oscMain = ctx.createOscillator();
        const oscHarmonic = ctx.createOscillator();
        const noteGain = ctx.createGain();
        const harmGain = ctx.createGain();

        if (effectiveTone === 'SIRENA_TV') {
          oscMain.type = 'sawtooth';
          oscMain.frequency.setValueAtTime(note.freq, cursor);
          oscHarmonic.type = 'square';
          oscHarmonic.frequency.setValueAtTime(note.freq * 1.5, cursor);
          harmGain.gain.setValueAtTime(0.28, cursor);
        } else if (effectiveTone === 'ALERTA_TURBO') {
          oscMain.type = 'square';
          oscMain.frequency.setValueAtTime(note.freq, cursor);
          oscHarmonic.type = 'sawtooth';
          oscHarmonic.frequency.setValueAtTime(note.freq * 1.5, cursor);
          harmGain.gain.setValueAtTime(0.26, cursor);
        } else if (effectiveTone === 'MARIMBA_BRASA') {
          oscMain.type = 'sine';
          oscMain.frequency.setValueAtTime(note.freq, cursor);
          oscHarmonic.type = 'triangle';
          oscHarmonic.frequency.setValueAtTime(note.freq * 2, cursor);
          harmGain.gain.setValueAtTime(0.24, cursor);
        } else if (effectiveTone === 'CARILLON_SUAVE') {
          oscMain.type = 'sine';
          oscMain.frequency.setValueAtTime(note.freq, cursor);
          oscHarmonic.type = 'sine';
          oscHarmonic.frequency.setValueAtTime(note.freq * 2, cursor);
          harmGain.gain.setValueAtTime(0.22, cursor);
        } else {
          // CAMPANA_DOBLE
          oscMain.type = 'triangle';
          oscMain.frequency.setValueAtTime(note.freq, cursor);
          oscHarmonic.type = 'sawtooth';
          oscHarmonic.frequency.setValueAtTime(note.freq * 2, cursor);
          harmGain.gain.setValueAtTime(0.20, cursor);
        }

        noteGain.gain.setValueAtTime(0.001, cursor);
        noteGain.gain.linearRampToValueAtTime(0.95, cursor + 0.012);
        noteGain.gain.exponentialRampToValueAtTime(0.04, cursor + note.dur * 0.95);

        oscMain.connect(noteGain);
        oscHarmonic.connect(harmGain);
        harmGain.connect(noteGain);
        noteGain.connect(masterGain);

        oscMain.start(cursor);
        oscMain.stop(cursor + note.dur);
        oscHarmonic.start(cursor);
        oscHarmonic.stop(cursor + note.dur);

        nodes.push(oscMain, oscHarmonic);
      }
      cursor += note.dur;
    }

    let timerId: number | undefined;
    const cancel = () => {
      if (timerId !== undefined) window.clearTimeout(timerId);
      nodes.forEach((n) => {
        try {
          n.stop();
          n.disconnect();
        } catch {
          // ignore already stopped
        }
      });
      try {
        masterGain.disconnect();
      } catch {
        // ignore
      }
    };

    activeSongCancel = cancel;
    timerId = window.setTimeout(() => {
      if (activeSongCancel === cancel) {
        activeSongCancel = null;
      }
      try {
        masterGain.disconnect();
      } catch {
        // ignore
      }
      onComplete?.();
    }, KITCHEN_SONG_DURATION_MS + 180);

    return true;
  } catch {
    return false;
  }
}

// =========================================================================
// MÚSICA AMBIENTAL DE FONDO PARA SMART TV (cuando NO hay pedidos pendientes)
// =========================================================================

import type { TvBgMusicTrack } from '../types/models';

export interface TvBgMusicOption {
  id: TvBgMusicTrack;
  label: string;
  description: string;
}

export const TV_BG_MUSIC_OPTIONS: TvBgMusicOption[] = [
  { id: 'NONE', label: 'Sin música de fondo', description: 'Silencio total mientras no hay pedidos.' },
  { id: 'BOSSANOVA_BRASA', label: '🎸 Bossa Nova Lounge', description: 'Acordes cálidos y relajados para sala/cocina.' },
  { id: 'LOFI_PARRILLA', label: '🎹 Chill Lo-Fi Parrilla', description: 'Ambiente instrumental suave tipo café.' },
  { id: 'ACUSTICA_SUAVE', label: '🎵 Acústica Ambiental', description: 'Arpegios limpios de guitarra y campana suave.' },
  { id: 'CUSTOM_FILE', label: '📁 Archivo MP3/Audio Local', description: 'Reproduce tu propia canción seleccionada desde el dispositivo.' }
];

const BG_CHORDS_BY_TRACK: Record<Exclude<TvBgMusicTrack, 'NONE' | 'CUSTOM_FILE'>, number[][]> = {
  BOSSANOVA_BRASA: [
    [261.63, 329.63, 392.0, 493.88], // Cmaj7
    [293.66, 349.23, 440.0, 523.25], // Dm7
    [196.0, 246.94, 349.23, 440.0],  // G13
    [261.63, 329.63, 392.0, 440.0]   // C6
  ],
  LOFI_PARRILLA: [
    [220.0, 261.63, 329.63, 392.0],  // Am7
    [174.61, 220.0, 261.63, 329.63], // Fmaj7
    [261.63, 329.63, 392.0, 493.88], // Cmaj7
    [196.0, 246.94, 293.66, 392.0]   // G6
  ],
  ACUSTICA_SUAVE: [
    [293.66, 440.0, 587.33, 659.25], // Dsus2
    [246.94, 369.99, 440.0, 587.33], // Bm7
    [196.0, 293.66, 392.0, 493.88],  // Gmaj7
    [220.0, 329.63, 440.0, 554.37]   // A
  ]
};

let bgLoopTimer: number | null = null;
let bgMasterGain: GainNode | null = null;
let bgActiveTrack: TvBgMusicTrack = 'NONE';
let bgCustomAudioEl: HTMLAudioElement | null = null;
let bgVolumeValue = 0.25;

export function isTvBackgroundMusicPlaying(): boolean {
  if (bgCustomAudioEl && !bgCustomAudioEl.paused) return true;
  return bgLoopTimer !== null;
}

export function setTvBackgroundMusicVolume(volume: number): void {
  const clamped = Math.max(0.02, Math.min(1, volume));
  bgVolumeValue = clamped;
  if (bgCustomAudioEl) {
    bgCustomAudioEl.volume = clamped;
  }
  if (bgMasterGain && sharedAudioCtx) {
    try {
      bgMasterGain.gain.setTargetAtTime(clamped * 0.22, sharedAudioCtx.currentTime, 0.08);
    } catch {
      // ignore
    }
  }
}

export function stopTvBackgroundMusic(): void {
  bgActiveTrack = 'NONE';
  if (bgLoopTimer !== null) {
    window.clearInterval(bgLoopTimer);
    bgLoopTimer = null;
  }
  if (bgMasterGain) {
    try {
      bgMasterGain.disconnect();
    } catch {
      // ignore
    }
    bgMasterGain = null;
  }
  if (bgCustomAudioEl) {
    try {
      bgCustomAudioEl.pause();
    } catch {
      // ignore
    }
  }
}

export async function startTvBackgroundMusic(
  track: TvBgMusicTrack,
  volume = 0.25,
  customAudioUrl?: string
): Promise<boolean> {
  if (track === 'NONE') {
    stopTvBackgroundMusic();
    return false;
  }
  bgVolumeValue = Math.max(0.02, Math.min(1, volume));

  if (track === 'CUSTOM_FILE') {
    if (!customAudioUrl) {
      stopTvBackgroundMusic();
      return false;
    }
    if (bgLoopTimer !== null) {
      window.clearInterval(bgLoopTimer);
      bgLoopTimer = null;
    }
    if (bgMasterGain) {
      try {
        bgMasterGain.disconnect();
      } catch {
        // ignore
      }
      bgMasterGain = null;
    }
    try {
      if (!bgCustomAudioEl) {
        bgCustomAudioEl = new Audio();
        bgCustomAudioEl.loop = true;
      }
      if (bgCustomAudioEl.src !== customAudioUrl) {
        bgCustomAudioEl.src = customAudioUrl;
      }
      bgCustomAudioEl.volume = bgVolumeValue;
      bgActiveTrack = 'CUSTOM_FILE';
      await bgCustomAudioEl.play();
      return true;
    } catch {
      return false;
    }
  }

  // Detener audio personalizado si estaba sonando
  if (bgCustomAudioEl && !bgCustomAudioEl.paused) {
    try {
      bgCustomAudioEl.pause();
    } catch {
      // ignore
    }
  }

  try {
    const ctx = getOrCreateKitchenAudioContext();
    if (!ctx) return false;
    if (ctx.state === 'suspended') {
      try {
        await ctx.resume();
      } catch {
        // ignore
      }
    }
    if (ctx.state !== 'running') return false;

    if (bgActiveTrack === track && bgLoopTimer !== null) {
      setTvBackgroundMusicVolume(bgVolumeValue);
      return true;
    }

    stopTvBackgroundMusic();
    bgActiveTrack = track;

    const master = ctx.createGain();
    master.gain.setValueAtTime(bgVolumeValue * 0.22, ctx.currentTime);
    master.connect(ctx.destination);
    bgMasterGain = master;

    const chords = BG_CHORDS_BY_TRACK[track];
    let step = 0;

    const scheduleBar = () => {
      if (!bgMasterGain || bgActiveTrack !== track) return;
      const chord = chords[step % chords.length];
      step += 1;
      const baseTime = ctx.currentTime + 0.04;

      chord.forEach((freq, idx) => {
        const osc = ctx.createOscillator();
        const noteGain = ctx.createGain();
        osc.type = track === 'ACUSTICA_SUAVE' ? 'triangle' : 'sine';
        osc.frequency.setValueAtTime(freq, baseTime + idx * 0.22);

        const startAt = baseTime + idx * 0.22;
        const dur = 1.9;
        noteGain.gain.setValueAtTime(0.001, startAt);
        noteGain.gain.linearRampToValueAtTime(0.32, startAt + 0.14);
        noteGain.gain.exponentialRampToValueAtTime(0.008, startAt + dur);

        osc.connect(noteGain);
        noteGain.connect(master);
        osc.start(startAt);
        osc.stop(startAt + dur + 0.05);
      });
    };

    scheduleBar();
    bgLoopTimer = window.setInterval(scheduleBar, 2200);
    return true;
  } catch {
    return false;
  }
}

