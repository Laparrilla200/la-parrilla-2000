import React, { useMemo, useState } from 'react';
import {
  Check,
  CheckCircle2,
  Coins,
  Home,
  Minus,
  Monitor,
  Package,
  Plus,
  Printer,
  Search,
  Trash2,
  UserCheck,
  Utensils,
  X
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import {
  getFlavorAvailabilityList,
  getInternalConsumptionRemainingUsd,
  parseExtras,
  parseIngredients,
  parseInternalConsumptionItems,
  parseInternalConsumptionPayments,
  type InternalConsumptionDoc,
  type InternalConsumptionGroup,
  type InternalConsumptionItem,
  type MenuItemDoc,
  type SelectedFlavorOption,
  type SupplyDoc
} from '../types/models';
import { generateInternalConsumptionHtml } from '../utils/thermalPrinter';

type PeriodFilter = 'HOY' | 'SEMANA' | 'MES' | 'TODO';

const GROUP_OPTIONS: { id: InternalConsumptionGroup; label: string; badge: string; color: string }[] = [
  { id: 'JEFES', label: '👔 Jefes / Dueños', badge: 'JEFE', color: '#f59e0b' },
  { id: 'FAMILIARES', label: '🏡 Familiares', badge: 'FAMILIAR', color: '#38bdf8' },
  { id: 'TRABAJADORES', label: '👷 Trabajadores', badge: 'TRABAJADOR', color: '#a78bfa' }
];

const PAYMENT_METHODS = [
  { id: 'DESCUENTO_NOMINA', label: '📋 Descuento Nómina' },
  { id: 'USD_EFECTIVO', label: '💵 Efectivo $' },
  { id: 'PAGO_MOVIL', label: '📱 Pago Móvil' },
  { id: 'TRANSFERENCIA', label: '🏦 Transferencia' }
];

export const HouseConsumptionPage: React.FC = () => {
  const {
    internalConsumptions,
    menuItems,
    supplies,
    systemUsers,
    config,
    paperWidth,
    recordInternalConsumption,
    deleteInternalConsumption,
    recordInternalConsumptionPayment,
    settleEmployeeConsumptions,
    printInternalConsumptionVoucher,
    sendPrintJobToPc,
    showToast
  } = useApp();

  const rate = config.exchangeRateUsdToBs || 65;

  const [period, setPeriod] = useState<PeriodFilter>('MES');
  const [groupFilter, setGroupFilter] = useState<'TODOS' | InternalConsumptionGroup>('TODOS');
  const [historySearch, setHistorySearch] = useState('');

  // Form builder state
  const [consumerGroup, setConsumerGroup] = useState<InternalConsumptionGroup>('JEFES');
  const [consumerName, setConsumerName] = useState('Jefe / Dueño');
  const [notes, setNotes] = useState('');
  const [pickerTab, setPickerTab] = useState<'MENU' | 'SUPPLY'>('MENU');
  const [menuSearch, setMenuSearch] = useState('');
  const [supplySearch, setSupplySearch] = useState('');
  const [draftItems, setDraftItems] = useState<InternalConsumptionItem[]>([]);
  const [customTotalUsdText, setCustomTotalUsdText] = useState('');
  const [saving, setSaving] = useState(false);

  // Menu exclusion modal before adding dish to internal consumption
  const [customizingMenuDish, setCustomizingMenuDish] = useState<MenuItemDoc | null>(null);
  // Supply qty modal / inline selector
  const [selectedSupplyId, setSelectedSupplyId] = useState<string>('');
  const [supplyQtyText, setSupplyQtyText] = useState('1');
  const [deleteTarget, setDeleteTarget] = useState<InternalConsumptionDoc | null>(null);
  const [paymentModalEntry, setPaymentModalEntry] = useState<InternalConsumptionDoc | null>(null);
  const [paymentAmountText, setPaymentAmountText] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('DESCUENTO_NOMINA');
  const [paymentNote, setPaymentNote] = useState('');
  const [settlingKey, setSettlingKey] = useState<string | null>(null);

  const periodStartMs = useMemo(() => {
    const now = new Date();
    if (period === 'TODO') return 0;
    if (period === 'HOY') {
      now.setHours(0, 0, 0, 0);
      return now.getTime();
    }
    if (period === 'SEMANA') {
      now.setDate(now.getDate() - 7);
      return now.getTime();
    }
    now.setDate(now.getDate() - 30);
    return now.getTime();
  }, [period]);

  const periodEntries = useMemo(
    () => internalConsumptions.filter((c) => (c.timestamp || 0) >= periodStartMs),
    [internalConsumptions, periodStartMs]
  );

  const stats = useMemo(() => {
    let jefesUsd = 0;
    let familiaresUsd = 0;
    let trabajadoresUsd = 0;
    let jefesCount = 0;
    let familiaresCount = 0;
    let trabajadoresCount = 0;
    let totalPaidUsd = 0;
    let totalRemainingUsd = 0;
    for (const e of periodEntries) {
      const val = e.totalValueUsd || 0;
      const rem = getInternalConsumptionRemainingUsd(e);
      totalPaidUsd += Math.max(0, val - rem);
      totalRemainingUsd += rem;
      if (e.consumerGroup === 'JEFES') {
        jefesUsd += val;
        jefesCount += 1;
      } else if (e.consumerGroup === 'FAMILIARES') {
        familiaresUsd += val;
        familiaresCount += 1;
      } else {
        trabajadoresUsd += val;
        trabajadoresCount += 1;
      }
    }
    const totalUsd = jefesUsd + familiaresUsd + trabajadoresUsd;
    return {
      jefesUsd,
      familiaresUsd,
      trabajadoresUsd,
      totalUsd,
      totalPaidUsd,
      totalRemainingUsd,
      jefesCount,
      familiaresCount,
      trabajadoresCount
    };
  }, [periodEntries]);

  const employeeSummaries = useMemo(() => {
    const map = new Map<
      string,
      {
        key: string;
        consumerName: string;
        consumerGroup: string;
        count: number;
        totalUsd: number;
        paidUsd: number;
        remainingUsd: number;
        pendingEntries: InternalConsumptionDoc[];
      }
    >();
    for (const e of periodEntries) {
      if (groupFilter !== 'TODOS' && e.consumerGroup !== groupFilter) continue;
      const cleanName = (e.consumerName || 'Sin nombre').trim();
      const key = cleanName.toLowerCase();
      const rem = getInternalConsumptionRemainingUsd(e);
      const val = Math.max(0, Number(e.totalValueUsd || 0));
      const paid = Math.max(0, val - rem);
      const existing = map.get(key);
      if (existing) {
        existing.count += 1;
        existing.totalUsd += val;
        existing.paidUsd += paid;
        existing.remainingUsd += rem;
        if (rem > 0.009) existing.pendingEntries.push(e);
      } else {
        map.set(key, {
          key,
          consumerName: cleanName,
          consumerGroup: e.consumerGroup || 'TRABAJADORES',
          count: 1,
          totalUsd: val,
          paidUsd: paid,
          remainingUsd: rem,
          pendingEntries: rem > 0.009 ? [e] : []
        });
      }
    }
    return Array.from(map.values()).sort((a, b) => b.remainingUsd - a.remainingUsd || b.totalUsd - a.totalUsd);
  }, [periodEntries, groupFilter]);

  const filteredHistory = useMemo(() => {
    const q = historySearch.trim().toLowerCase();
    return periodEntries.filter((e) => {
      if (groupFilter !== 'TODOS' && e.consumerGroup !== groupFilter) return false;
      if (!q) return true;
      return (
        (e.consumerName || '').toLowerCase().includes(q) ||
        (e.itemsSummary || '').toLowerCase().includes(q) ||
        (e.notes || '').toLowerCase().includes(q)
      );
    });
  }, [periodEntries, groupFilter, historySearch]);

  const filteredMenu = useMemo(() => {
    const q = menuSearch.trim().toLowerCase();
    if (!q) return menuItems;
    return menuItems.filter(
      (m) => m.name.toLowerCase().includes(q) || m.category.toLowerCase().includes(q)
    );
  }, [menuItems, menuSearch]);

  const filteredSupplies = useMemo(() => {
    const q = supplySearch.trim().toLowerCase();
    if (!q) return supplies;
    return supplies.filter(
      (s) => s.name.toLowerCase().includes(q) || s.unit.toLowerCase().includes(q)
    );
  }, [supplies, supplySearch]);

  const calculatedTotalUsd = useMemo(
    () => draftItems.reduce((s, it) => s + (it.totalValueUsd || 0), 0),
    [draftItems]
  );

  const effectiveTotalUsd = useMemo(() => {
    if (customTotalUsdText.trim() !== '') {
      const parsed = parseFloat(customTotalUsdText);
      return Number.isFinite(parsed) && parsed >= 0 ? parsed : calculatedTotalUsd;
    }
    return calculatedTotalUsd;
  }, [customTotalUsdText, calculatedTotalUsd]);

  const quickConsumerSuggestions = useMemo(() => {
    if (consumerGroup === 'JEFES') return ['Jefe / Dueño', 'Socia / Gerencia'];
    if (consumerGroup === 'FAMILIARES') return ['Familiares / Casa', 'Hijos / Familia'];
    const staffNames = systemUsers
      .filter((u) => u.isActive !== false)
      .map((u) => u.displayName)
      .slice(0, 5);
    return Array.from(new Set(['Personal Cocina', 'Mesero de Turno', ...staffNames]));
  }, [consumerGroup, systemUsers]);

  const addMenuDishDirect = (
    dish: MenuItemDoc,
    qty = 1,
    excluded: string[] = [],
    extrasIdx: number[] = [],
    selectedFlavors: SelectedFlavorOption[] = [],
    requiredFlavorUnits = 0
  ) => {
    const extrasList = parseExtras(dish.extrasJson);
    const chosenExtras = extrasIdx.map((i) => extrasList[i]).filter(Boolean);
    const extrasPrice = chosenExtras.reduce((s, e) => s + (e.priceUsd || 0), 0);
    const unitVal = dish.priceUsd + extrasPrice;
    const label =
      chosenExtras.length > 0
        ? `${dish.name} (+ ${chosenExtras.map((e) => e.name).join(', ')})`
        : dish.name;

    setDraftItems((prev) => [
      ...prev,
      {
        kind: 'MENU',
        id: dish.id,
        name: label,
        quantity: qty,
        unit: 'plato',
        excludedIngredientNames: excluded,
        selectedExtras: chosenExtras,
        selectedFlavors,
        requiredFlavorUnits: selectedFlavors.length > 0 ? requiredFlavorUnits : 0,
        unitValueUsd: unitVal,
        totalValueUsd: unitVal * qty
      }
    ]);
    showToast(`Agregado a control interno: ${label}`);
  };

  const addSupplyToDraft = () => {
    const sup = supplies.find((s) => s.id === selectedSupplyId) || filteredSupplies[0];
    if (!sup) {
      showToast('Selecciona un insumo del inventario');
      return;
    }
    const qty = parseFloat(supplyQtyText);
    if (!Number.isFinite(qty) || qty <= 0) {
      showToast('Ingresa una cantidad válida mayor a 0');
      return;
    }
    const unitVal = sup.costUsd || 0;
    setDraftItems((prev) => [
      ...prev,
      {
        kind: 'SUPPLY',
        id: sup.id,
        name: sup.name,
        quantity: qty,
        unit: sup.unit || 'ud',
        unitValueUsd: unitVal,
        totalValueUsd: unitVal * qty
      }
    ]);
    setSupplyQtyText('1');
    showToast(`Insumo agregado: ${qty} ${sup.unit} ${sup.name}`);
  };

  const handleSubmit = async () => {
    if (draftItems.length === 0) {
      showToast('Agrega al menos un plato o insumo del inventario');
      return;
    }
    setSaving(true);
    try {
      await recordInternalConsumption({
        consumerGroup,
        consumerName: consumerName.trim() || 'Casa / Personal',
        items: draftItems,
        totalValueUsd: effectiveTotalUsd,
        notes
      });
      setDraftItems([]);
      setCustomTotalUsdText('');
      setNotes('');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* Header */}
      <div
        className="card"
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: 10,
          borderColor: '#f59e0b'
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <Home size={24} color="#ffb300" />
          <div>
            <h2 style={{ margin: 0, fontSize: 19, fontWeight: 900 }}>
              Consumo Casa, Jefes & Personal (Control Aparte)
            </h2>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
              Descuenta mercancía de jefes/familiares e insumos de trabajadores del inventario.{' '}
              <strong style={{ color: 'var(--yellow-text)' }}>No suma en ventas de caja.</strong>
            </div>
          </div>
        </div>

        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
          {(['HOY', 'SEMANA', 'MES', 'TODO'] as PeriodFilter[]).map((p) => (
            <button
              key={p}
              type="button"
              className={`chip ${period === p ? 'active' : ''}`}
              onClick={() => setPeriod(p)}
            >
              {p}
            </button>
          ))}
        </div>
      </div>

      {/* KPIs Control Aparte */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(175px, 1fr))', gap: 10 }}>
        <div className="card" style={{ borderColor: '#f59e0b' }}>
          <div style={{ fontSize: 12, color: 'var(--amber-text)' }}>👔 Jefes / Dueños ({stats.jefesCount})</div>
          <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--text-white)' }}>${stats.jefesUsd.toFixed(2)}</div>
          <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>{(stats.jefesUsd * rate).toFixed(2)} Bs</div>
        </div>
        <div className="card" style={{ borderColor: '#38bdf8' }}>
          <div style={{ fontSize: 12, color: 'var(--blue-text)' }}>🏡 Familiares ({stats.familiaresCount})</div>
          <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--text-white)' }}>${stats.familiaresUsd.toFixed(2)}</div>
          <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>{(stats.familiaresUsd * rate).toFixed(2)} Bs</div>
        </div>
        <div className="card" style={{ borderColor: '#a78bfa' }}>
          <div style={{ fontSize: 12, color: 'var(--blue-text)' }}>👷 Trabajadores ({stats.trabajadoresCount})</div>
          <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--text-white)' }}>${stats.trabajadoresUsd.toFixed(2)}</div>
          <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>{(stats.trabajadoresUsd * rate).toFixed(2)} Bs</div>
        </div>
        <div className="card" style={{ borderColor: '#2e7d32' }}>
          <div style={{ fontSize: 12, color: 'var(--green-text)' }}>✅ Ya Descontado / Abonado</div>
          <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--green-text)' }}>${stats.totalPaidUsd.toFixed(2)}</div>
          <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>{(stats.totalPaidUsd * rate).toFixed(2)} Bs</div>
        </div>
        <div className="card card-crimson">
          <div style={{ fontSize: 12, color: 'var(--red-text)' }}>⏳ Falta por Descontar ({period})</div>
          <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--amber-text)' }}>${stats.totalRemainingUsd.toFixed(2)}</div>
          <div style={{ fontSize: 11.5, color: 'var(--yellow-text)' }}>
            Total consumido: ${stats.totalUsd.toFixed(2)} ({(stats.totalRemainingUsd * rate).toFixed(0)} Bs pend.)
          </div>
        </div>
      </div>

      {/* Formulario de Registro */}
      <div className="pos-layout">
        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          <div style={{ fontWeight: 900, fontSize: 16 }}>
            1. Seleccionar Consumo o Insumo a Descontar
          </div>

          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <button
              type="button"
              className={`chip ${pickerTab === 'MENU' ? 'active' : ''}`}
              onClick={() => setPickerTab('MENU')}
            >
              <Utensils size={14} /> Platos / Comidas del Menú ({menuItems.length})
            </button>
            <button
              type="button"
              className={`chip ${pickerTab === 'SUPPLY' ? 'active' : ''}`}
              onClick={() => setPickerTab('SUPPLY')}
            >
              <Package size={14} /> Insumos Directos del Inventario ({supplies.length})
            </button>
          </div>

          {pickerTab === 'MENU' ? (
            <>
              <div style={{ position: 'relative' }}>
                <Search size={14} style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }} />
                <input
                  className="input"
                  style={{ paddingLeft: 30, paddingRight: menuSearch ? 32 : 12 }}
                  placeholder="Buscar plato o bebida para casa/personal..."
                  value={menuSearch}
                  onChange={(e) => setMenuSearch(e.target.value)}
                />
                {menuSearch && (
                  <button
                    type="button"
                    onClick={() => setMenuSearch('')}
                    aria-label="Limpiar búsqueda de menú"
                    style={{
                      position: 'absolute',
                      right: 8,
                      top: '50%',
                      transform: 'translateY(-50%)',
                      background: 'transparent',
                      border: 'none',
                      color: 'var(--text-muted)',
                      cursor: 'pointer',
                      padding: 4
                    }}
                  >
                    <X size={14} />
                  </button>
                )}
              </div>
              <div className="grid-dishes">
                {filteredMenu.map((dish) => (
                  <div
                    key={dish.id}
                    style={{
                      background: 'var(--bg-surface)',
                      border: '1px solid var(--border-dark)',
                      borderRadius: 10,
                      padding: 10,
                      display: 'flex',
                      flexDirection: 'column',
                      justifyContent: 'space-between',
                      gap: 8
                    }}
                  >
                    <div>
                      <div style={{ fontSize: 10.5, color: 'var(--amber-text)', fontWeight: 800 }}>{dish.category}</div>
                      <div style={{ fontWeight: 800, fontSize: 14 }}>{dish.name}</div>
                      <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Valor ref: ${dish.priceUsd.toFixed(2)}</div>
                    </div>
                    <div style={{ display: 'flex', gap: 6 }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        style={{ flex: 1 }}
                        onClick={() => setCustomizingMenuDish(dish)}
                      >
                        Quitar ing.
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-primary"
                        onClick={() => {
                          if (dish.isConfigurableOptions) {
                            setCustomizingMenuDish(dish);
                          } else {
                            addMenuDishDirect(dish, 1, []);
                          }
                        }}
                      >
                        <Plus size={14} /> {dish.isConfigurableOptions ? 'Sabores' : 'Agregar'}
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
              <div style={{ position: 'relative' }}>
                <Search size={14} style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }} />
                <input
                  className="input"
                  style={{ paddingLeft: 30, paddingRight: supplySearch ? 32 : 12 }}
                  placeholder="Filtrar insumo del inventario (ej. carne, arroz, aceite, refresco)..."
                  value={supplySearch}
                  onChange={(e) => setSupplySearch(e.target.value)}
                />
                {supplySearch && (
                  <button
                    type="button"
                    onClick={() => setSupplySearch('')}
                    aria-label="Limpiar búsqueda de insumos"
                    style={{
                      position: 'absolute',
                      right: 8,
                      top: '50%',
                      transform: 'translateY(-50%)',
                      background: 'transparent',
                      border: 'none',
                      color: 'var(--text-muted)',
                      cursor: 'pointer',
                      padding: 4
                    }}
                  >
                    <X size={14} />
                  </button>
                )}
              </div>

              <div className="card" style={{ background: 'var(--bg-subtle)', padding: 12 }}>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: 8, alignItems: 'end' }}>
                  <div>
                    <label className="label">Insumo de Inventario</label>
                    <select
                      className="select"
                      value={selectedSupplyId || filteredSupplies[0]?.id || ''}
                      onChange={(e) => setSelectedSupplyId(e.target.value)}
                    >
                      {filteredSupplies.map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.name} (Stock: {s.currentStock.toFixed(2)} {s.unit} • ${s.costUsd.toFixed(2)})
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="label">Cantidad a Descontar</label>
                    <input
                      className="input"
                      type="number"
                      step="0.05"
                      min="0.01"
                      value={supplyQtyText}
                      onChange={(e) => setSupplyQtyText(e.target.value)}
                    />
                  </div>
                  <button type="button" className="btn btn-primary" style={{ height: 42 }} onClick={addSupplyToDraft}>
                    <Plus size={16} /> Añadir Insumo
                  </button>
                </div>
              </div>

              <div className="grid-dishes">
                {filteredSupplies.slice(0, 24).map((sup) => (
                  <div
                    key={sup.id}
                    style={{
                      background: 'var(--bg-surface)',
                      border: '1px solid var(--border-dark)',
                      borderRadius: 10,
                      padding: 10,
                      display: 'flex',
                      flexDirection: 'column',
                      justifyContent: 'space-between',
                      gap: 6
                    }}
                  >
                    <div>
                      <div style={{ fontWeight: 800, fontSize: 13.5 }}>{sup.name}</div>
                      <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                        Stock: {sup.currentStock.toFixed(2)} {sup.unit} • Costo: ${sup.costUsd.toFixed(2)}/{sup.unit}
                      </div>
                    </div>
                    <div style={{ display: 'flex', gap: 6 }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        style={{ flex: 1 }}
                        onClick={() => {
                          setSelectedSupplyId(sup.id);
                          setSupplyQtyText('1');
                        }}
                      >
                        Seleccionar
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-primary"
                        onClick={() => {
                          setDraftItems((prev) => [
                            ...prev,
                            {
                              kind: 'SUPPLY',
                              id: sup.id,
                              name: sup.name,
                              quantity: 1,
                              unit: sup.unit || 'ud',
                              unitValueUsd: sup.costUsd || 0,
                              totalValueUsd: sup.costUsd || 0
                            }
                          ]);
                          showToast(`+1 ${sup.unit} ${sup.name}`);
                        }}
                      >
                        <Plus size={14} /> 1 {sup.unit}
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        {/* Columna derecha: resumen y registro */}
        <div className="card card-crimson pos-cart-panel">
          <div style={{ fontWeight: 900, fontSize: 16, marginBottom: 10 }}>
            2. Quién Consume & Confirmar Descuento
          </div>

          <label className="label">Grupo (Control Aparte)</label>
          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 10 }}>
            {GROUP_OPTIONS.map((g) => (
              <button
                key={g.id}
                type="button"
                className={`chip ${consumerGroup === g.id ? 'active' : ''}`}
                onClick={() => {
                  setConsumerGroup(g.id);
                  if (g.id === 'JEFES') setConsumerName('Jefe / Dueño');
                  else if (g.id === 'FAMILIARES') setConsumerName('Familiares');
                  else setConsumerName('Trabajador / Cocina');
                }}
              >
                {g.label}
              </button>
            ))}
          </div>

          <div style={{ marginBottom: 10 }}>
            <label className="label">Nombre de la persona</label>
            <input
              className="input"
              value={consumerName}
              onChange={(e) => setConsumerName(e.target.value)}
              placeholder="Ej. Sr. Carlos, Hijo, Cocinero..."
            />
            <div style={{ display: 'flex', gap: 5, flexWrap: 'wrap', marginTop: 6 }}>
              {quickConsumerSuggestions.map((sug) => (
                <button
                  key={sug}
                  type="button"
                  className={`chip ${consumerName === sug ? 'active' : ''}`}
                  style={{ fontSize: 10.5, padding: '3px 8px' }}
                  onClick={() => setConsumerName(sug)}
                >
                  <UserCheck size={11} /> {sug}
                </button>
              ))}
            </div>
          </div>

          <div className="label">Ítems a Descontar del Stock ({draftItems.length})</div>
          {draftItems.length === 0 ? (
            <div style={{ padding: '18px 10px', textAlign: 'center', color: 'var(--text-muted)', fontSize: 12.5, background: 'var(--bg-subtle)', border: '1px solid var(--border-dark)', borderRadius: 10, marginBottom: 10 }}>
              Selecciona platos del menú o insumos directos del inventario a la izquierda.
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6, maxHeight: 240, overflowY: 'auto', marginBottom: 10 }}>
              {draftItems.map((it, idx) => (
                <div
                  key={`${it.id}-${idx}`}
                  style={{
                    background: 'var(--bg-surface)',
                    borderRadius: 8,
                    padding: 8,
                    border: '1px solid var(--border-dark)',
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    gap: 8
                  }}
                >
                  <div style={{ flex: 1 }}>
                    <div style={{ fontWeight: 800, fontSize: 13 }}>
                      {it.kind === 'SUPPLY' ? '📦' : '🍽️'} {it.quantity}{' '}
                      {it.kind === 'SUPPLY' ? it.unit : 'x'} {it.name}
                      {it.requiredFlavorUnits && (it.selectedFlavors || []).some((f) => f.count > 0)
                        ? ` (${it.requiredFlavorUnits} uds)`
                        : ''}
                    </div>
                    {it.selectedFlavors && it.selectedFlavors.some((f) => f.count > 0) && (
                      <div style={{ fontSize: 11, color: 'var(--amber-text)', fontWeight: 700 }}>
                        {it.selectedFlavors
                          .filter((f) => f.count > 0)
                          .map((f) => `• ${f.count} ${f.name}`)
                          .join(' / ')}
                      </div>
                    )}
                    {it.excludedIngredientNames && it.excludedIngredientNames.length > 0 && (
                      <div style={{ fontSize: 11, color: 'var(--red-text)' }}>
                        SIN (no descuenta): {it.excludedIngredientNames.join(', ')}
                      </div>
                    )}
                    <div style={{ fontSize: 11.5, color: 'var(--amber-text)' }}>
                      Valor estimado: ${it.totalValueUsd.toFixed(2)}
                    </div>
                  </div>
                  <button
                    type="button"
                    className="btn btn-sm btn-danger-outline"
                    onClick={() => setDraftItems((prev) => prev.filter((_, i) => i !== idx))}
                  >
                    <Trash2 size={13} />
                  </button>
                </div>
              ))}
            </div>
          )}

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8, marginBottom: 10 }}>
            <div>
              <label className="label">Valor Ref. Manual ($ USD opcional)</label>
              <input
                className="input"
                type="number"
                step="0.1"
                placeholder={calculatedTotalUsd.toFixed(2)}
                value={customTotalUsdText}
                onChange={(e) => setCustomTotalUsdText(e.target.value)}
              />
            </div>
            <div>
              <label className="label">Equivalente en Bs</label>
              <div className="input" style={{ display: 'flex', alignItems: 'center', color: 'var(--amber-text)', fontWeight: 800 }}>
                {(effectiveTotalUsd * rate).toFixed(2)} Bs
              </div>
            </div>
          </div>

          <div style={{ marginBottom: 12 }}>
            <label className="label">Motivo / Nota (opcional)</label>
            <input
              className="input"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Ej. Almuerzo familia, cena personal, aceite cocina..."
            />
          </div>

          <button
            type="button"
            className="btn btn-primary"
            style={{ width: '100%', height: 46 }}
            disabled={saving || draftItems.length === 0}
            onClick={() => void handleSubmit()}
          >
            <Check size={17} /> Descontar Stock y Registrar (${effectiveTotalUsd.toFixed(2)})
          </button>
        </div>
      </div>

      {/* Resumen por Empleado / Persona (Falta por Descontar) */}
      {employeeSummaries.length > 0 && (
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8, marginBottom: 10 }}>
            <div>
              <h3 style={{ margin: 0, fontSize: 16, fontWeight: 900 }}>
                Resumen por Empleado / Persona ({employeeSummaries.length})
              </h3>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Control acumulado de cuánto ha consumido cada persona, cuánto se le ha descontado y cuánto le falta
              </div>
            </div>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(265px, 1fr))', gap: 10 }}>
            {employeeSummaries.map((emp) => {
              const gMeta = GROUP_OPTIONS.find((g) => g.id === emp.consumerGroup) || GROUP_OPTIONS[2];
              const isSettled = emp.remainingUsd <= 0.009;
              return (
                <div
                  key={emp.key}
                  style={{
                    background: 'var(--bg-surface)',
                    border: `1px solid ${isSettled ? '#2e7d32' : gMeta.color}`,
                    borderRadius: 10,
                    padding: 11,
                    display: 'flex',
                    flexDirection: 'column',
                    gap: 6
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 6 }}>
                    <div style={{ fontWeight: 900, fontSize: 14, color: 'var(--text-white)' }}>
                      {emp.consumerName}
                    </div>
                    <span className="badge-pill" style={{ background: gMeta.color, color: '#000', fontSize: 10 }}>
                      {gMeta.badge} • {emp.count} reg.
                    </span>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, color: 'var(--text-soft)' }}>
                    <span>Consumido: <strong>${emp.totalUsd.toFixed(2)}</strong></span>
                    <span style={{ color: 'var(--green-text)' }}>Descontado: <strong>${emp.paidUsd.toFixed(2)}</strong></span>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 13 }}>
                    <span style={{ fontWeight: 800, color: isSettled ? 'var(--green-text)' : 'var(--amber-text)' }}>
                      {isSettled ? '✅ AL DÍA' : `⏳ Falta: $${emp.remainingUsd.toFixed(2)} (${(emp.remainingUsd * rate).toFixed(0)} Bs)`}
                    </span>
                  </div>
                  {!isSettled && (
                    <button
                      type="button"
                      className="btn btn-sm btn-green"
                      disabled={settlingKey === emp.key}
                      onClick={async () => {
                        setSettlingKey(emp.key);
                        try {
                          await settleEmployeeConsumptions(emp.pendingEntries, 'DESCUENTO_NOMINA', 'Descuento total pendiente');
                        } finally {
                          setSettlingKey(null);
                        }
                      }}
                    >
                      <CheckCircle2 size={14} /> Descontar Todo Pendiente (${emp.remainingUsd.toFixed(2)})
                    </button>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Historial separado */}
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 12 }}>
          <div>
            <h3 style={{ margin: 0, fontSize: 16, fontWeight: 900 }}>
              Historial de Consumo Casa, Jefes & Personal ({filteredHistory.length})
            </h3>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
              Cada factura muestra cuánto fue consumido, descontado/abonado y cuánto falta por pagar
            </div>
          </div>
          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', alignItems: 'center' }}>
            {(['TODOS', 'JEFES', 'FAMILIARES', 'TRABAJADORES'] as const).map((g) => (
              <button
                key={g}
                type="button"
                className={`chip ${groupFilter === g ? 'active' : ''}`}
                onClick={() => setGroupFilter(g)}
              >
                {g}
              </button>
            ))}
          </div>
        </div>

        <div style={{ position: 'relative', marginBottom: 12, maxWidth: 360 }}>
          <Search size={14} style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }} />
          <input
            className="input"
            style={{ paddingLeft: 30, paddingRight: historySearch ? 32 : 12 }}
            placeholder="Buscar por persona, plato, insumo o nota..."
            value={historySearch}
            onChange={(e) => setHistorySearch(e.target.value)}
          />
          {historySearch && (
            <button
              type="button"
              onClick={() => setHistorySearch('')}
              aria-label="Limpiar búsqueda de historial"
              style={{
                position: 'absolute',
                right: 8,
                top: '50%',
                transform: 'translateY(-50%)',
                background: 'transparent',
                border: 'none',
                color: 'var(--text-muted)',
                cursor: 'pointer',
                padding: 4
              }}
            >
              <X size={14} />
            </button>
          )}
        </div>

        {filteredHistory.length === 0 ? (
          <div style={{ textAlign: 'center', padding: 28, color: 'var(--text-muted)', fontSize: 13 }}>
            No hay consumos internos registrados para este período/filtro.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {filteredHistory.map((entry) => {
              const gMeta = GROUP_OPTIONS.find((g) => g.id === entry.consumerGroup) || GROUP_OPTIONS[2];
              const parsedItems = parseInternalConsumptionItems(entry.deductedItemsJson);
              const payments = parseInternalConsumptionPayments(entry.paymentsJson);
              const totalUsd = Math.max(0, Number(entry.totalValueUsd || 0));
              const remainingUsd = getInternalConsumptionRemainingUsd(entry);
              const paidUsd = Math.max(0, Number((totalUsd - remainingUsd).toFixed(2)));
              const isSettled = totalUsd <= 0.009 || remainingUsd <= 0.009;
              return (
                <div
                  key={entry.id}
                  style={{
                    background: 'var(--bg-surface)',
                    border: `1px solid ${isSettled ? '#2e7d32' : `${gMeta.color}88`}`,
                    borderRadius: 10,
                    padding: 12,
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    flexWrap: 'wrap',
                    gap: 10
                  }}
                >
                  <div style={{ flex: 1, minWidth: 240 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                      <span
                        className="badge-pill"
                        style={{ background: gMeta.color, color: '#000', fontWeight: 900 }}
                      >
                        {gMeta.badge}
                      </span>
                      <strong style={{ fontSize: 14.5 }}>{entry.consumerName}</strong>
                      <span
                        className="badge-pill"
                        style={{
                          background: isSettled ? '#1b5e20' : 'var(--note-bg)',
                          color: isSettled ? '#ffffff' : 'var(--amber-text)',
                          border: isSettled ? 'none' : '1px solid #f59e0b'
                        }}
                      >
                        {isSettled ? '✅ SALDADO' : `⏳ FALTA $${remainingUsd.toFixed(2)}`}
                      </span>
                      <span style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                        {new Date(entry.timestamp).toLocaleString('es-VE')}
                      </span>
                    </div>
                    <div style={{ fontSize: 12.5, color: 'var(--text-soft)', marginTop: 4 }}>
                      {entry.itemsSummary ||
                        parsedItems.map((i) => `${i.quantity}${i.unit} ${i.name}`).join(' • ')}
                    </div>
                    {entry.notes && (
                      <div style={{ fontSize: 11.5, color: 'var(--yellow-text)', marginTop: 2 }}>
                        Nota: {entry.notes}
                      </div>
                    )}
                    <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', fontSize: 11.5, marginTop: 4 }}>
                      <span style={{ color: 'var(--text-soft)' }}>Total: <strong>${totalUsd.toFixed(2)}</strong></span>
                      <span style={{ color: 'var(--green-text)' }}>Descontado: <strong>${paidUsd.toFixed(2)}</strong></span>
                      <span style={{ color: isSettled ? 'var(--green-text)' : 'var(--amber-text)', fontWeight: 800 }}>
                        Falta: ${remainingUsd.toFixed(2)} ({(remainingUsd * (entry.exchangeRate || rate)).toFixed(0)} Bs)
                      </span>
                    </div>
                    {payments.length > 0 && (
                      <div style={{ display: 'flex', gap: 5, flexWrap: 'wrap', marginTop: 5 }}>
                        {payments.map((p) => (
                          <span
                            key={p.id}
                            className="badge-pill"
                            style={{ background: 'var(--bg-subtle)', border: '1px solid var(--border-dark)', color: 'var(--green-text)', fontSize: 10.5 }}
                          >
                            -${p.amountUsd.toFixed(2)} ({p.method.replace(/_/g, ' ')})
                          </span>
                        ))}
                      </div>
                    )}
                    <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 3 }}>
                      Registrado por: {entry.recordedBy || 'Administrador'}
                    </div>
                  </div>

                  <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                    <div style={{ textAlign: 'right', marginRight: 4 }}>
                      <div style={{ fontWeight: 900, fontSize: 16, color: isSettled ? 'var(--green-text)' : 'var(--amber-text)' }}>
                        ${(isSettled ? totalUsd : remainingUsd).toFixed(2)}
                      </div>
                      <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                        {isSettled ? 'Saldado' : `${(remainingUsd * (entry.exchangeRate || rate)).toFixed(0)} Bs pend.`}
                      </div>
                    </div>
                    {!isSettled && (
                      <>
                        <button
                          type="button"
                          className="btn btn-sm btn-surface"
                          onClick={() => {
                            setPaymentModalEntry(entry);
                            setPaymentAmountText(remainingUsd.toFixed(2));
                            setPaymentMethod('DESCUENTO_NOMINA');
                            setPaymentNote('');
                          }}
                          title="Registrar descuento o abono parcial a esta factura"
                        >
                          <Coins size={14} color="var(--amber-text)" /> Descontar / Abonar
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-green"
                          onClick={() =>
                            void recordInternalConsumptionPayment(entry, remainingUsd, 'DESCUENTO_NOMINA', 'Saldo completo')
                          }
                          title="Saldar el total pendiente de esta factura"
                        >
                          <CheckCircle2 size={14} /> Saldar (${remainingUsd.toFixed(2)})
                        </button>
                      </>
                    )}
                    <button
                      type="button"
                      className="btn btn-sm btn-blue"
                      onClick={() => {
                        const html = generateInternalConsumptionHtml(entry, config, paperWidth);
                        void sendPrintJobToPc({
                          jobType: 'CONSUMPTION',
                          title: `Consumo ${entry.consumerName}`,
                          html,
                          paperWidth,
                          tableOrDestination: entry.consumerGroup,
                          customerName: entry.consumerName,
                          itemsSummary: entry.itemsSummary,
                          totalUsd: entry.totalValueUsd || 0
                        });
                      }}
                      title="Imprimir directo en SAT 15T2U vía PC"
                    >
                      <Monitor size={14} /> PC 15T2U
                    </button>
                    <button
                      type="button"
                      className="btn btn-sm btn-surface"
                      onClick={() => printInternalConsumptionVoucher(entry)}
                      title="Imprimir comprobante interno"
                    >
                      <Printer size={14} />
                    </button>
                    <button
                      type="button"
                      className="btn btn-sm btn-danger-outline"
                      onClick={() => setDeleteTarget(entry)}
                      title="Eliminar registro"
                    >
                      <Trash2 size={14} />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* Modal Descontar / Abonar a una factura de consumo */}
      {paymentModalEntry && (
        <div className="modal-backdrop" onClick={() => setPaymentModalEntry(null)}>
          <div className="modal-panel" style={{ maxWidth: 480 }} onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
              <h3 style={{ margin: 0 }}>Descontar / Abonar Consumo</h3>
              <button type="button" className="btn btn-surface btn-sm" onClick={() => setPaymentModalEntry(null)}>
                <X size={16} />
              </button>
            </div>
            <div style={{ fontSize: 13, color: 'var(--text-soft)', marginBottom: 10 }}>
              <strong>{paymentModalEntry.consumerName}</strong> • {paymentModalEntry.itemsSummary}
              <div style={{ marginTop: 4, color: 'var(--amber-text)', fontWeight: 800 }}>
                Total: ${paymentModalEntry.totalValueUsd.toFixed(2)} • Falta por pagar:{' '}
                ${getInternalConsumptionRemainingUsd(paymentModalEntry).toFixed(2)}
              </div>
            </div>

            <div style={{ marginBottom: 10 }}>
              <label className="label">Monto a Descontar / Abonar ($ USD)</label>
              <input
                className="input"
                type="number"
                step="0.25"
                min="0.01"
                max={getInternalConsumptionRemainingUsd(paymentModalEntry)}
                value={paymentAmountText}
                onChange={(e) => setPaymentAmountText(e.target.value)}
              />
            </div>

            <div style={{ marginBottom: 10 }}>
              <label className="label">Forma de Descuento / Pago</label>
              <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                {PAYMENT_METHODS.map((pm) => (
                  <button
                    key={pm.id}
                    type="button"
                    className={`chip ${paymentMethod === pm.id ? 'active' : ''}`}
                    onClick={() => setPaymentMethod(pm.id)}
                  >
                    {pm.label}
                  </button>
                ))}
              </div>
            </div>

            <div style={{ marginBottom: 14 }}>
              <label className="label">Nota del abono (opcional)</label>
              <input
                className="input"
                value={paymentNote}
                onChange={(e) => setPaymentNote(e.target.value)}
                placeholder="Ej. Descontado de quincena, abono efectivo..."
              />
            </div>

            <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-outline" onClick={() => setPaymentModalEntry(null)}>
                Cancelar
              </button>
              <button
                type="button"
                className="btn btn-green"
                onClick={async () => {
                  const amt = parseFloat(paymentAmountText) || 0;
                  if (amt <= 0) {
                    showToast('Ingresa un monto mayor a $0');
                    return;
                  }
                  const target = paymentModalEntry;
                  setPaymentModalEntry(null);
                  await recordInternalConsumptionPayment(target, amt, paymentMethod, paymentNote.trim());
                }}
              >
                <Check size={15} /> Registrar Descuento
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Modal para quitar ingredientes / elegir sabores de un plato de consumo interno */}
      {customizingMenuDish && (
        <InternalDishCustomizerModal
          dish={customizingMenuDish}
          supplies={supplies}
          onClose={() => setCustomizingMenuDish(null)}
          onConfirm={(qty, excluded, extrasIdx, chosenFlavors, reqUnits) => {
            addMenuDishDirect(customizingMenuDish, qty, excluded, extrasIdx, chosenFlavors, reqUnits);
            setCustomizingMenuDish(null);
          }}
        />
      )}

      {/* Modal confirmar eliminación con opción de restaurar inventario */}
      {deleteTarget && (
        <div className="modal-backdrop" onClick={() => setDeleteTarget(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>Eliminar Registro de Consumo</h3>
            <p style={{ fontSize: 13.5, color: 'var(--text-soft)' }}>
              Consumo de <strong>{deleteTarget.consumerName}</strong> ($
              {deleteTarget.totalValueUsd.toFixed(2)}): {deleteTarget.itemsSummary}
            </p>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', justifyContent: 'flex-end', marginTop: 14 }}>
              <button type="button" className="btn btn-outline" onClick={() => setDeleteTarget(null)}>
                Cancelar
              </button>
              <button
                type="button"
                className="btn btn-surface"
                onClick={async () => {
                  const target = deleteTarget;
                  setDeleteTarget(null);
                  await deleteInternalConsumption(target, false);
                }}
              >
                Solo Borrar Registro
              </button>
              <button
                type="button"
                className="btn btn-primary"
                onClick={async () => {
                  const target = deleteTarget;
                  setDeleteTarget(null);
                  await deleteInternalConsumption(target, true);
                }}
              >
                <Trash2 size={14} /> Borrar y Devolver Stock
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

const InternalDishCustomizerModal: React.FC<{
  dish: MenuItemDoc;
  supplies: SupplyDoc[];
  onClose: () => void;
  onConfirm: (
    qty: number,
    excluded: string[],
    selectedExtras: number[],
    selectedFlavors: SelectedFlavorOption[],
    requiredFlavorUnits: number
  ) => void;
}> = ({ dish, supplies, onClose, onConfirm }) => {
  const recipe = useMemo(() => parseIngredients(dish.ingredientsJson), [dish]);
  const extras = useMemo(() => parseExtras(dish.extrasJson), [dish]);
  const flavorAvail = useMemo(
    () => (dish.isConfigurableOptions ? getFlavorAvailabilityList(dish, supplies) : []),
    [dish, supplies]
  );
  const availFlavors = useMemo(() => flavorAvail.filter((a) => a.isAvailable), [flavorAvail]);
  const [qty, setQty] = useState(1);
  const [flavorCounts, setFlavorCounts] = useState<Record<string, number>>({});
  const [excluded, setExcluded] = useState<string[]>([]);
  const [selectedExtras, setSelectedExtras] = useState<number[]>([]);

  const isConfigurable = Boolean(dish.isConfigurableOptions);
  const reqUnits = isConfigurable ? Math.max(1, Number(dish.requiredOptionUnits || 6)) : 0;
  const selSum = availFlavors.reduce((s, a) => s + (flavorCounts[a.option.name] || 0), 0);
  const remUnits = Math.max(0, reqUnits - selSum);
  const canConfirm = !isConfigurable || (availFlavors.length > 0 && selSum === reqUnits);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
          <h3 style={{ margin: 0 }}>{dish.name}</h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 12 }}>
          <span style={{ fontWeight: 700, fontSize: 13 }}>Cantidad:</span>
          <button type="button" className="btn btn-sm btn-surface" onClick={() => setQty(Math.max(1, qty - 1))}>
            <Minus size={14} />
          </button>
          <span style={{ fontWeight: 900 }}>{qty}</span>
          <button type="button" className="btn btn-sm btn-surface" onClick={() => setQty(qty + 1)}>
            <Plus size={14} />
          </button>
        </div>

        {isConfigurable && (
          <div style={{ marginBottom: 12 }}>
            <div className="label" style={{ color: selSum === reqUnits ? 'var(--green-text)' : 'var(--amber-text)' }}>
              Elige {reqUnits} unidades: {selSum}/{reqUnits} seleccionadas {remUnits > 0 ? `(Faltan ${remUnits})` : '✓'}
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {availFlavors.map((av) => {
                const cur = flavorCounts[av.option.name] || 0;
                const canPlus = remUnits > 0 && cur * qty < av.maxUnits;
                return (
                  <div
                    key={av.option.name}
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      padding: '6px 10px',
                      borderRadius: 8,
                      background: 'var(--bg-surface)',
                      border: '1px solid var(--border-dark)'
                    }}
                  >
                    <span style={{ fontWeight: 700, fontSize: 13 }}>{av.option.name}</span>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        disabled={cur <= 0}
                        onClick={() => setFlavorCounts((p) => ({ ...p, [av.option.name]: Math.max(0, cur - 1) }))}
                      >
                        <Minus size={13} />
                      </button>
                      <span style={{ fontWeight: 900 }}>{cur}</span>
                      <button
                        type="button"
                        className="btn btn-sm btn-primary"
                        disabled={!canPlus}
                        onClick={() => canPlus && setFlavorCounts((p) => ({ ...p, [av.option.name]: cur + 1 }))}
                      >
                        <Plus size={13} />
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {recipe.length > 0 && (
          <div style={{ marginBottom: 12 }}>
            <div className="label">Toca para quitar ingredientes que NO se usaron (no se descuentan del stock):</div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              {recipe.map((ing) => {
                const isOff = excluded.includes(ing.supplyName);
                return (
                  <button
                    key={ing.supplyId || ing.supplyName}
                    type="button"
                    className={`chip ${isOff ? 'active' : ''}`}
                    onClick={() =>
                      setExcluded((prev) =>
                        isOff ? prev.filter((x) => x !== ing.supplyName) : [...prev, ing.supplyName]
                      )
                    }
                  >
                    {isOff ? `✕ SIN ${ing.supplyName}` : `✓ ${ing.supplyName} (${ing.quantityRequired}${ing.unit})`}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {extras.length > 0 && (
          <div style={{ marginBottom: 12 }}>
            <div className="label">Extras incluidos:</div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              {extras.map((ex, idx) => {
                const active = selectedExtras.includes(idx);
                return (
                  <button
                    key={`${ex.name}-${idx}`}
                    type="button"
                    className={`chip ${active ? 'active' : ''}`}
                    onClick={() =>
                      setSelectedExtras((prev) => (active ? prev.filter((x) => x !== idx) : [...prev, idx]))
                    }
                  >
                    + {ex.name} (${ex.priceUsd.toFixed(2)})
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <button
          type="button"
          className="btn btn-primary"
          disabled={!canConfirm}
          style={{ width: '100%', height: 44 }}
          onClick={() => {
            const chosenFlavors: SelectedFlavorOption[] = availFlavors
              .map((av) => {
                const c = flavorCounts[av.option.name] || 0;
                if (c <= 0) return null;
                return {
                  name: av.option.name,
                  count: c,
                  supplyId: av.option.supplyId,
                  supplyName: av.option.supplyName,
                  quantityRequired: av.option.quantityRequired,
                  unit: av.option.unit
                };
              })
              .filter((x): x is SelectedFlavorOption => Boolean(x));
            onConfirm(qty, excluded, selectedExtras, chosenFlavors, chosenFlavors.length > 0 ? reqUnits : 0);
          }}
        >
          {canConfirm ? 'Agregar al Descuento Interno' : `Faltan ${remUnits} unidad(es)`}
        </button>
      </div>
    </div>
  );
};
