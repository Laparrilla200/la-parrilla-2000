import React, { useMemo, useState } from 'react';
import {
  ArrowRightLeft,
  BarChart3,
  CheckCircle2,
  CreditCard,
  DollarSign,
  HandCoins,
  Home,
  Lock,
  Monitor,
  Printer,
  Smartphone,
  Trash2,
  X
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatPaymentMethodLabel, parseClosureTableBreakdown, type ClosureDoc } from '../types/models';
import { generateClosureReceiptHtml } from '../utils/thermalPrinter';

export const ClosuresPage: React.FC = () => {
  const {
    orders,
    activeShiftOrders,
    lastShiftClosureTimestamp,
    nextOrderNumber,
    closures,
    tipPayouts,
    tipStats,
    internalConsumptions,
    setCurrentScreen,
    config,
    paperWidth,
    generateClosure,
    reprintClosure,
    sendPrintJobToPc,
    recordTipPayout,
    settleAllTips,
    deleteTipPayout,
    showToast
  } = useApp();
  const [filterType, setFilterType] = useState<'TODOS' | 'DIARIO' | 'SEMANAL' | 'MENSUAL'>('TODOS');
  const [pendingClosureType, setPendingClosureType] = useState<'DIARIO' | 'SEMANAL' | 'MENSUAL' | null>(null);
  const [closureNotes, setClosureNotes] = useState('');
  const [isGenerating, setIsGenerating] = useState(false);

  const [payoutAmountText, setPayoutAmountText] = useState('');
  const [payoutRecipient, setPayoutRecipient] = useState('Personal de Turno');
  const [payoutNotes, setPayoutNotes] = useState('');

  const shiftStats = useMemo(() => {
    const start = new Date();
    start.setHours(0, 0, 0, 0);
    const startOfToday = start.getTime();

    const sortedOrders = [...activeShiftOrders].sort((a, b) => (a.orderNumber || 0) - (b.orderNumber || 0));
    const firstOrderNum = sortedOrders.length > 0 ? sortedOrders[0].orderNumber || 0 : 0;
    const lastOrderNum = sortedOrders.length > 0 ? sortedOrders[sortedOrders.length - 1].orderNumber || 0 : 0;
    const shiftStartMs =
      lastShiftClosureTimestamp > 0
        ? lastShiftClosureTimestamp
        : sortedOrders.length > 0
          ? Math.min(...sortedOrders.map((o) => o.timestamp || Date.now()))
          : startOfToday;

    const netUsd = activeShiftOrders.reduce((s, o) => s + (o.totalUsd || 0), 0);
    const netBs = activeShiftOrders.reduce((s, o) => s + (o.totalBs || 0), 0);
    const tipsUsd = activeShiftOrders.reduce((s, o) => s + (o.tipUsd || 0), 0);
    const tipsBs = activeShiftOrders.reduce((s, o) => s + (o.tipBs || 0), 0);

    return {
      count: activeShiftOrders.length,
      paidCount: activeShiftOrders.filter((o) => o.isPaid).length,
      unpaidCount: activeShiftOrders.filter((o) => !o.isPaid).length,
      sortedOrders,
      firstOrderNum,
      lastOrderNum,
      shiftStartMs,
      netUsd,
      netBs,
      tipsUsd,
      tipsBs,
      totalUsd: netUsd + tipsUsd,
      totalBs: netBs + tipsBs,
      usdCash: activeShiftOrders.reduce((s, o) => s + (o.amountUsdPaid || 0), 0),
      pagoMovilBs: activeShiftOrders.reduce((s, o) => s + (o.amountPagoMovilBs || 0), 0),
      puntoVentaBs: activeShiftOrders.reduce((s, o) => s + (o.amountPuntoVentaBs || 0), 0),
      transferBs: activeShiftOrders.reduce((s, o) => s + (o.amountTransferBs || 0), 0)
    };
  }, [activeShiftOrders, lastShiftClosureTimestamp]);

  const periodStatsForPending = useMemo(() => {
    if (pendingClosureType === 'DIARIO' || !pendingClosureType) {
      return {
        count: shiftStats.count,
        firstOrderNum: shiftStats.firstOrderNum,
        lastOrderNum: shiftStats.lastOrderNum,
        totalUsd: shiftStats.totalUsd,
        totalBs: shiftStats.totalBs
      };
    }
    const now = Date.now();
    const startMs =
      pendingClosureType === 'SEMANAL'
        ? now - 7 * 24 * 60 * 60 * 1000
        : now - 30 * 24 * 60 * 60 * 1000;
    const periodOrders = orders.filter((o) => o.timestamp >= startMs && o.status !== 'CANCELADO');
    const netUsd = periodOrders.reduce((s, o) => s + (o.totalUsd || 0), 0);
    const netBs = periodOrders.reduce((s, o) => s + (o.totalBs || 0), 0);
    const tipsUsd = periodOrders.reduce((s, o) => s + (o.tipUsd || 0), 0);
    const tipsBs = periodOrders.reduce((s, o) => s + (o.tipBs || 0), 0);
    return {
      count: periodOrders.length,
      firstOrderNum: periodOrders.length ? Math.min(...periodOrders.map((o) => o.orderNumber || 0)) : 0,
      lastOrderNum: periodOrders.length ? Math.max(...periodOrders.map((o) => o.orderNumber || 0)) : 0,
      totalUsd: netUsd + tipsUsd,
      totalBs: netBs + tipsBs
    };
  }, [pendingClosureType, shiftStats, orders]);

  const houseStats = useMemo(() => {
    const startToday = new Date();
    startToday.setHours(0, 0, 0, 0);
    const todayMs = startToday.getTime();
    const monthMs = Date.now() - 30 * 24 * 60 * 60 * 1000;
    const todayEntries = internalConsumptions.filter((c) => (c.timestamp || 0) >= todayMs);
    const monthEntries = internalConsumptions.filter((c) => (c.timestamp || 0) >= monthMs);
    return {
      todayUsd: todayEntries.reduce((s, c) => s + (c.totalValueUsd || 0), 0),
      todayCount: todayEntries.length,
      monthUsd: monthEntries.reduce((s, c) => s + (c.totalValueUsd || 0), 0),
      jefesMonthUsd: monthEntries.filter((c) => c.consumerGroup === 'JEFES').reduce((s, c) => s + (c.totalValueUsd || 0), 0),
      familiaresMonthUsd: monthEntries.filter((c) => c.consumerGroup === 'FAMILIARES').reduce((s, c) => s + (c.totalValueUsd || 0), 0),
      trabajadoresMonthUsd: monthEntries.filter((c) => c.consumerGroup === 'TRABAJADORES').reduce((s, c) => s + (c.totalValueUsd || 0), 0)
    };
  }, [internalConsumptions]);

  const filteredClosures = useMemo(() => {
    if (filterType === 'TODOS') return closures;
    return closures.filter((c) => c.closureType?.toUpperCase() === filterType);
  }, [closures, filterType]);

  const handleConfirmGenerate = async () => {
    if (!pendingClosureType || isGenerating) return;
    setIsGenerating(true);
    try {
      await generateClosure(pendingClosureType, closureNotes.trim());
      setPendingClosureType(null);
      setClosureNotes('');
    } finally {
      setIsGenerating(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* Header */}
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <BarChart3 size={24} color="#e53935" />
          <div>
            <h2 style={{ margin: 0, fontSize: 19, fontWeight: 900 }}>Cierres de Caja & Finanzas</h2>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
              Jornada separada por cierre (reinicio de facturación al #1) e historial sincronizado
            </div>
          </div>
        </div>
        <span className="badge-pill" style={{ background: 'var(--bg-variant)', color: 'var(--yellow-text)', padding: '6px 12px', fontSize: 12 }}>
          {shiftStats.count} facturas en jornada ({shiftStats.paidCount} pagadas • {shiftStats.unpaidCount} pend.) • Próx: #{String(nextOrderNumber).padStart(4, '0')}
        </span>
      </div>

      {/* Live Shift Card */}
      <div className="card card-crimson">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8, marginBottom: 12 }}>
          <div>
            <span style={{ fontWeight: 800, fontSize: 16 }}>Jornada Actual (En Vivo)</span>
            <div style={{ fontSize: 12, color: 'var(--blue-text)', fontWeight: 700, marginTop: 2 }}>
              {shiftStats.count > 0
                ? `Desde ${new Date(shiftStats.shiftStartMs).toLocaleString('es-VE', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' })} • Facturas #${String(shiftStats.firstOrderNum).padStart(4, '0')} → #${String(shiftStats.lastOrderNum).padStart(4, '0')}`
                : `Jornada limpia desde ${new Date(shiftStats.shiftStartMs).toLocaleString('es-VE', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' })} • Próxima factura #0001`}
            </div>
          </div>
          <span style={{ fontWeight: 800, fontSize: 13, color: 'var(--amber-text)' }}>
            Tasa: {config.exchangeRateUsdToBs.toFixed(2)} Bs/$
          </span>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: 12, marginBottom: 14 }}>
          <div style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-dark)', padding: 14, borderRadius: 12 }}>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Ventas Netas Jornada</div>
            <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--text-white)' }}>${shiftStats.netUsd.toFixed(2)}</div>
            <div style={{ fontSize: 11.5, color: 'var(--text-soft)' }}>{shiftStats.netBs.toFixed(2)} Bs</div>
          </div>
          <div style={{ background: 'rgba(46, 125, 50, 0.14)', padding: 14, borderRadius: 12, border: '1px solid #2e7d32' }}>
            <div style={{ fontSize: 12, color: 'var(--green-text)' }}>💚 Propinas Jornada (Separadas)</div>
            <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--green-text)' }}>${shiftStats.tipsUsd.toFixed(2)}</div>
            <div style={{ fontSize: 11.5, color: 'var(--green-text)' }}>{shiftStats.tipsBs.toFixed(2)} Bs</div>
          </div>
          <div style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-dark)', padding: 14, borderRadius: 12 }}>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Total Cobrado (Ventas + Propina)</div>
            <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--amber-text)' }}>${shiftStats.totalUsd.toFixed(2)}</div>
            <div style={{ fontSize: 11.5, color: 'var(--yellow-text)' }}>{shiftStats.totalBs.toFixed(2)} Bs</div>
          </div>
        </div>

        <div style={{ borderTop: '1px solid var(--border-dark)', paddingTop: 12, display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(195px, 1fr))', gap: 10 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', background: 'rgba(46, 125, 50, 0.12)', border: '1px solid rgba(46, 125, 50, 0.3)', padding: '10px 12px', borderRadius: 10 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 13, color: 'var(--green-text)' }}>
              <DollarSign size={16} /> Efectivo / Zelle ($)
            </span>
            <strong style={{ fontSize: 15 }}>${shiftStats.usdCash.toFixed(2)}</strong>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', background: 'var(--extra-bg)', border: '1px solid rgba(56, 189, 248, 0.3)', padding: '10px 12px', borderRadius: 10 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 13, color: 'var(--blue-text)' }}>
              <Smartphone size={16} /> Pago Móvil (Bs)
            </span>
            <strong style={{ fontSize: 15 }}>{shiftStats.pagoMovilBs.toFixed(2)} Bs</strong>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', background: 'var(--note-bg)', border: '1px solid rgba(245, 158, 11, 0.3)', padding: '10px 12px', borderRadius: 10 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 13, color: 'var(--amber-text)' }}>
              <CreditCard size={16} /> Punto de Venta (Bs)
            </span>
            <strong style={{ fontSize: 15 }}>{shiftStats.puntoVentaBs.toFixed(2)} Bs</strong>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', background: 'var(--bg-subtle)', border: '1px solid var(--border-dark)', padding: '10px 12px', borderRadius: 10 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 13, color: 'var(--text-soft)' }}>
              <ArrowRightLeft size={16} /> Transferencia (Bs)
            </span>
            <strong style={{ fontSize: 15 }}>{shiftStats.transferBs.toFixed(2)} Bs</strong>
          </div>
        </div>

        {/* Detalle Mesa por Mesa de la Jornada Actual */}
        <div style={{ borderTop: '1px dashed var(--border-dark)', marginTop: 14, paddingTop: 12 }}>
          <div style={{ fontWeight: 800, fontSize: 13.5, color: 'var(--amber-text)', marginBottom: 8 }}>
            🪑 Mesas / Facturas de la Jornada Actual (Una por Una — {shiftStats.sortedOrders.length})
          </div>
          {shiftStats.sortedOrders.length === 0 ? (
            <div style={{ fontSize: 12.5, color: 'var(--text-muted)' }}>No hay facturas registradas en esta jornada aún. La próxima comenzará en #0001.</div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6, maxHeight: 240, overflowY: 'auto' }}>
              {shiftStats.sortedOrders.map((ord) => {
                const paidUsd = (ord.totalUsd || 0) + (ord.tipUsd || 0);
                const paidBs = (ord.totalBs || 0) + (ord.tipBs || 0);
                return (
                  <div
                    key={ord.id}
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      gap: 8,
                      background: ord.isPaid ? 'rgba(46, 125, 50, 0.12)' : 'var(--note-bg)',
                      border: `1px solid ${ord.isPaid ? '#2e7d32' : '#d97706'}`,
                      borderRadius: 8,
                      padding: '7px 10px',
                      fontSize: 12.5
                    }}
                  >
                    <div>
                      <div style={{ fontWeight: 800, color: 'var(--text-white)' }}>
                        #{String(ord.orderNumber).padStart(4, '0')} • {ord.tableOrDestination} ({ord.customerName})
                      </div>
                      <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                        {formatPaymentMethodLabel(ord.paymentMethod, ord.paymentCurrency)} •{' '}
                        <strong style={{ color: ord.isPaid ? 'var(--green-text)' : 'var(--amber-text)' }}>
                          {ord.isPaid ? 'PAGADA' : 'PENDIENTE'}
                        </strong>
                      </div>
                    </div>
                    <div style={{ textAlign: 'right' }}>
                      <div style={{ fontWeight: 900, color: ord.isPaid ? 'var(--green-text)' : 'var(--amber-text)' }}>
                        ${paidUsd.toFixed(2)} USD
                      </div>
                      <div style={{ fontSize: 11, color: 'var(--text-soft)' }}>{paidBs.toFixed(0)} Bs</div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* Control y Liquidación de Propinas Acumuladas */}
      <div className="card" style={{ borderColor: '#2e7d32' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <HandCoins size={22} color="var(--green-text)" />
            <div>
              <h3 style={{ margin: 0, fontSize: 16, fontWeight: 900 }}>Control y Liquidación de Propinas Acumuladas</h3>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Pagadas: <strong style={{ color: 'var(--green-text)' }}>${tipStats.paidUsd.toFixed(2)}</strong> • Falta por pagar:{' '}
                <strong style={{ color: tipStats.remainingUsd > 0 ? 'var(--amber-text)' : 'var(--green-text)' }}>
                  ${tipStats.remainingUsd.toFixed(2)}
                </strong>
              </div>
            </div>
          </div>

          <button
            type="button"
            className="btn btn-green btn-sm"
            disabled={tipStats.remainingUsd <= 0.009}
            onClick={() => void settleAllTips(payoutRecipient || 'Personal de Turno', 'Liquidación total de propinas')}
          >
            <CheckCircle2 size={15} /> Liquidar Todo (${tipStats.remainingUsd.toFixed(2)})
          </button>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: 10, marginBottom: 12 }}>
          <div style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-dark)', padding: 10, borderRadius: 10 }}>
            <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>Propinas Acumuladas</div>
            <div style={{ fontSize: 19, fontWeight: 900, color: 'var(--text-white)' }}>${tipStats.accumulatedUsd.toFixed(2)}</div>
          </div>
          <div style={{ background: 'rgba(46, 125, 50, 0.14)', border: '1px solid rgba(46, 125, 50, 0.3)', padding: 10, borderRadius: 10 }}>
            <div style={{ fontSize: 11.5, color: 'var(--green-text)' }}>Ya Pagadas</div>
            <div style={{ fontSize: 19, fontWeight: 900, color: 'var(--green-text)' }}>${tipStats.paidUsd.toFixed(2)}</div>
          </div>
          <div style={{ background: 'var(--note-bg)', border: '1px solid rgba(245, 158, 11, 0.3)', padding: 10, borderRadius: 10 }}>
            <div style={{ fontSize: 11.5, color: 'var(--amber-text)' }}>Falta por Pagar</div>
            <div style={{ fontSize: 19, fontWeight: 900, color: 'var(--amber-text)' }}>${tipStats.remainingUsd.toFixed(2)}</div>
          </div>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: 8, alignItems: 'end', marginBottom: 12 }}>
          <div>
            <label className="label">Monto a Pagar ($)</label>
            <input
              className="input"
              type="number"
              step="0.5"
              placeholder={tipStats.remainingUsd.toFixed(2)}
              value={payoutAmountText}
              onChange={(e) => setPayoutAmountText(e.target.value)}
            />
          </div>
          <div>
            <label className="label">Entregado a</label>
            <input
              className="input"
              value={payoutRecipient}
              onChange={(e) => setPayoutRecipient(e.target.value)}
              placeholder="Ej. Mesoneros / Cocina"
            />
          </div>
          <div>
            <label className="label">Nota (Opcional)</label>
            <input
              className="input"
              value={payoutNotes}
              onChange={(e) => setPayoutNotes(e.target.value)}
              placeholder="Ej. Abono parcial turno"
            />
          </div>
          <button
            type="button"
            className="btn btn-primary"
            style={{ height: 44 }}
            onClick={() => {
              const amt = parseFloat(payoutAmountText) || 0;
              if (amt <= 0) {
                showToast('Ingresa un monto válido mayor a $0');
                return;
              }
              void recordTipPayout({
                amountUsd: amt,
                paidTo: payoutRecipient.trim() || 'Personal de Turno',
                notes: payoutNotes.trim(),
                isFullSettlement: amt >= tipStats.remainingUsd - 0.01
              });
              setPayoutAmountText('');
              setPayoutNotes('');
            }}
          >
            Registrar Pago
          </button>
        </div>

        {tipPayouts.length > 0 && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 6, maxHeight: 190, overflowY: 'auto' }}>
            {tipPayouts.slice(0, 10).map((p) => (
              <div
                key={p.id}
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  background: 'var(--bg-surface)',
                  border: '1px solid var(--border-dark)',
                  padding: '8px 10px',
                  borderRadius: 8,
                  fontSize: 12
                }}
              >
                <div>
                  <strong style={{ color: 'var(--green-text)' }}>${p.amountUsd.toFixed(2)}</strong> • {p.paidTo}
                  {p.notes ? <span style={{ color: 'var(--text-muted)' }}> ({p.notes})</span> : null}
                  <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                    {new Date(p.timestamp).toLocaleString('es-VE')} • Por: {p.paidBy}
                  </div>
                </div>
                <button
                  type="button"
                  className="btn btn-sm btn-danger-outline"
                  onClick={() => void deleteTipPayout(p.id)}
                  title="Eliminar registro de pago de propina"
                >
                  <Trash2 size={13} />
                </button>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Control Aparte: Consumo Casa, Jefes & Personal (NO suma a ventas) */}
      <div className="card" style={{ borderColor: '#f59e0b', background: 'var(--note-bg)' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 10 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <Home size={20} color="var(--amber-text)" />
            <div>
              <h3 style={{ margin: 0, fontSize: 15.5, fontWeight: 900, color: 'var(--yellow-text)' }}>
                Control Aparte: Consumo Casa, Jefes & Personal
              </h3>
              <div style={{ fontSize: 11.5, color: 'var(--text-soft)' }}>
                Descontado del inventario sin sumarse a ventas de caja
              </div>
            </div>
          </div>
          <button
            type="button"
            className="btn btn-sm btn-surface"
            onClick={() => setCurrentScreen('HOUSE_CONSUMPTION')}
          >
            Abrir / Descontar Consumo →
          </button>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 8 }}>
          <div style={{ background: 'var(--bg-deep)', border: '1px solid var(--border-dark)', padding: 10, borderRadius: 8 }}>
            <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Hoy ({houseStats.todayCount} reg.)</div>
            <div style={{ fontSize: 17, fontWeight: 900, color: 'var(--amber-text)' }}>${houseStats.todayUsd.toFixed(2)}</div>
          </div>
          <div style={{ background: 'var(--bg-deep)', border: '1px solid var(--border-dark)', padding: 10, borderRadius: 8 }}>
            <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Últimos 30 días</div>
            <div style={{ fontSize: 17, fontWeight: 900, color: 'var(--text-white)' }}>${houseStats.monthUsd.toFixed(2)}</div>
          </div>
          <div style={{ background: 'var(--bg-deep)', border: '1px solid var(--border-dark)', padding: 10, borderRadius: 8 }}>
            <div style={{ fontSize: 11, color: 'var(--yellow-text)' }}>Jefes + Familia (30d)</div>
            <div style={{ fontSize: 16, fontWeight: 800 }}>
              ${(houseStats.jefesMonthUsd + houseStats.familiaresMonthUsd).toFixed(2)}
            </div>
          </div>
          <div style={{ background: 'var(--bg-deep)', border: '1px solid var(--border-dark)', padding: 10, borderRadius: 8 }}>
            <div style={{ fontSize: 11, color: 'var(--blue-text)' }}>Trabajadores (30d)</div>
            <div style={{ fontSize: 16, fontWeight: 800 }}>${houseStats.trabajadoresMonthUsd.toFixed(2)}</div>
          </div>
        </div>
      </div>

      {/* Generate Closures */}
      <div className="card">
        <div style={{ marginBottom: 12 }}>
          <div style={{ fontWeight: 800, fontSize: 15 }}>Generar Cierre e Imprimir Ticket ({paperWidth}mm)</div>
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
            Calcula automáticamente el cuadre del período, lo guarda en Firebase y abre la impresión térmica
          </div>
        </div>

        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-primary"
            style={{ flex: '1 1 180px' }}
            onClick={() => {
              setClosureNotes('');
              setPendingClosureType('DIARIO');
            }}
          >
            <Lock size={16} /> Cierre Diario
          </button>
          <button
            type="button"
            className="btn btn-outline"
            style={{ flex: '1 1 140px' }}
            onClick={() => {
              setClosureNotes('');
              setPendingClosureType('SEMANAL');
            }}
          >
            Cierre Semanal
          </button>
          <button
            type="button"
            className="btn btn-outline"
            style={{ flex: '1 1 140px' }}
            onClick={() => {
              setClosureNotes('');
              setPendingClosureType('MENSUAL');
            }}
          >
            Cierre Mensual
          </button>
        </div>
      </div>

      {/* History */}
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 12 }}>
          <h3 style={{ margin: 0, fontSize: 16, fontWeight: 800 }}>Historial de Cierres Emitidos</h3>
          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
            {(['TODOS', 'DIARIO', 'SEMANAL', 'MENSUAL'] as const).map((t) => (
              <button key={t} type="button" className={`chip ${filterType === t ? 'active' : ''}`} onClick={() => setFilterType(t)}>
                {t}
              </button>
            ))}
          </div>
        </div>

        {filteredClosures.length === 0 ? (
          <div style={{ textAlign: 'center', padding: '28px 10px', color: 'var(--text-muted)', fontSize: 13 }}>
            No hay registros de cierres guardados para este filtro aún.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {filteredClosures.map((c) => (
              <ClosureHistoryRow
                key={c.id}
                closure={c}
                onReprint={() => reprintClosure(c)}
                onSendToPc={() => {
                  const html = generateClosureReceiptHtml(c, config, paperWidth);
                  void sendPrintJobToPc({
                    jobType: 'CLOSURE',
                    title: `Cierre ${c.closureType} #${String(c.closureNumber).padStart(4, '0')}`,
                    html,
                    paperWidth,
                    tableOrDestination: `Cierre ${c.closureType}`,
                    customerName: c.closedBy || 'Caja',
                    itemsSummary: `${c.orderCount} factura(s)`,
                    totalUsd: c.totalSalesUsd || 0
                  });
                }}
              />
            ))}
          </div>
        )}
      </div>

      {/* Confirmation Modal */}
      {pendingClosureType && (
        <div className="modal-backdrop" onClick={() => !isGenerating && setPendingClosureType(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
              <h3 style={{ margin: 0, fontSize: 18, fontWeight: 900 }}>¿Generar Cierre {pendingClosureType}?</h3>
              <button type="button" className="btn btn-surface btn-sm" onClick={() => setPendingClosureType(null)} disabled={isGenerating}>
                <X size={16} />
              </button>
            </div>

            <p style={{ fontSize: 13, color: 'var(--text-soft)', lineHeight: 1.5, marginTop: 0 }}>
              {pendingClosureType === 'DIARIO'
                ? `Esta acción cerrará las ${periodStatsForPending.count} facturas de la jornada actual, guardará el cierre en la nube, reiniciará el próximo número de factura a #0001 e imprimirá el ticket térmico de ${paperWidth}mm.`
                : `Esta acción totalizará las ventas del período (${periodStatsForPending.count} facturas), guardará el cierre permanente en la nube y emitirá el comprobante térmico de ${paperWidth}mm.`}
            </p>

            <div style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-dark)', borderRadius: 10, padding: 12, marginBottom: 12 }}>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                {pendingClosureType === 'DIARIO' ? 'Jornada actual por cerrar:' : `Total del período ${pendingClosureType}:`}
              </div>
              <div style={{ fontSize: 16, fontWeight: 900, color: 'var(--amber-text)' }}>
                ${periodStatsForPending.totalUsd.toFixed(2)} USD ({periodStatsForPending.totalBs.toFixed(2)} Bs)
              </div>
              <div style={{ fontSize: 11.5, color: 'var(--blue-text)', marginTop: 4 }}>
                {periodStatsForPending.lastOrderNum > 0
                  ? `Facturas emitidas: ${periodStatsForPending.count} (Del #${String(periodStatsForPending.firstOrderNum).padStart(4, '0')} al #${String(periodStatsForPending.lastOrderNum).padStart(4, '0')})`
                  : 'Sin facturas registradas en esta jornada'}
              </div>
            </div>

            <label className="label">Notas u observaciones del cierre (opcional)</label>
            <textarea
              className="textarea"
              rows={2}
              value={closureNotes}
              onChange={(e) => setClosureNotes(e.target.value)}
              placeholder="Ej: Cuadre turno noche sin novedades"
            />

            <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end', marginTop: 16 }}>
              <button type="button" className="btn btn-outline" onClick={() => setPendingClosureType(null)} disabled={isGenerating}>
                Cancelar
              </button>
              <button type="button" className="btn btn-primary" onClick={handleConfirmGenerate} disabled={isGenerating}>
                <Printer size={16} /> {isGenerating ? 'Generando...' : `Generar e Imprimir ${paperWidth}mm`}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

const ClosureHistoryRow: React.FC<{
  closure: ClosureDoc;
  onReprint: () => void;
  onSendToPc: () => void;
}> = ({ closure, onReprint, onSendToPc }) => {
  const [showTables, setShowTables] = useState(false);
  const tables = useMemo(() => parseClosureTableBreakdown(closure.tableBreakdownJson), [closure.tableBreakdownJson]);

  const dateText = new Date(closure.timestamp).toLocaleString('es-VE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  });
  const startText = closure.startDate
    ? new Date(closure.startDate).toLocaleString('es-VE', {
        day: '2-digit',
        month: '2-digit',
        hour: '2-digit',
        minute: '2-digit'
      })
    : '';
  const hasInvoiceRange = (closure.lastOrderNumber || 0) > 0;
  const firstInv = String(closure.firstOrderNumber || (hasInvoiceRange ? 1 : 0)).padStart(4, '0');
  const lastInv = String(closure.lastOrderNumber || 0).padStart(4, '0');

  return (
    <div
      style={{
        background: 'var(--bg-surface)',
        border: '1px solid var(--border-dark)',
        borderRadius: 12,
        padding: 12,
        display: 'flex',
        flexDirection: 'column',
        gap: 10
      }}
    >
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          gap: 12,
          flexWrap: 'wrap'
        }}
      >
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 4, flexWrap: 'wrap' }}>
            <span className="badge-pill" style={{ background: '#d32f2f', color: '#fff' }}>
              {closure.closureType}
            </span>
            <strong style={{ fontSize: 15 }}>
              Cierre #{String(closure.closureNumber).padStart(4, '0')}
            </strong>
            {hasInvoiceRange && (
              <span
                className="badge-pill"
                style={{ background: 'var(--extra-bg)', color: 'var(--blue-text)', border: '1px solid rgba(56, 189, 248, 0.35)' }}
              >
                Facturas: {closure.orderCount} • Del #{firstInv} al #{lastInv}
              </span>
            )}
          </div>
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
            {startText ? `Jornada: ${startText} → ${dateText}` : dateText} • Facturas: {closure.orderCount} • Resp: {closure.closedBy}
          </div>
          {closure.notes && (
            <div style={{ fontSize: 12, color: 'var(--text-soft)', marginTop: 2 }}>Nota: {closure.notes}</div>
          )}
          <div style={{ display: 'flex', gap: 10, alignItems: 'baseline', marginTop: 6, flexWrap: 'wrap' }}>
            <strong style={{ fontSize: 16, color: 'var(--text-white)' }}>
              Ventas: ${(closure.netSalesUsd ?? closure.totalSalesUsd ?? 0).toFixed(2)}
            </strong>
            <span style={{ fontSize: 13, fontWeight: 800, color: 'var(--green-text)' }}>
              • Propinas: ${(closure.totalTipsUsd || 0).toFixed(2)}
            </span>
            <span style={{ fontSize: 13, fontWeight: 800, color: 'var(--amber-text)' }}>
              • Total: ${(closure.totalSalesUsd || 0).toFixed(2)} ({(closure.totalSalesBs || 0).toFixed(2)} Bs)
            </span>
            <span style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
              Efec: ${(closure.totalUsdCash || 0).toFixed(2)} • PM: {(closure.totalPagoMovilBs || 0).toFixed(0)} Bs •
              PV: {(closure.totalPuntoVentaBs || 0).toFixed(0)} Bs
              {(closure.totalTransferBs || 0) > 0 ? ` • Transf: ${(closure.totalTransferBs || 0).toFixed(0)} Bs` : ''}
              {closure.totalOtherCurrencySummary ? ` • Divisas: ${closure.totalOtherCurrencySummary}` : ''}
            </span>
          </div>
        </div>

        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          {tables.length > 0 && (
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={() => setShowTables((v) => !v)}
            >
              🪑 {showTables ? 'Ocultar mesas' : `Mesa por mesa (${tables.length})`}
            </button>
          )}
          <button type="button" className="btn btn-surface" onClick={onReprint} title="Reimprimir ticket de cierre">
            <Printer size={16} /> Reimprimir
          </button>
          <button type="button" className="btn btn-blue" onClick={onSendToPc} title="Imprimir directo en impresora 15T2U vía PC">
            <Monitor size={16} /> PC 15T2U
          </button>
        </div>
      </div>

      {showTables && tables.length > 0 && (
        <div
          style={{
            borderTop: '1px dashed var(--border-dark)',
            paddingTop: 8,
            display: 'flex',
            flexDirection: 'column',
            gap: 4
          }}
        >
          {tables.map((t, idx) => (
            <div
              key={`${t.orderNumber}-${idx}`}
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                background: 'var(--bg-subtle)',
                border: '1px solid var(--border-dark)',
                borderRadius: 6,
                padding: '5px 8px',
                fontSize: 11.5
              }}
            >
              <span>
                <strong>#{t.orderNumber}</strong> • {t.tableOrDestination} ({t.customerName}) •{' '}
                {formatPaymentMethodLabel(t.paymentMethod, t.paymentCurrency)}
              </span>
              <span style={{ fontWeight: 800, color: t.isPaid ? 'var(--green-text)' : 'var(--amber-text)' }}>
                ${t.totalPaidUsd.toFixed(2)} ({t.totalPaidBs.toFixed(0)} Bs)
              </span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
