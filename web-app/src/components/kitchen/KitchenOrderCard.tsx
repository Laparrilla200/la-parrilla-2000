import React, { useEffect, useMemo, useRef } from 'react';
import {
  AlertTriangle,
  Check,
  Clock,
  Maximize2,
  Phone,
  PlusCircle,
  Printer,
  RotateCcw,
  Trash2,
  Tv
} from 'lucide-react';
import { formatPaymentMethodLabel, parseCartItems, type OrderDoc, type PaperWidth, type TvCardScale } from '../../types/models';
import type { KitchenDisplayMode } from './KitchenToolbar';

interface KitchenOrderCardProps {
  order: OrderDoc;
  paperWidth: PaperWidth;
  displayMode: KitchenDisplayMode;
  tvCardScale?: TvCardScale;
  isTvFocused?: boolean;
  nowMs: number;
  onFocusCard?: () => void;
  onOpenDetail: (order: OrderDoc) => void;
  onUpdateStatus: (orderId: string, nextStatus: string) => void;
  onPrintKitchen: (order: OrderDoc) => void;
  onReprintReceipt: (order: OrderDoc) => void;
  onRequestCancel: (order: OrderDoc) => void;
}

export const KitchenOrderCard: React.FC<KitchenOrderCardProps> = React.memo(
  ({
    order,
    paperWidth,
    displayMode,
    tvCardScale = 'NORMAL',
    isTvFocused = false,
    nowMs,
    onFocusCard,
    onOpenDetail,
    onUpdateStatus,
    onPrintKitchen,
    onReprintReceipt,
    onRequestCancel
  }) => {
    const cardRef = useRef<HTMLElement | null>(null);
    const items = useMemo(() => parseCartItems(order.itemsJson), [order.itemsJson]);

    const elapsedMin = useMemo(
      () => Math.max(0, Math.floor((nowMs - (order.timestamp || nowMs)) / 60000)),
      [nowMs, order.timestamp]
    );

    const orderTimeLabel = useMemo(() => {
      try {
        return new Date(order.timestamp).toLocaleTimeString('es-VE', {
          hour: '2-digit',
          minute: '2-digit',
          hour12: false
        });
      } catch {
        return '--:--';
      }
    }, [order.timestamp]);

    const isTvMode = displayMode === 'TV';
    const isLargeMode = displayMode === 'KDS' || isTvMode;
    const tvBadgeSize = tvCardScale === 'LARGE' ? 22 : tvCardScale === 'COMPACT' ? 16 : 18.5;
    const tvTitleSize = tvCardScale === 'LARGE' ? 19.5 : tvCardScale === 'COMPACT' ? 14.5 : 16.5;
    const tvDishSize = tvCardScale === 'LARGE' ? 19.5 : tvCardScale === 'COMPACT' ? 14.5 : 16.5;
    const tvNoteSize = tvCardScale === 'LARGE' ? 15.5 : tvCardScale === 'COMPACT' ? 12.5 : 13.8;
    const tvQtyBox = tvCardScale === 'LARGE' ? 32 : tvCardScale === 'COMPACT' ? 24 : 27;

    useEffect(() => {
      if (isTvMode && isTvFocused && cardRef.current) {
        cardRef.current.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
      }
    }, [isTvMode, isTvFocused]);

    const isPending = order.status === 'EN_COCINA';
    const isReady = order.status === 'LISTO';
    const isUrgent = elapsedMin >= 15 && isPending;

    const accentColor = isPending
      ? isUrgent
        ? '#dc2626'
        : '#d97706'
      : isReady
      ? '#16a34a'
      : '#64748b';

    const statusLabel = isPending
      ? isUrgent
        ? 'DEMORADO'
        : 'EN PREPARACIÓN'
      : isReady
      ? '¡LISTO PARA SERVIR!'
      : order.status === 'ENTREGADO'
      ? 'DESPACHADO'
      : order.status;

    return (
      <article
        ref={cardRef}
        tabIndex={isTvMode ? 0 : undefined}
        className={`card kds-card ${isTvMode && isTvFocused ? 'kds-card-tv-focused' : ''}`}
        style={{
          borderColor: accentColor,
          borderWidth: isUrgent ? 2 : 1,
          borderLeftWidth: 4,
          cursor: 'pointer',
          padding: isTvMode
            ? tvCardScale === 'COMPACT'
              ? '8px 9px'
              : tvCardScale === 'LARGE'
                ? '13px 14px'
                : '9px 10px'
            : isLargeMode
              ? 14
              : 12,
          display: 'flex',
          flexDirection: 'column',
          gap: isTvMode ? (tvCardScale === 'COMPACT' ? 5 : 6) : 8,
          background: isUrgent ? 'var(--urgent-card-bg)' : undefined
        }}
        onClick={() => {
          if (isTvMode) onFocusCard?.();
          onOpenDetail(order);
        }}
        data-tv-card="true"
        data-testid={`kitchen_order_card_${order.id}`}
      >
        {isTvMode && isTvFocused && (
          <div
            style={{
              background: isReady ? '#4ade80' : '#ffb300',
              color: '#000',
              fontWeight: 900,
              fontSize: 10.5,
              padding: '3px 8px',
              borderRadius: 6,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              gap: 6
            }}
          >
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
              <Tv size={12} />
              {isPending
                ? 'SELECCIONADO • OK PARA LIBERAR'
                : isReady
                ? 'SELECCIONADO • OK PARA DESPACHAR'
                : 'SELECCIONADO • OK PARA VER'}
            </span>
            <span style={{ fontSize: 9.5, opacity: 0.85 }}>I = OPCIONES</span>
          </div>
        )}

        {/* Encabezado compacto de la comanda */}
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 6 }}>
          <div style={{ display: 'flex', alignItems: 'flex-start', gap: 7, minWidth: 0 }}>
            <span
              style={{
                background: isUrgent ? '#b91c1c' : '#d32f2f',
                color: '#fff',
                fontWeight: 900,
                fontSize: isTvMode ? tvBadgeSize : isLargeMode ? 20 : 17,
                padding: isTvMode ? (tvCardScale === 'COMPACT' ? '3px 7px' : '4px 8px') : '5px 10px',
                borderRadius: 8,
                flexShrink: 0,
                letterSpacing: 0.3
              }}
            >
              #{String(order.orderNumber).padStart(3, '0')}
            </span>

            <div style={{ minWidth: 0 }}>
              <div
                style={{
                  fontWeight: 900,
                  fontSize: isTvMode ? tvTitleSize : isLargeMode ? 18.5 : 16.5,
                  color: 'var(--text-white)',
                  lineHeight: 1.15,
                  wordBreak: 'break-word'
                }}
              >
                {order.tableOrDestination || 'Mesa'}
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 5, flexWrap: 'wrap', marginTop: 2 }}>
                <span style={{ fontSize: isTvMode ? (tvCardScale === 'COMPACT' ? 11.5 : 12.5) : isLargeMode ? 13.5 : 12.5, color: 'var(--text-muted)', fontWeight: 700 }}>
                  {order.customerName || 'Cliente'}
                </span>
                {order.customerPhone && (
                  <span
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: 3,
                      fontSize: 10.5,
                      fontWeight: 700,
                      color: 'var(--blue-text)',
                      background: 'var(--extra-bg)',
                      border: '1px solid rgba(56, 189, 248, 0.35)',
                      padding: '1px 6px',
                      borderRadius: 999
                    }}
                  >
                    <Phone size={10} /> {order.customerPhone}
                  </span>
                )}
              </div>
            </div>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexShrink: 0 }}>
            <div style={{ textAlign: 'right' }}>
              <div
                style={{
                  fontSize: isTvMode ? 12.5 : isLargeMode ? 12.5 : 12,
                  fontWeight: 800,
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 4,
                  color: isUrgent ? 'var(--red-text)' : 'var(--text-soft)',
                  background: isUrgent ? 'var(--excl-bg)' : 'var(--bg-surface)',
                  border: '1px solid var(--border-dark)',
                  padding: '2px 7px',
                  borderRadius: 999
                }}
              >
                <Clock size={11} /> {orderTimeLabel} • {elapsedMin}m
              </div>
              <div
                style={{
                  fontSize: isTvMode ? 11.5 : 11.5,
                  fontWeight: 900,
                  color: accentColor,
                  marginTop: 2,
                  letterSpacing: 0.3
                }}
              >
                {statusLabel}
              </div>
              <div
                style={{
                  display: 'inline-block',
                  marginTop: 3,
                  fontSize: isTvMode ? 11 : 10.5,
                  fontWeight: 900,
                  padding: '2px 6px',
                  borderRadius: 6,
                  background: order.isPaid ? 'rgba(34, 197, 94, 0.16)' : 'var(--note-bg)',
                  border: `1px solid ${order.isPaid ? '#22c55e' : '#f59e0b'}`,
                  color: order.isPaid ? 'var(--green-text)' : 'var(--amber-text)'
                }}
                data-testid={`kitchen_paid_badge_${order.orderNumber}`}
              >
                {order.isPaid
                  ? `✅ PAGADA • ${formatPaymentMethodLabel(order.paymentMethod, order.paymentCurrency)}${
                      order.referenceCode && order.referenceCode !== 'COBRO_RAPIDO'
                        ? ` (${order.referenceCode})`
                        : ''
                    }`
                  : '⏳ POR COBRAR'}
              </div>
            </div>
            {!isTvMode && (
              <span
                title="Ampliar comanda en pantalla completa"
                style={{
                  width: 30,
                  height: 30,
                  borderRadius: '50%',
                  background: 'var(--bg-variant)',
                  display: 'inline-flex',
                  alignItems: 'center',
                  justifyContent: 'center'
                }}
              >
                <Maximize2 size={15} color="var(--blue-text)" />
              </span>
            )}
          </div>
        </div>

        {/* Lista de platillos con especificaciones de alto contraste */}
        <div
          style={{
            borderTop: '1px solid var(--border-dark)',
            paddingTop: isTvMode ? 6 : 8,
            display: 'flex',
            flexDirection: 'column',
            gap: isTvMode ? 6 : 8
          }}
        >
          {items.map((item, idx) => {
            const activeFlavors = (item.selectedFlavors || []).filter((f) => Number(f.count || 0) > 0);
            const hasFlavors = activeFlavors.length > 0;
            const hasExclusions = Boolean(item.excludedIngredientNames?.length);
            const hasExtras = Boolean(item.selectedExtras?.length);
            const hasNotes = Boolean(item.specialInstructions?.trim());
            const udsLabel = item.requiredFlavorUnits && hasFlavors ? ` (${item.requiredFlavorUnits} UDS)` : '';

            return (
              <div
                key={`${item.menuItemId || idx}_${idx}`}
                style={{
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 3,
                  paddingBottom: idx < items.length - 1 ? (isTvMode ? 5 : 6) : 0,
                  borderBottom: idx < items.length - 1 ? '1px dashed var(--border-dark)' : 'none'
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: isTvMode ? 7 : 10 }}>
                  <span
                    style={{
                      width: isTvMode ? tvQtyBox : isLargeMode ? 34 : 28,
                      height: isTvMode ? tvQtyBox : isLargeMode ? 34 : 28,
                      borderRadius: '50%',
                      background: '#e53935',
                      color: '#fff',
                      display: 'inline-flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      fontWeight: 900,
                      fontSize: isTvMode ? (tvCardScale === 'COMPACT' ? 14 : 16) : isLargeMode ? 17 : 14.5,
                      flexShrink: 0
                    }}
                  >
                    {item.quantity}
                  </span>
                  <span
                    style={{
                      fontWeight: 900,
                      fontSize: isTvMode ? tvDishSize : isLargeMode ? 18.5 : 16,
                      color: 'var(--text-white)',
                      lineHeight: 1.18
                    }}
                  >
                    {item.dishName.toUpperCase()}
                    {udsLabel}
                  </span>
                </div>

                {/* Especificaciones en bloque indentado de alto contraste */}
                {(hasFlavors || hasExclusions || hasExtras || hasNotes) && (
                  <div
                    style={{
                      marginLeft: isTvMode ? tvQtyBox + 6 : isLargeMode ? 44 : 38,
                      display: 'flex',
                      flexDirection: 'column',
                      gap: 3.5
                    }}
                  >
                    {hasFlavors && (
                      <div
                        data-testid={`kitchen_item_flavors_${idx}`}
                        style={{
                          background: 'var(--note-bg)',
                          borderLeft: '4px solid #f59e0b',
                          borderRadius: '0 6px 6px 0',
                          padding: isTvMode ? '4px 8px' : '5px 9px',
                          color: 'var(--text-white)',
                          fontWeight: 900,
                          fontSize: isTvMode ? tvNoteSize + 1 : isLargeMode ? 15.5 : 14,
                          lineHeight: 1.25,
                          display: 'flex',
                          flexDirection: 'column',
                          gap: 2
                        }}
                      >
                        {activeFlavors.map((fl, fi) => (
                          <div key={`${fl.name}-${fi}`}>
                            • {fl.count} {fl.name.toUpperCase()}
                          </div>
                        ))}
                      </div>
                    )}
                    {hasExclusions && (
                      <div
                        style={{
                          background: 'var(--excl-bg)',
                          borderLeft: '4px solid #ef4444',
                          borderRadius: '0 6px 6px 0',
                          padding: isTvMode ? '3px 7px' : '4px 9px',
                          color: 'var(--excl-text)',
                          fontWeight: 900,
                          fontSize: isTvMode ? tvNoteSize : isLargeMode ? 14.5 : 13.5,
                          lineHeight: 1.22,
                          display: 'flex',
                          alignItems: 'center',
                          gap: 5
                        }}
                      >
                        <AlertTriangle size={14} color="#ef4444" style={{ flexShrink: 0 }} />
                        <span>
                          {item.excludedIngredientNames.map((x) => `SIN ${x.toUpperCase()}`).join(' • ')}
                        </span>
                      </div>
                    )}

                    {hasExtras && (
                      <div
                        style={{
                          background: 'var(--extra-bg)',
                          borderLeft: '4px solid #0284c7',
                          borderRadius: '0 6px 6px 0',
                          padding: isTvMode ? '3px 7px' : '4px 9px',
                          color: 'var(--extra-text)',
                          fontWeight: 800,
                          fontSize: isTvMode ? tvNoteSize : isLargeMode ? 14 : 13,
                          lineHeight: 1.22,
                          display: 'flex',
                          alignItems: 'center',
                          gap: 5,
                          flexWrap: 'wrap'
                        }}
                      >
                        <PlusCircle size={13} color="#0284c7" style={{ flexShrink: 0 }} />
                        <span>
                          EXTRAS: {item.selectedExtras!.map((ex) => ex.name.toUpperCase()).join(' • ')}
                        </span>
                      </div>
                    )}

                    {hasNotes && (
                      <div
                        style={{
                          background: 'var(--note-bg)',
                          borderLeft: '4px solid #d97706',
                          borderRadius: '0 6px 6px 0',
                          padding: isTvMode ? '3px 7px' : '4px 9px',
                          color: 'var(--note-text)',
                          fontWeight: 800,
                          fontSize: isTvMode ? tvNoteSize : isLargeMode ? 14.5 : 13.5,
                          lineHeight: 1.22
                        }}
                      >
                        👉 NOTA: {item.specialInstructions}
                      </div>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>

        {/* Observación general de la orden */}
        {order.notes && (
          <div
            style={{
              background: 'var(--note-bg)',
              borderLeft: '4px solid #d97706',
              padding: isTvMode ? '4px 7px' : '7px 10px',
              borderRadius: '0 8px 8px 0',
              fontSize: isTvMode ? tvNoteSize : isLargeMode ? 14 : 13,
              lineHeight: 1.22,
              fontWeight: 800,
              color: 'var(--note-text)'
            }}
          >
            📝 Observación: {order.notes}
          </div>
        )}

        {/* Acciones rápidas con UI optimista */}
        <div
          style={{ display: 'flex', gap: 6, marginTop: 'auto', paddingTop: 3, flexWrap: 'wrap' }}
          onClick={(e) => e.stopPropagation()}
        >
          {isTvMode ? (
            <>
              {isPending ? (
                <button
                  type="button"
                  className="btn btn-green"
                  style={{ flex: 1, minHeight: 40, fontSize: 13.5, fontWeight: 900 }}
                  onClick={() => onUpdateStatus(order.id, 'LISTO')}
                  data-testid={`mark_ready_button_${order.id}`}
                >
                  <Check size={16} /> ✓ LIBERAR PEDIDO (OK)
                </button>
              ) : isReady ? (
                <button
                  type="button"
                  className="btn btn-blue"
                  style={{ flex: 1, minHeight: 40, fontSize: 13.5, fontWeight: 900 }}
                  onClick={() => onUpdateStatus(order.id, 'ENTREGADO')}
                  data-testid={`mark_delivered_button_${order.id}`}
                >
                  <Check size={16} /> ✓ DESPACHAR (OK)
                </button>
              ) : (
                <button
                  type="button"
                  className="btn btn-surface"
                  style={{ flex: 1, minHeight: 40, fontSize: 13, fontWeight: 800 }}
                  onClick={() => onOpenDetail(order)}
                >
                  Ver Detalle
                </button>
              )}
              <button
                type="button"
                className="btn btn-outline"
                style={{ minHeight: 40, padding: '6px 10px' }}
                onClick={() => onOpenDetail(order)}
                title="Opciones, imprimir o reabrir"
              >
                <Maximize2 size={14} />
              </button>
            </>
          ) : (
            <>
              <button
                type="button"
                className="btn btn-sm btn-outline"
                onClick={() => onPrintKitchen(order)}
                title="Imprimir comanda de cocina"
              >
                <Printer size={13} /> {paperWidth}mm
              </button>

              {isPending ? (
                <button
                  type="button"
                  className="btn btn-sm btn-green"
                  style={{ flex: 1, minWidth: 130 }}
                  onClick={() => onUpdateStatus(order.id, 'LISTO')}
                  data-testid={`mark_ready_button_${order.id}`}
                >
                  ✓ Marcar Listo
                </button>
              ) : isReady ? (
                <>
                  <button
                    type="button"
                    className="btn btn-sm btn-surface"
                    onClick={() => onUpdateStatus(order.id, 'EN_COCINA')}
                    title="Devolver a preparación en cocina"
                    style={{ color: 'var(--amber-text)', borderColor: 'rgba(251,191,36,0.45)' }}
                    data-testid={`reopen_order_button_${order.id}`}
                  >
                    <RotateCcw size={13} /> Reabrir
                  </button>
                  <button
                    type="button"
                    className="btn btn-sm btn-blue"
                    style={{ flex: 1 }}
                    onClick={() => onUpdateStatus(order.id, 'ENTREGADO')}
                    data-testid={`mark_delivered_button_${order.id}`}
                  >
                    Despachado
                  </button>
                </>
              ) : (
                <>
                  <button
                    type="button"
                    className="btn btn-sm btn-surface"
                    onClick={() => onUpdateStatus(order.id, 'EN_COCINA')}
                    title="Reabrir en cocina"
                    style={{ color: 'var(--amber-text)', borderColor: 'rgba(251,191,36,0.45)' }}
                  >
                    <RotateCcw size={13} /> Reabrir
                  </button>
                  <button
                    type="button"
                    className="btn btn-sm btn-surface"
                    style={{ flex: 1 }}
                    onClick={() => onReprintReceipt(order)}
                  >
                    Ver Factura
                  </button>
                </>
              )}

              <button
                type="button"
                className="btn btn-sm btn-danger-outline"
                onClick={() => onRequestCancel(order)}
                title="Cancelar pedido y devolver insumos"
              >
                <Trash2 size={13} />
              </button>
            </>
          )}
        </div>
      </article>
    );
  }
);

KitchenOrderCard.displayName = 'KitchenOrderCard';
