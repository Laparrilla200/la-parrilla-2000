import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { BellRing, CheckCircle, Music, Tv, Volume2, VolumeX } from 'lucide-react';
import { KitchenOrderCard } from '../components/kitchen/KitchenOrderCard';
import {
  KitchenToolbar,
  type KitchenDisplayMode,
  type KitchenFilterType
} from '../components/kitchen/KitchenToolbar';
import { TabletDetailModal } from '../components/kitchen/TabletDetailModal';
import { useApp } from '../context/AppContext';
import type { OrderDoc } from '../types/models';
import {
  KITCHEN_TONE_OPTIONS,
  isKitchenAudioUnlocked,
  playKitchenNewOrderSong,
  playKitchenReleaseChime,
  startTvBackgroundMusic,
  stopKitchenNewOrderSong,
  stopTvBackgroundMusic,
  unlockKitchenAudio,
  type KitchenAlertTone
} from '../utils/kitchenTvAudio';

const DISPLAY_MODE_STORAGE_KEY = 'parrilla_kds_display_mode';
const TV_SOUND_STORAGE_KEY = 'parrilla_tv_sound_enabled';

function resolveInitialDisplayMode(): KitchenDisplayMode {
  if (typeof window === 'undefined') return 'KDS';
  try {
    const params = new URLSearchParams(window.location.search);
    if (params.get('tv') === '1' || params.get('mode') === 'tv') {
      return 'TV';
    }
    const saved = localStorage.getItem(DISPLAY_MODE_STORAGE_KEY);
    if (saved === 'MOBILE' || saved === 'KDS' || saved === 'TV') {
      return saved;
    }
  } catch {
    // ignore storage errors
  }
  return window.innerWidth >= 700 ? 'KDS' : 'MOBILE';
}

function resolveInitialTvSound(): boolean {
  if (typeof window === 'undefined') return true;
  try {
    return localStorage.getItem(TV_SOUND_STORAGE_KEY) !== 'false';
  } catch {
    return true;
  }
}

export const KitchenPage: React.FC = () => {
  const {
    orders,
    kitchenOrders,
    kitchenSyncMeta,
    isOnline,
    reconnectCloud,
    paperWidth,
    setPaperWidth,
    isCleanViewMode,
    toggleCleanViewMode,
    isHeaderCollapsed,
    setHeaderCollapsed,
    updateOrderStatus,
    cancelOrder,
    printKitchenComanda,
    reprintOrderReceipt,
    kitchenAlertTone,
    setKitchenAlertTone,
    appTheme,
    toggleAppTheme,
    setIsTvDisplayMode,
    tvCardScale,
    setTvCardScale,
    hideKitchenSoundBar,
    setHideKitchenSoundBar,
    tvBgMusicEnabled,
    setTvBgMusicEnabled,
    tvBgMusicTrack,
    setTvBgMusicTrack,
    tvBgMusicVolume,
    setTvBgMusicVolume,
    tvCustomMusicName,
    tvCustomMusicUrl,
    setTvCustomMusicFile
  } = useApp();

  const [filterStatus, setFilterStatus] = useState<KitchenFilterType>('PENDIENTES');
  const [displayMode, setDisplayMode] = useState<KitchenDisplayMode>(resolveInitialDisplayMode);
  const [tvFocusedIndex, setTvFocusedIndex] = useState<number>(0);
  const [detailOrderId, setDetailOrderId] = useState<string | null>(null);
  const [orderToCancel, setOrderToCancel] = useState<OrderDoc | null>(null);
  const [nowMs, setNowMs] = useState<number>(() => Date.now());
  const [tvSoundEnabled, setTvSoundEnabled] = useState<boolean>(resolveInitialTvSound);
  const [audioUnlocked, setAudioUnlocked] = useState<boolean>(() => isKitchenAudioUnlocked());
  const [audioAutoplayBlocked, setAudioAutoplayBlocked] = useState<boolean>(false);
  const [newlyArrivedAlertOrder, setNewlyArrivedAlertOrder] = useState<OrderDoc | null>(null);

  const containerRef = useRef<HTMLDivElement | null>(null);
  const gridRef = useRef<HTMLDivElement | null>(null);
  const lastScrollTopRef = useRef<number>(0);
  const mountedAtRef = useRef<number>(Date.now());
  const knownPendingIdsRef = useRef<Set<string>>(new Set());
  const hasSettledInitialRef = useRef<boolean>(false);

  const handleChangeDisplayMode = useCallback(
    (mode: KitchenDisplayMode) => {
      setDisplayMode(mode);
      try {
        localStorage.setItem(DISPLAY_MODE_STORAGE_KEY, mode);
      } catch {
        // ignore storage errors
      }
      if (mode === 'TV') {
        setHeaderCollapsed(true);
        setTvFocusedIndex(0);
        void unlockKitchenAudio().then((ok) => {
          if (ok) {
            setAudioUnlocked(true);
            setAudioAutoplayBlocked(false);
          }
        });
      } else {
        stopKitchenNewOrderSong();
      }
    },
    [setHeaderCollapsed]
  );

  const toggleTvSound = useCallback(() => {
    setTvSoundEnabled((prev) => {
      const next = !prev;
      try {
        localStorage.setItem(TV_SOUND_STORAGE_KEY, String(next));
      } catch {
        // ignore
      }
      if (!next) {
        stopKitchenNewOrderSong();
      } else {
        void unlockKitchenAudio().then((ok) => {
          if (ok) {
            setAudioUnlocked(true);
            setAudioAutoplayBlocked(false);
          }
        });
      }
      return next;
    });
  }, []);

  // Al iniciar directamente en modo TV (e.g. ?tv=1), colapsar barra superior para vista limpia de pantalla
  useEffect(() => {
    if (displayMode === 'TV') {
      setHeaderCollapsed(true);
    }
  }, [displayMode, setHeaderCollapsed]);

  // Desbloquear Web Audio automáticamente al primer toque/clic/tecla en Teléfono, Tablet o Smart TV
  useEffect(() => {
    const handleUnlock = () => {
      void unlockKitchenAudio().then((ok) => {
        if (ok) {
          setAudioUnlocked(true);
          setAudioAutoplayBlocked(false);
        }
      });
    };
    window.addEventListener('pointerdown', handleUnlock, { passive: true });
    window.addEventListener('keydown', handleUnlock, { passive: true });
    return () => {
      window.removeEventListener('pointerdown', handleUnlock);
      window.removeEventListener('keydown', handleUnlock);
    };
  }, []);

  // Actualizar temporizador transcurrido cada 30 segundos + ventana inicial de 2.5s
  useEffect(() => {
    const settleTimer = window.setTimeout(() => {
      hasSettledInitialRef.current = true;
    }, 2500);
    const id = setInterval(() => setNowMs(Date.now()), 30000);
    return () => {
      window.clearTimeout(settleTimer);
      clearInterval(id);
    };
  }, []);

  useEffect(() => {
    setIsTvDisplayMode(displayMode === 'TV');
  }, [displayMode, setIsTvDisplayMode]);

  // Restaurar barra superior, modo ancho TV y detener canción/música al salir de Cocina
  useEffect(() => {
    return () => {
      stopKitchenNewOrderSong();
      stopTvBackgroundMusic();
      setHeaderCollapsed(false);
      setIsTvDisplayMode(false);
    };
  }, [setHeaderCollapsed, setIsTvDisplayMode]);

  // Escuchar scroll del contenedor principal `.main-container` para colapsar suavemente el .topbar
  useEffect(() => {
    const scrollEl = containerRef.current?.closest('.main-container') as HTMLElement | null;
    if (!scrollEl) return;

    lastScrollTopRef.current = scrollEl.scrollTop;
    let rafId = 0;

    const handleScroll = () => {
      if (rafId) return;
      rafId = window.requestAnimationFrame(() => {
        rafId = 0;
        const currentTop = scrollEl.scrollTop;
        const delta = currentTop - lastScrollTopRef.current;

        if (currentTop <= 16 && displayMode !== 'TV') {
          setHeaderCollapsed(false);
          lastScrollTopRef.current = currentTop;
          return;
        }
        if (delta > 18 && currentTop > 44) {
          setHeaderCollapsed(true);
          lastScrollTopRef.current = currentTop;
        } else if (delta < -16 && displayMode !== 'TV') {
          setHeaderCollapsed(false);
          lastScrollTopRef.current = currentTop;
        }
      });
    };

    scrollEl.addEventListener('scroll', handleScroll, { passive: true });
    return () => {
      if (rafId) window.cancelAnimationFrame(rafId);
      scrollEl.removeEventListener('scroll', handleScroll);
    };
  }, [displayMode, setHeaderCollapsed]);

  const { pendingOrders, readyOrders, recentOrders } = useMemo(() => {
    const pending = kitchenOrders.filter((o) => o.status === 'EN_COCINA');
    const ready = kitchenOrders.filter((o) => o.status === 'LISTO');

    const activeIds = new Set(kitchenOrders.map((o) => o.id));
    const historyTail = orders.filter((o) => o.status !== 'CANCELADO' && !activeIds.has(o.id)).slice(0, 40);
    const combinedRecent = [...pending, ...ready, ...historyTail];

    return {
      pendingOrders: pending,
      readyOrders: ready,
      recentOrders: combinedRecent
    };
  }, [kitchenOrders, orders]);

  const filteredOrders = useMemo(() => {
    if (filterStatus === 'PENDIENTES') return pendingOrders;
    if (filterStatus === 'LISTOS') return readyOrders;
    return recentOrders;
  }, [filterStatus, pendingOrders, readyOrders, recentOrders]);

  // Detectar nuevos pedidos que llegan a cocina y reproducir canción de ~7.2 segundos en Smart TV
  useEffect(() => {
    const currentIds = new Set(pendingOrders.map((o) => o.id));
    if (!hasSettledInitialRef.current && pendingOrders.length === 0) {
      return;
    }

    const isFirstNonEmptyLoad = !hasSettledInitialRef.current;
    if (isFirstNonEmptyLoad) {
      hasSettledInitialRef.current = true;
    }

    const newlyArrived = pendingOrders.filter((order) => {
      if (knownPendingIdsRef.current.has(order.id)) return false;
      if (isFirstNonEmptyLoad) {
        return (order.timestamp || 0) >= mountedAtRef.current - 10000;
      }
      return true;
    });

    knownPendingIdsRef.current = currentIds;

    if (newlyArrived.length > 0) {
      setNewlyArrivedAlertOrder(newlyArrived[0]);
      if (tvSoundEnabled) {
        void playKitchenNewOrderSong(displayMode, kitchenAlertTone).then((started) => {
          if (started) {
            setAudioUnlocked(true);
            setAudioAutoplayBlocked(false);
          } else {
            setAudioAutoplayBlocked(true);
          }
        });
      }
    }
  }, [pendingOrders, displayMode, tvSoundEnabled, kitchenAlertTone]);

  useEffect(() => {
    if (!newlyArrivedAlertOrder) return;
    const t = window.setTimeout(() => setNewlyArrivedAlertOrder(null), 15000);
    return () => window.clearTimeout(t);
  }, [newlyArrivedAlertOrder]);

  const isTvMusicIdleActive =
    displayMode === 'TV' &&
    tvBgMusicEnabled &&
    tvBgMusicTrack !== 'NONE' &&
    pendingOrders.length === 0 &&
    !newlyArrivedAlertOrder;

  // Música de fondo en Smart TV SOLO cuando NO hay pedidos pendientes (se pausa al instante cuando llega una orden)
  useEffect(() => {
    if (!isTvMusicIdleActive) {
      stopTvBackgroundMusic();
      return;
    }
    void startTvBackgroundMusic(tvBgMusicTrack, tvBgMusicVolume, tvCustomMusicUrl).then((ok) => {
      if (!ok && tvBgMusicTrack !== 'CUSTOM_FILE') {
        setAudioAutoplayBlocked(true);
      }
    });
  }, [isTvMusicIdleActive, tvBgMusicTrack, tvBgMusicVolume, tvCustomMusicUrl]);

  // Mantener índice enfocado válido si se liberó o canceló una comanda
  useEffect(() => {
    if (filteredOrders.length === 0) {
      setTvFocusedIndex(0);
    } else if (tvFocusedIndex >= filteredOrders.length) {
      setTvFocusedIndex(filteredOrders.length - 1);
    }
  }, [filteredOrders.length, tvFocusedIndex]);

  const releaseOrder = useCallback(
    (order: OrderDoc) => {
      if (order.status === 'EN_COCINA') {
        playKitchenReleaseChime();
        void updateOrderStatus(order.id, 'LISTO');
      } else if (order.status === 'LISTO') {
        playKitchenReleaseChime();
        void updateOrderStatus(order.id, 'ENTREGADO');
      } else {
        setDetailOrderId(order.id);
      }
    },
    [updateOrderStatus]
  );

  // Soporte completo para Control Remoto Smart TV (Flechas 2D, OK/Enter, 1/2/3 filtros, I/M detalle)
  useEffect(() => {
    if (displayMode !== 'TV') return;

    const handleKeyDown = (e: KeyboardEvent) => {
      const targetTag = (e.target as HTMLElement | null)?.tagName;
      if (targetTag === 'INPUT' || targetTag === 'TEXTAREA' || targetTag === 'SELECT') {
        return;
      }

      if (detailOrderId || orderToCancel) {
        if (e.key === 'Escape' || e.key === 'Backspace') {
          e.preventDefault();
          setDetailOrderId(null);
          setOrderToCancel(null);
        }
        return;
      }

      // Teclas rápidas numéricas de control remoto TV para cambiar filtro
      if (e.key === '1') {
        e.preventDefault();
        setFilterStatus('PENDIENTES');
        setTvFocusedIndex(0);
        return;
      }
      if (e.key === '2') {
        e.preventDefault();
        setFilterStatus('LISTOS');
        setTvFocusedIndex(0);
        return;
      }
      if (e.key === '3') {
        e.preventDefault();
        setFilterStatus('TODOS');
        setTvFocusedIndex(0);
        return;
      }

      if (filteredOrders.length === 0) return;

      // Calcular columnas actuales del grid en el DOM para navegación 2D precisa con ArrowUp / ArrowDown
      const getGridColumns = () => {
        const cards = gridRef.current?.querySelectorAll<HTMLElement>('[data-tv-card="true"]');
        if (!cards || cards.length < 2) return 1;
        const firstTop = Math.round(cards[0].getBoundingClientRect().top);
        let cols = 0;
        for (let i = 0; i < cards.length; i++) {
          if (Math.abs(Math.round(cards[i].getBoundingClientRect().top) - firstTop) <= 8) {
            cols++;
          } else {
            break;
          }
        }
        return Math.max(1, cols);
      };

      if (e.key === 'ArrowRight') {
        e.preventDefault();
        setTvFocusedIndex((prev) => (prev + 1) % filteredOrders.length);
      } else if (e.key === 'ArrowLeft') {
        e.preventDefault();
        setTvFocusedIndex((prev) => (prev - 1 + filteredOrders.length) % filteredOrders.length);
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        const cols = getGridColumns();
        setTvFocusedIndex((prev) => Math.min(filteredOrders.length - 1, prev + cols));
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        const cols = getGridColumns();
        setTvFocusedIndex((prev) => Math.max(0, prev - cols));
      } else if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        const focusedOrder = filteredOrders[Math.min(tvFocusedIndex, filteredOrders.length - 1)];
        if (focusedOrder) {
          releaseOrder(focusedOrder);
        }
      } else if (e.key === 'i' || e.key === 'I' || e.key === 'm' || e.key === 'M') {
        e.preventDefault();
        const focusedOrder = filteredOrders[Math.min(tvFocusedIndex, filteredOrders.length - 1)];
        if (focusedOrder) {
          setDetailOrderId(focusedOrder.id);
        }
      } else if (e.key === 'Escape') {
        e.preventDefault();
        handleChangeDisplayMode('KDS');
        setHeaderCollapsed(false);
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [
    displayMode,
    detailOrderId,
    orderToCancel,
    filteredOrders,
    tvFocusedIndex,
    releaseOrder,
    handleChangeDisplayMode,
    setHeaderCollapsed
  ]);

  const detailOrder = useMemo(() => {
    if (!detailOrderId) return null;
    return (
      kitchenOrders.find((o) => o.id === detailOrderId) ||
      orders.find((o) => o.id === detailOrderId) ||
      null
    );
  }, [detailOrderId, kitchenOrders, orders]);

  const handleOpenDetail = useCallback((order: OrderDoc) => {
    setDetailOrderId(order.id);
  }, []);

  const handleExpandHeader = useCallback(() => {
    setHeaderCollapsed(false);
    if (isCleanViewMode) toggleCleanViewMode();
    const scrollEl = containerRef.current?.closest('.main-container') as HTMLElement | null;
    scrollEl?.scrollTo({ top: 0, behavior: 'smooth' });
  }, [isCleanViewMode, setHeaderCollapsed, toggleCleanViewMode]);

  const gridClassName =
    displayMode === 'TV'
      ? `grid-kds-tv tv-scale-${tvCardScale.toLowerCase()}`
      : displayMode === 'KDS'
      ? 'grid-kds-tablet'
      : '';

  return (
    <div ref={containerRef} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
      <KitchenToolbar
        filterStatus={filterStatus}
        onChangeFilter={(next) => {
          setFilterStatus(next);
          setTvFocusedIndex(0);
        }}
        pendingCount={pendingOrders.length}
        readyCount={readyOrders.length}
        allCount={recentOrders.length}
        displayMode={displayMode}
        onChangeDisplayMode={handleChangeDisplayMode}
        tvCardScale={tvCardScale}
        onChangeTvCardScale={setTvCardScale}
        paperWidth={paperWidth}
        onChangePaperWidth={setPaperWidth}
        isHeaderCollapsed={isHeaderCollapsed}
        isCleanViewMode={isCleanViewMode}
        onExpandHeader={handleExpandHeader}
        onToggleCleanView={toggleCleanViewMode}
        isOnline={isOnline}
        syncMeta={kitchenSyncMeta}
        onReconnect={() => void reconnectCloud()}
        soundEnabled={tvSoundEnabled}
        onToggleSound={toggleTvSound}
        hideSoundBar={hideKitchenSoundBar}
        onToggleHideSoundBar={() => setHideKitchenSoundBar(!hideKitchenSoundBar)}
        kitchenAlertTone={kitchenAlertTone}
        onChangeKitchenAlertTone={setKitchenAlertTone}
        tvBgMusicEnabled={tvBgMusicEnabled}
        onToggleTvBgMusic={() => setTvBgMusicEnabled(!tvBgMusicEnabled)}
        tvBgMusicTrack={tvBgMusicTrack}
        onChangeTvBgMusicTrack={setTvBgMusicTrack}
        tvBgMusicVolume={tvBgMusicVolume}
        onChangeTvBgMusicVolume={setTvBgMusicVolume}
        tvCustomMusicName={tvCustomMusicName}
        onSelectCustomMusicFile={(file) => void setTvCustomMusicFile(file)}
        isTvMusicIdlePlaying={isTvMusicIdleActive}
        appTheme={appTheme}
        onToggleTheme={toggleAppTheme}
        onTestSound={() => {
          void unlockKitchenAudio().then((ok) => {
            setAudioUnlocked(ok);
            setAudioAutoplayBlocked(!ok);
            stopTvBackgroundMusic();
            void playKitchenNewOrderSong(displayMode, kitchenAlertTone);
          });
        }}
      />

      {tvSoundEnabled && audioAutoplayBlocked && displayMode !== 'TV' && (
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 10,
            background: '#451a03',
            border: '1px solid #f59e0b',
            borderRadius: 10,
            padding: '8px 12px',
            color: '#fef08a',
            fontSize: 12.5,
            fontWeight: 700
          }}
        >
          <span>El navegador bloqueó el audio automático. Toca para activar alertas de 15s en este dispositivo.</span>
          <button
            type="button"
            className="btn btn-sm btn-surface"
            style={{ borderColor: '#fbbf24', color: '#fef08a' }}
            onClick={() => {
              void unlockKitchenAudio().then((ok) => {
                setAudioUnlocked(ok);
                setAudioAutoplayBlocked(!ok);
                if (ok) void playKitchenNewOrderSong(displayMode, kitchenAlertTone);
              });
            }}
          >
            Activar Audio
          </button>
        </div>
      )}

      {newlyArrivedAlertOrder && (
        <div
          className="tv-new-order-banner"
          data-testid="tv_new_order_alert_banner"
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 12,
            background: '#7f1d1d',
            border: '2px solid #ffd54f',
            borderRadius: 12,
            padding: '10px 16px',
            color: '#fff',
            boxShadow: '0 8px 24px rgba(0,0,0,0.45)'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, fontWeight: 900, fontSize: 16 }}>
            <BellRing size={22} color="#ffd54f" />
            <span>
              ¡NUEVO PEDIDO #{String(newlyArrivedAlertOrder.orderNumber).padStart(3, '0')} EN COCINA! •{' '}
              {newlyArrivedAlertOrder.tableOrDestination || 'General'} (
              {newlyArrivedAlertOrder.customerName || 'Cliente'})
            </span>
          </div>
          <button
            type="button"
            className="btn btn-sm btn-surface"
            onClick={() => {
              stopKitchenNewOrderSong();
              setNewlyArrivedAlertOrder(null);
            }}
            style={{ color: '#ffd54f', borderColor: '#ffd54f' }}
          >
            OK
          </button>
        </div>
      )}

      {filteredOrders.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: 36 }}>
          <CheckCircle size={42} color="#43a047" style={{ marginBottom: 8 }} />
          <div style={{ fontSize: 17, fontWeight: 800 }}>¡Todo al día en cocina!</div>
          <div style={{ fontSize: 13, color: '#9ca3af', marginTop: 4 }}>
            No hay comandas en esta pestaña. Las nuevas órdenes llegan en tiempo real al instante.
          </div>
        </div>
      ) : (
        <div
          ref={gridRef}
          className={gridClassName}
          style={displayMode === 'MOBILE' ? { display: 'flex', flexDirection: 'column', gap: 10 } : undefined}
        >
          {filteredOrders.map((order, idx) => (
            <KitchenOrderCard
              key={order.id}
              order={order}
              paperWidth={paperWidth}
              displayMode={displayMode}
              tvCardScale={tvCardScale}
              isTvFocused={displayMode === 'TV' && idx === tvFocusedIndex}
              nowMs={nowMs}
              onFocusCard={() => setTvFocusedIndex(idx)}
              onOpenDetail={handleOpenDetail}
              onUpdateStatus={(id, next) => {
                if (next === 'LISTO' || next === 'ENTREGADO') playKitchenReleaseChime();
                void updateOrderStatus(id, next);
              }}
              onPrintKitchen={printKitchenComanda}
              onReprintReceipt={reprintOrderReceipt}
              onRequestCancel={setOrderToCancel}
            />
          ))}
        </div>
      )}

      {displayMode === 'TV' && (
        <div className="kds-tv-guide-bar" data-testid="tv_remote_guide_bar">
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 7, flexWrap: 'wrap' }}>
            <Tv size={16} color="var(--amber-text)" />
            <span>
              SMART TV: ◀ ▶ ▲ ▼ Mover • <strong>OK</strong> Liberar • <strong>1/2/3</strong> Filtros
            </span>
            {!hideKitchenSoundBar && tvSoundEnabled && (!audioUnlocked || audioAutoplayBlocked) && (
              <span
                style={{
                  background: '#78350f',
                  color: '#fef08a',
                  border: '1px solid #f59e0b',
                  borderRadius: 6,
                  padding: '2px 8px',
                  fontSize: 11
                }}
              >
                Pulsa OK para activar audio TV
              </span>
            )}
          </span>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
            {!hideKitchenSoundBar ? (
              <>
                <select
                  className="select"
                  value={kitchenAlertTone}
                  onChange={(e) => setKitchenAlertTone(e.target.value as KitchenAlertTone)}
                  aria-label="Seleccionar tono de Smart TV"
                  data-testid="tv_footer_tone_select"
                  style={{
                    minHeight: 30,
                    height: 30,
                    padding: '2px 8px',
                    fontSize: 11.5,
                    fontWeight: 700,
                    width: 'auto',
                    background: 'var(--bg-surface)',
                    borderColor: '#f59e0b',
                    color: 'var(--amber-text)'
                  }}
                >
                  {KITCHEN_TONE_OPTIONS.map((opt) => (
                    <option key={opt.id} value={opt.id}>
                      🎵 {opt.shortLabel}
                    </option>
                  ))}
                </select>
                <button
                  type="button"
                  className="btn btn-sm btn-surface"
                  onClick={toggleTvSound}
                  data-testid="toggle_web_tv_sound"
                  style={{
                    minHeight: 30,
                    background: tvSoundEnabled ? '#14532d' : '#7f1d1d',
                    borderColor: tvSoundEnabled ? '#22c55e' : '#ef4444',
                    color: '#fff'
                  }}
                >
                  {tvSoundEnabled ? <Volume2 size={13} /> : <VolumeX size={13} />}
                  {tvSoundEnabled ? 'Audio ON' : 'Silencio'}
                </button>
                <button
                  type="button"
                  className="btn btn-sm btn-surface"
                  data-testid="test_web_tv_sound"
                  style={{ minHeight: 30 }}
                  onClick={() => {
                    void unlockKitchenAudio().then((ok) => {
                      setAudioUnlocked(ok);
                      setAudioAutoplayBlocked(!ok);
                      stopTvBackgroundMusic();
                      void playKitchenNewOrderSong('TV', kitchenAlertTone);
                    });
                  }}
                >
                  <Music size={13} color="var(--amber-text)" /> Probar 15s
                </button>
              </>
            ) : (
              <button
                type="button"
                className="btn btn-sm btn-surface"
                style={{ minHeight: 30, color: 'var(--amber-text)' }}
                onClick={() => setHideKitchenSoundBar(false)}
              >
                <Volume2 size={13} /> Mostrar Sonido
              </button>
            )}
            <button
              type="button"
              className="btn btn-sm btn-surface"
              style={{ minHeight: 30 }}
              onClick={() => {
                handleChangeDisplayMode('KDS');
                setHeaderCollapsed(false);
              }}
            >
              Salir TV
            </button>
          </div>
        </div>
      )}

      {detailOrder && (
        <TabletDetailModal
          order={detailOrder}
          paperWidth={paperWidth}
          onClose={() => setDetailOrderId(null)}
          onPrint={() => printKitchenComanda(detailOrder)}
          onUpdateStatus={async (nextStatus) => {
            const id = detailOrder.id;
            setDetailOrderId(null);
            if (nextStatus === 'LISTO' || nextStatus === 'ENTREGADO') playKitchenReleaseChime();
            await updateOrderStatus(id, nextStatus);
          }}
          onCancelRequest={() => {
            setOrderToCancel(detailOrder);
            setDetailOrderId(null);
          }}
        />
      )}

      {orderToCancel && (
        <div className="modal-backdrop" onClick={() => setOrderToCancel(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>¿Cancelar Pedido #{orderToCancel.orderNumber}?</h3>
            <p style={{ color: 'var(--text-muted)', fontSize: 13.5 }}>
              Al cancelar este pedido, los insumos descontados se devolverán automáticamente al inventario.
            </p>
            <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end', marginTop: 16 }}>
              <button type="button" className="btn btn-outline" onClick={() => setOrderToCancel(null)}>
                Volver
              </button>
              <button
                type="button"
                className="btn btn-primary"
                onClick={async () => {
                  const id = orderToCancel.id;
                  setOrderToCancel(null);
                  await cancelOrder(id, true);
                }}
              >
                Sí, Cancelar y Restaurar Stock
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
