import React, { useRef } from 'react';
import {
  Eye,
  EyeOff,
  FolderOpen,
  Moon,
  Music,
  Printer,
  RefreshCw,
  Smartphone,
  Sun,
  Tablet,
  Tv,
  UtensilsCrossed,
  Volume2,
  VolumeX,
  Wifi,
  WifiOff
} from 'lucide-react';
import type { PaperWidth, TvBgMusicTrack, TvCardScale } from '../../types/models';
import type { KitchenSyncMeta } from '../../services/kitchenLiveSync';
import {
  KITCHEN_TONE_OPTIONS,
  TV_BG_MUSIC_OPTIONS,
  type KitchenAlertTone
} from '../../utils/kitchenTvAudio';

export type KitchenFilterType = 'PENDIENTES' | 'LISTOS' | 'TODOS';
export type KitchenDisplayMode = 'MOBILE' | 'KDS' | 'TV';

interface KitchenToolbarProps {
  filterStatus: KitchenFilterType;
  onChangeFilter: (next: KitchenFilterType) => void;
  pendingCount: number;
  readyCount: number;
  allCount: number;
  displayMode: KitchenDisplayMode;
  onChangeDisplayMode: (mode: KitchenDisplayMode) => void;
  tvCardScale?: TvCardScale;
  onChangeTvCardScale?: (scale: TvCardScale) => void;
  paperWidth: PaperWidth;
  onChangePaperWidth: (w: PaperWidth) => void;
  isHeaderCollapsed: boolean;
  isCleanViewMode: boolean;
  onExpandHeader: () => void;
  onToggleCleanView: () => void;
  isOnline: boolean;
  syncMeta: KitchenSyncMeta;
  onReconnect: () => void;
  soundEnabled?: boolean;
  onToggleSound?: () => void;
  onTestSound?: () => void;
  hideSoundBar?: boolean;
  onToggleHideSoundBar?: () => void;
  kitchenAlertTone?: KitchenAlertTone;
  onChangeKitchenAlertTone?: (tone: KitchenAlertTone) => void;
  tvBgMusicEnabled?: boolean;
  onToggleTvBgMusic?: () => void;
  tvBgMusicTrack?: TvBgMusicTrack;
  onChangeTvBgMusicTrack?: (track: TvBgMusicTrack) => void;
  tvBgMusicVolume?: number;
  onChangeTvBgMusicVolume?: (vol: number) => void;
  tvCustomMusicName?: string;
  onSelectCustomMusicFile?: (file: File | null) => void;
  isTvMusicIdlePlaying?: boolean;
  appTheme?: 'DARK' | 'LIGHT';
  onToggleTheme?: () => void;
}

export const KitchenToolbar: React.FC<KitchenToolbarProps> = React.memo(
  ({
    filterStatus,
    onChangeFilter,
    pendingCount,
    readyCount,
    allCount,
    displayMode,
    onChangeDisplayMode,
    tvCardScale = 'NORMAL',
    onChangeTvCardScale,
    paperWidth,
    onChangePaperWidth,
    isHeaderCollapsed,
    isCleanViewMode,
    onExpandHeader,
    onToggleCleanView,
    isOnline,
    syncMeta,
    onReconnect,
    soundEnabled = true,
    onToggleSound,
    onTestSound,
    hideSoundBar = false,
    onToggleHideSoundBar,
    kitchenAlertTone = 'AUTO',
    onChangeKitchenAlertTone,
    tvBgMusicEnabled = false,
    onToggleTvBgMusic,
    tvBgMusicTrack = 'BOSSANOVA_BRASA',
    onChangeTvBgMusicTrack,
    tvBgMusicVolume = 0.25,
    onChangeTvBgMusicVolume,
    tvCustomMusicName = '',
    onSelectCustomMusicFile,
    isTvMusicIdlePlaying = false,
    appTheme = 'DARK',
    onToggleTheme
  }) => {
    const fileInputRef = useRef<HTMLInputElement | null>(null);

    const syncColor = !isOnline || syncMeta.error
      ? 'var(--red-text)'
      : syncMeta.fromCache || syncMeta.hasPendingWrites
      ? 'var(--amber-text)'
      : 'var(--green-text)';

    const syncLabel = !isOnline || syncMeta.error
      ? 'Reconectar'
      : syncMeta.hasPendingWrites
      ? 'Guardando'
      : syncMeta.fromCache
      ? 'Caché local'
      : syncMeta.rtdbActive
      ? 'RTDB Vivo'
      : 'En vivo';

    return (
      <div className="kds-sticky-bar">
        {/* Fila 1: Título compacto + Estado en tiempo real + Vista/Barra + Escala TV */}
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 6,
            flexWrap: 'wrap'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 7, minWidth: 0 }}>
            <UtensilsCrossed size={17} color="#e53935" style={{ flexShrink: 0 }} />
            <h2 style={{ margin: 0, fontSize: 15.5, fontWeight: 900, whiteSpace: 'nowrap' }}>
              Comandas de Cocina
            </h2>
            <span
              className="badge-pill"
              style={{
                background: pendingCount > 0 ? '#d32f2f' : '#2e7d32',
                color: '#fff',
                fontSize: 10.5
              }}
            >
              {pendingCount} pend.
            </span>

            <button
              type="button"
              onClick={onReconnect}
              title="Estado de sincronización KDS en tiempo real (tocar para refrescar)"
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 4,
                background: 'var(--bg-surface)',
                border: '1px solid var(--border-dark)',
                color: syncColor,
                borderRadius: 999,
                padding: '2px 8px',
                fontSize: 10.5,
                fontWeight: 800,
                cursor: 'pointer'
              }}
            >
              {!isOnline || syncMeta.error ? (
                <WifiOff size={11} />
              ) : syncMeta.hasPendingWrites ? (
                <RefreshCw size={11} />
              ) : (
                <Wifi size={11} />
              )}
              {syncLabel}
            </button>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 5, flexWrap: 'wrap' }}>
            {onToggleTheme && (
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={onToggleTheme}
                style={{ minHeight: 30, padding: '3px 8px' }}
                title={appTheme === 'DARK' ? 'Cambiar a Modo Claro' : 'Cambiar a Modo Oscuro'}
              >
                {appTheme === 'DARK' ? <Sun size={13} color="#fbbf24" /> : <Moon size={13} color="#0284c7" />}
                {appTheme === 'DARK' ? 'Claro' : 'Oscuro'}
              </button>
            )}
            {(isHeaderCollapsed || isCleanViewMode) && (
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={onExpandHeader}
                style={{ minHeight: 30, padding: '3px 9px', color: 'var(--amber-text)', borderColor: 'rgba(255,179,0,0.45)' }}
                title="Mostrar barra superior de navegación"
              >
                <Eye size={13} /> Barra
              </button>
            )}

            {!isCleanViewMode && !isHeaderCollapsed && (
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={onToggleCleanView}
                style={{ minHeight: 30, padding: '3px 8px' }}
                title="Ocultar barra superior"
              >
                <EyeOff size={13} />
              </button>
            )}

            <button
              type="button"
              className={`btn btn-sm ${displayMode === 'MOBILE' ? 'btn-primary' : 'btn-surface'}`}
              style={{ minHeight: 30, padding: '3px 8px' }}
              onClick={() => onChangeDisplayMode('MOBILE')}
              title="Vista compacta vertical de teléfono"
            >
              <Smartphone size={13} /> Tel
            </button>
            <button
              type="button"
              className={`btn btn-sm ${displayMode === 'KDS' ? 'btn-blue' : 'btn-surface'}`}
              style={{ minHeight: 30, padding: '3px 8px' }}
              onClick={() => onChangeDisplayMode('KDS')}
              title="Vista cuadrícula KDS para tablet/PC"
            >
              <Tablet size={13} /> KDS
            </button>
            <button
              type="button"
              className={`btn btn-sm ${displayMode === 'TV' ? 'btn-orange' : 'btn-surface'}`}
              style={{
                minHeight: 30,
                padding: '3px 9px',
                ...(displayMode === 'TV'
                  ? { background: '#b45309', borderColor: '#fbbf24', color: '#fff' }
                  : {})
              }}
              onClick={() => onChangeDisplayMode('TV')}
              title="Modo Smart TV para pantalla grande y control remoto (flechas + OK para liberar)"
              data-testid="toggle_web_tv_mode"
            >
              <Tv size={13} /> Smart TV
            </button>

            {displayMode === 'TV' && onChangeTvCardScale && (
              <div
                style={{ display: 'inline-flex', alignItems: 'center', gap: 3, marginLeft: 2 }}
                title="Ajustar tamaño de pedidos en Smart TV (ver 4 o más pedidos a la vez)"
              >
                {(
                  [
                    ['COMPACT', 'A-', 'Ver 5–6 pedidos (compacto)'],
                    ['NORMAL', '4+', 'Ver 4+ pedidos en TV 32"'],
                    ['LARGE', 'A+', 'Tarjetas grandes (2–3 cols)']
                  ] as Array<[TvCardScale, string, string]>
                ).map(([scale, label, titleTxt]) => (
                  <button
                    key={scale}
                    type="button"
                    className={`chip ${tvCardScale === scale ? 'active' : ''}`}
                    style={{ padding: '3px 7px', fontSize: 10.5, fontWeight: 900 }}
                    onClick={() => onChangeTvCardScale(scale)}
                    title={titleTxt}
                    data-testid={`tv_scale_${scale.toLowerCase()}`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            )}

            <div style={{ display: 'inline-flex', alignItems: 'center', gap: 3, marginLeft: 2 }}>
              <Printer size={12} color="var(--text-muted)" />
              <button
                type="button"
                className={`chip ${paperWidth === 58 ? 'active' : ''}`}
                style={{ padding: '3px 7px', fontSize: 10.5 }}
                onClick={() => onChangePaperWidth(58)}
              >
                58mm
              </button>
              <button
                type="button"
                className={`chip ${paperWidth === 80 ? 'active' : ''}`}
                style={{ padding: '3px 7px', fontSize: 10.5 }}
                onClick={() => onChangePaperWidth(80)}
              >
                80mm
              </button>
            </div>
          </div>
        </div>

        {/* Fila 2: Filtros compactos + Botón para ocultar/mostrar línea de sonido */}
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
          <div style={{ display: 'flex', gap: 6, overflowX: 'auto', paddingBottom: 1 }}>
            <button
              type="button"
              className={`chip ${filterStatus === 'PENDIENTES' ? 'active' : ''}`}
              style={{ padding: '4px 10px', fontSize: 11.5 }}
              onClick={() => onChangeFilter('PENDIENTES')}
            >
              Pendientes ({pendingCount})
            </button>
            <button
              type="button"
              className={`chip ${filterStatus === 'LISTOS' ? 'active' : ''}`}
              style={{
                padding: '4px 10px',
                fontSize: 11.5,
                ...(filterStatus === 'LISTOS'
                  ? { background: '#2e7d32', borderColor: '#43a047', color: '#fff' }
                  : {})
              }}
              onClick={() => onChangeFilter('LISTOS')}
            >
              Listos ({readyCount})
            </button>
            <button
              type="button"
              className={`chip ${filterStatus === 'TODOS' ? 'active' : ''}`}
              style={{ padding: '4px 10px', fontSize: 11.5 }}
              onClick={() => onChangeFilter('TODOS')}
            >
              Recientes ({allCount})
            </button>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 5, flexWrap: 'wrap' }}>
            {displayMode === 'TV' && isTvMusicIdlePlaying && (
              <span
                className="badge-pill"
                style={{
                  background: 'rgba(14, 165, 233, 0.16)',
                  color: 'var(--blue-text)',
                  border: '1px solid #0284c7',
                  fontSize: 10.5
                }}
              >
                🎵 Música en espera
              </span>
            )}
            {onToggleHideSoundBar && (
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={onToggleHideSoundBar}
                data-testid="toggle_hide_sound_bar"
                style={{
                  minHeight: 28,
                  padding: '3px 8px',
                  fontSize: 11,
                  color: hideSoundBar ? 'var(--amber-text)' : 'var(--text-soft)',
                  borderColor: hideSoundBar ? 'rgba(255, 179, 0, 0.5)' : undefined
                }}
                title={
                  hideSoundBar
                    ? 'Mostrar barra de sonido y música para ver controles de audio'
                    : 'Ocultar línea de sonido para tener más visión de los pedidos'
                }
              >
                {hideSoundBar ? <Volume2 size={12} /> : <EyeOff size={12} />}
                {hideSoundBar ? 'Audio' : 'Ocultar sonido'}
              </button>
            )}
          </div>
        </div>

        {/* Fila 3 (Colapsable): Controles de alerta 15s + Música de fondo TV en espera */}
        {!hideSoundBar && onToggleSound && onTestSound && (
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              gap: 6,
              flexWrap: 'wrap',
              paddingTop: 5,
              borderTop: '1px dashed var(--border-dark)'
            }}
            data-testid="kitchen_sound_music_row"
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: 5, flexWrap: 'wrap' }}>
              {onChangeKitchenAlertTone && (
                <select
                  className="select"
                  value={kitchenAlertTone}
                  onChange={(e) => onChangeKitchenAlertTone(e.target.value as KitchenAlertTone)}
                  aria-label="Seleccionar tono de notificación"
                  data-testid="kitchen_toolbar_tone_select"
                  style={{
                    minHeight: 28,
                    height: 28,
                    padding: '2px 8px',
                    fontSize: 11,
                    fontWeight: 700,
                    width: 'auto',
                    background: 'var(--bg-surface)',
                    borderColor: 'var(--border-dark)',
                    color: 'var(--amber-text)'
                  }}
                >
                  {KITCHEN_TONE_OPTIONS.map((opt) => (
                    <option key={opt.id} value={opt.id}>
                      🔔 {opt.shortLabel}
                    </option>
                  ))}
                </select>
              )}
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={onToggleSound}
                style={{
                  minHeight: 28,
                  padding: '3px 8px',
                  fontSize: 11,
                  background: soundEnabled ? '#14532d' : '#7f1d1d',
                  borderColor: soundEnabled ? '#22c55e' : '#ef4444',
                  color: '#fff'
                }}
                title="Activar o silenciar alerta sonora de 15 segundos"
              >
                {soundEnabled ? <Volume2 size={12} /> : <VolumeX size={12} />}
                {soundEnabled ? 'Sonido 15s ON' : 'Silencio'}
              </button>
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={onTestSound}
                style={{ minHeight: 28, padding: '3px 8px', fontSize: 11 }}
                title="Probar alerta de 15 segundos"
              >
                <Music size={12} color="var(--amber-text)" /> Probar 15s
              </button>
            </div>

            {displayMode === 'TV' && onToggleTvBgMusic && onChangeTvBgMusicTrack && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 5, flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="btn btn-sm btn-surface"
                  onClick={onToggleTvBgMusic}
                  data-testid="toggle_tv_bg_music"
                  style={{
                    minHeight: 28,
                    padding: '3px 8px',
                    fontSize: 11,
                    background: tvBgMusicEnabled ? '#0369a1' : 'var(--bg-surface)',
                    borderColor: tvBgMusicEnabled ? '#38bdf8' : 'var(--border-dark)',
                    color: tvBgMusicEnabled ? '#fff' : 'var(--text-soft)'
                  }}
                  title="Reproducir música ambiental en Smart TV mientras NO haya pedidos pendientes"
                >
                  <Music size={12} /> {tvBgMusicEnabled ? 'Música TV ON' : 'Música TV OFF'}
                </button>
                <select
                  className="select"
                  value={tvBgMusicTrack}
                  onChange={(e) => onChangeTvBgMusicTrack(e.target.value as TvBgMusicTrack)}
                  aria-label="Música de fondo TV"
                  data-testid="tv_bg_music_select"
                  style={{
                    minHeight: 28,
                    height: 28,
                    padding: '2px 8px',
                    fontSize: 11,
                    fontWeight: 700,
                    width: 'auto',
                    background: 'var(--bg-surface)',
                    borderColor: 'var(--border-dark)',
                    color: 'var(--blue-text)'
                  }}
                >
                  {TV_BG_MUSIC_OPTIONS.map((opt) => (
                    <option key={opt.id} value={opt.id}>
                      {opt.label}
                    </option>
                  ))}
                </select>
                {onSelectCustomMusicFile && (
                  <>
                    <input
                      ref={fileInputRef}
                      type="file"
                      accept="audio/*"
                      style={{ display: 'none' }}
                      onChange={(e) => {
                        const f = e.target.files?.[0] || null;
                        if (f) onSelectCustomMusicFile(f);
                        e.target.value = '';
                      }}
                    />
                    <button
                      type="button"
                      className="btn btn-sm btn-surface"
                      style={{ minHeight: 28, padding: '3px 8px', fontSize: 11 }}
                      onClick={() => fileInputRef.current?.click()}
                      title="Elegir canción MP3/audio local para la TV"
                    >
                      <FolderOpen size={12} color="var(--amber-text)" />
                      {tvCustomMusicName ? tvCustomMusicName.slice(0, 14) : 'Elegir MP3'}
                    </button>
                  </>
                )}
                {onChangeTvBgMusicVolume && tvBgMusicEnabled && tvBgMusicTrack !== 'NONE' && (
                  <label
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: 4,
                      fontSize: 10.5,
                      color: 'var(--text-muted)',
                      fontWeight: 700
                    }}
                  >
                    Vol
                    <input
                      type="range"
                      min={0.05}
                      max={1}
                      step={0.05}
                      value={tvBgMusicVolume}
                      onChange={(e) => onChangeTvBgMusicVolume(parseFloat(e.target.value))}
                      style={{ width: 64, accentColor: '#0284c7', cursor: 'pointer' }}
                    />
                  </label>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    );
  }
);

KitchenToolbar.displayName = 'KitchenToolbar';

