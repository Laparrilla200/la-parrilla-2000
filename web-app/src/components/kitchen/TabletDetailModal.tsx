import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle,
  Phone,
  PlusCircle,
  Printer,
  RotateCcw,
  Trash2,
  X
} from 'lucide-react';
import { formatPaymentMethodLabel, parseCartItems, type OrderDoc, type PaperWidth } from '../../types/models';

interface TabletDetailModalProps {
  order: OrderDoc;
  paperWidth: PaperWidth;
  onClose: () => void;
  onPrint: () => void;
  onUpdateStatus: (nextStatus: string) => void;
  onCancelRequest: () => void;
}

export const TabletDetailModal: React.FC<TabletDetailModalProps> = React.memo(
  ({ order, paperWidth, onClose, onPrint, onUpdateStatus, onCancelRequest }) => {
    const items = useMemo(() => parseCartItems(order.itemsJson), [order.itemsJson]);
    const [checked, setChecked] = useState<number[]>([]);

    return (
      <div className="modal-backdrop" onClick={onClose}>
        <div
          className="modal-panel modal-panel-xl"
          style={{ border: '2px solid #e53935' }}
          onClick={(e) => e.stopPropagation()}
        >
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              marginBottom: 14,
              flexWrap: 'wrap',
              gap: 10
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
              <span
                style={{
                  background: '#d32f2f',
                  color: '#fff',
                  padding: '6px 14px',
                  borderRadius: 10,
                  fontSize: 22,
                  fontWeight: 900
                }}
              >
                COMANDA #{String(order.orderNumber).padStart(3, '0')}
              </span>
              <div>
                <div style={{ fontSize: 20, fontWeight: 900, color: 'var(--amber-text)' }}>
                  📍 {order.tableOrDestination}
                </div>
                <div style={{ fontSize: 14, color: 'var(--text-soft)', display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
                  <span>Cliente: {order.customerName}</span>
                  {order.customerPhone && (
                    <span style={{ color: 'var(--blue-text)', fontWeight: 700, display: 'inline-flex', alignItems: 'center', gap: 4 }}>
                      <Phone size={13} /> {order.customerPhone}
                    </span>
                  )}
                  <span
                    style={{
                      fontSize: 12,
                      fontWeight: 900,
                      padding: '2px 8px',
                      borderRadius: 6,
                      background: order.isPaid ? 'rgba(34, 197, 94, 0.16)' : 'var(--note-bg)',
                      border: `1px solid ${order.isPaid ? '#22c55e' : '#f59e0b'}`,
                      color: order.isPaid ? 'var(--green-text)' : 'var(--amber-text)'
                    }}
                  >
                    {order.isPaid
                      ? `✅ PAGADA • ${formatPaymentMethodLabel(order.paymentMethod, order.paymentCurrency)}${
                          order.referenceCode && order.referenceCode !== 'COBRO_RAPIDO'
                            ? ` (${order.referenceCode})`
                            : ''
                        }`
                      : '⏳ POR COBRAR'}
                  </span>
                </div>
              </div>
            </div>
            <button type="button" className="btn btn-surface" onClick={onClose}>
              <X size={20} />
            </button>
          </div>

          <div
            style={{
              display: 'flex',
              flexDirection: 'column',
              gap: 10,
              maxHeight: '56vh',
              overflowY: 'auto',
              marginBottom: 14
            }}
          >
            {items.map((item, idx) => {
              const isDone = checked.includes(idx);
              return (
                <div
                  key={`${item.menuItemId || idx}_${idx}`}
                  onClick={() =>
                    setChecked((prev) => (isDone ? prev.filter((x) => x !== idx) : [...prev, idx]))
                  }
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: 14,
                    padding: 14,
                    borderRadius: 14,
                    background: isDone ? 'rgba(34, 197, 94, 0.14)' : 'var(--bg-surface)',
                    border: `2px solid ${isDone ? '#43a047' : 'var(--border-dark)'}`,
                    cursor: 'pointer'
                  }}
                >
                  <input
                    type="checkbox"
                    checked={isDone}
                    onChange={() => {}}
                    style={{ width: 22, height: 22, accentColor: '#43a047', flexShrink: 0 }}
                  />
                  <span
                    style={{
                      width: 40,
                      height: 40,
                      borderRadius: '50%',
                      background: isDone ? '#43a047' : '#e53935',
                      color: '#fff',
                      display: 'inline-flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      fontSize: 20,
                      fontWeight: 900,
                      flexShrink: 0
                    }}
                  >
                    {item.quantity}
                  </span>
                  <div style={{ flex: 1 }}>
                    {(() => {
                      const activeFlavors = (item.selectedFlavors || []).filter((f) => Number(f.count || 0) > 0);
                      const udsLabel = item.requiredFlavorUnits && activeFlavors.length > 0 ? ` (${item.requiredFlavorUnits} UDS)` : '';
                      return (
                        <>
                          <div style={{ fontSize: 19, fontWeight: 900, color: isDone ? 'var(--green-text)' : 'var(--text-white)' }}>
                            {item.dishName.toUpperCase()}
                            {udsLabel}
                          </div>
                          {activeFlavors.length > 0 && (
                            <div
                              style={{
                                marginTop: 6,
                                background: 'var(--note-bg)',
                                borderLeft: '4px solid #f59e0b',
                                padding: '6px 10px',
                                borderRadius: '0 8px 8px 0',
                                fontWeight: 900,
                                fontSize: 16,
                                color: 'var(--text-white)',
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
                        </>
                      );
                    })()}
                    {item.excludedIngredientNames?.length > 0 && (
                      <div
                        style={{
                          marginTop: 6,
                          background: 'var(--excl-bg)',
                          borderLeft: '4px solid #ef4444',
                          padding: '5px 10px',
                          borderRadius: '0 8px 8px 0',
                          fontWeight: 900,
                          fontSize: 14.5,
                          color: 'var(--excl-text)',
                          display: 'flex',
                          alignItems: 'center',
                          gap: 6
                        }}
                      >
                        <AlertTriangle size={16} color="#ef4444" />
                        ATENCIÓN: {item.excludedIngredientNames.map((x) => `SIN ${x.toUpperCase()}`).join(' • ')}
                      </div>
                    )}
                    {item.selectedExtras && item.selectedExtras.length > 0 && (
                      <div
                        style={{
                          marginTop: 5,
                          background: 'var(--extra-bg)',
                          borderLeft: '4px solid #0284c7',
                          padding: '4px 10px',
                          borderRadius: '0 8px 8px 0',
                          fontWeight: 800,
                          fontSize: 14,
                          color: 'var(--extra-text)',
                          display: 'flex',
                          alignItems: 'center',
                          gap: 6
                        }}
                      >
                        <PlusCircle size={15} color="#0284c7" />
                        EXTRAS: {item.selectedExtras.map((ex) => ex.name.toUpperCase()).join(' • ')}
                      </div>
                    )}
                    {item.specialInstructions && (
                      <div
                        style={{
                          marginTop: 5,
                          background: 'var(--note-bg)',
                          borderLeft: '4px solid #d97706',
                          padding: '4px 10px',
                          borderRadius: '0 8px 8px 0',
                          color: 'var(--note-text)',
                          fontWeight: 800,
                          fontSize: 14.5
                        }}
                      >
                        👉 NOTA: {item.specialInstructions}
                      </div>
                    )}
                  </div>
                </div>
              );
            })}
          </div>

          {order.notes && (
            <div
              style={{
                background: 'var(--note-bg)',
                borderLeft: '4px solid #d97706',
                padding: 10,
                borderRadius: '0 10px 10px 0',
                color: 'var(--note-text)',
                fontSize: 14.5,
                marginBottom: 14
              }}
            >
              📝 Observación General: {order.notes}
            </div>
          )}

          <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
            <button type="button" className="btn btn-surface" style={{ height: 48 }} onClick={onPrint}>
              <Printer size={18} /> Imprimir ({paperWidth}mm)
            </button>
            <button type="button" className="btn btn-danger-outline" style={{ height: 48 }} onClick={onCancelRequest}>
              <Trash2 size={17} /> Cancelar
            </button>
            {order.status !== 'EN_COCINA' && (
              <button
                type="button"
                className="btn btn-surface"
                style={{ height: 48, color: 'var(--amber-text)', borderColor: 'rgba(251,191,36,0.5)' }}
                onClick={() => onUpdateStatus('EN_COCINA')}
              >
                <RotateCcw size={18} /> Reabrir en Cocina
              </button>
            )}
            {order.status === 'EN_COCINA' ? (
              <button
                type="button"
                className="btn btn-green"
                style={{ flex: 1, height: 48, fontSize: 15.5 }}
                onClick={() => onUpdateStatus('LISTO')}
              >
                <CheckCircle size={20} /> ✓ ¡Comanda Lista para Servir!
              </button>
            ) : order.status === 'LISTO' ? (
              <button
                type="button"
                className="btn btn-blue"
                style={{ flex: 1, height: 48, fontSize: 15.5 }}
                onClick={() => onUpdateStatus('ENTREGADO')}
              >
                Despachado / Entregado
              </button>
            ) : null}
          </div>
        </div>
      </div>
    );
  }
);

TabletDetailModal.displayName = 'TabletDetailModal';
