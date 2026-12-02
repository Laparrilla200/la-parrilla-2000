import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { AlertTriangle, Edit3, Eye, EyeOff, Home, Minus, Package, Plus, Search, ShoppingCart, Trash2, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { isUserAdmin, type SupplyDoc } from '../types/models';

export const InventoryPage: React.FC = () => {
  const {
    loggedUser,
    simulateStaff,
    supplies,
    criticalSupplies,
    restockRecommendations,
    config,
    restockSupply,
    adjustSupplyStock,
    setSupplyOutOfStock,
    saveSupply,
    deleteSupply,
    setCurrentScreen,
    isHeaderCollapsed,
    setHeaderCollapsed,
    isCleanViewMode,
    toggleCleanViewMode
  } = useApp();

  const canManageInventory =
    (isUserAdmin(loggedUser) && !simulateStaff) ||
    Boolean(loggedUser?.canUseInventoryPc) ||
    Boolean(loggedUser?.canUseInventoryApp);

  const [tab, setTab] = useState<'ALL' | 'RESTOCK'>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [supplyToRestock, setSupplyToRestock] = useState<SupplyDoc | null>(null);
  const [editingSupply, setEditingSupply] = useState<SupplyDoc | 'NEW' | null>(null);
  const [supplyToDelete, setSupplyToDelete] = useState<SupplyDoc | null>(null);
  const containerRef = useRef<HTMLDivElement | null>(null);
  const lastScrollTopRef = useRef(0);

  useEffect(() => {
    return () => {
      setHeaderCollapsed(false);
    };
  }, [setHeaderCollapsed]);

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

        if (currentTop <= 16) {
          setHeaderCollapsed(false);
          lastScrollTopRef.current = currentTop;
          return;
        }
        if (delta > 18 && currentTop > 44) {
          setHeaderCollapsed(true);
          lastScrollTopRef.current = currentTop;
        } else if (delta < -16) {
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
  }, [setHeaderCollapsed]);

  const handleExpandHeader = useCallback(() => {
    setHeaderCollapsed(false);
    if (isCleanViewMode) toggleCleanViewMode();
    const scrollEl = containerRef.current?.closest('.main-container') as HTMLElement | null;
    scrollEl?.scrollTo({ top: 0, behavior: 'smooth' });
  }, [isCleanViewMode, setHeaderCollapsed, toggleCleanViewMode]);

  const filteredSupplies = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return supplies;
    return supplies.filter(
      (s) => s.name.toLowerCase().includes(q) || s.unit.toLowerCase().includes(q)
    );
  }, [supplies, searchQuery]);

  const totalBudgetUsd = restockRecommendations.reduce((s, r) => s + r.estimatedCostUsd, 0);
  const totalBudgetBs = restockRecommendations.reduce((s, r) => s + r.estimatedCostBs, 0);

  return (
    <div ref={containerRef} style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div
        style={{
          display: 'flex',
          flexDirection: 'column',
          gap: 12,
          maxHeight: isHeaderCollapsed ? 0 : 760,
          opacity: isHeaderCollapsed ? 0 : 1,
          overflow: 'hidden',
          marginBottom: isHeaderCollapsed ? -12 : 0,
          pointerEvents: isHeaderCollapsed ? 'none' : 'auto',
          transition: 'max-height 0.24s cubic-bezier(0.4, 0, 0.2, 1), opacity 0.18s ease, margin-bottom 0.24s ease'
        }}
        aria-hidden={isHeaderCollapsed}
      >
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <Package size={24} color="#e53935" />
          <div>
            <h2 style={{ margin: 0, fontSize: 19, fontWeight: 900 }}>Inventario e Insumos</h2>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Descuento automático en cada plato y extra vendido • Edición directa desde la Web</div>
          </div>
        </div>
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-surface"
            onClick={() => setCurrentScreen('HOUSE_CONSUMPTION')}
            title="Descontar consumo de jefes, familiares e insumos de trabajadores en control aparte"
          >
            <Home size={15} color="var(--amber-text)" /> Consumo Casa / Personal
          </button>
          {canManageInventory && (
            <button type="button" className="btn btn-primary" onClick={() => setEditingSupply('NEW')}>
              <Plus size={16} /> Nuevo Insumo
            </button>
          )}
        </div>
      </div>

      {/* KPIs */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: 10 }}>
        <div className="card">
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Total Insumos</div>
          <div style={{ fontSize: 24, fontWeight: 900 }}>{supplies.length}</div>
        </div>
        <div
          className="card"
          style={{
            borderColor: criticalSupplies.length > 0 ? '#d32f2f' : undefined,
            background: criticalSupplies.length > 0 ? 'var(--excl-bg)' : undefined
          }}
        >
          <div style={{ fontSize: 12, color: criticalSupplies.length > 0 ? 'var(--red-text)' : 'var(--text-muted)' }}>En Punto Crítico</div>
          <div style={{ fontSize: 24, fontWeight: 900, color: criticalSupplies.length > 0 ? 'var(--red-text)' : 'var(--green-text)' }}>
            {criticalSupplies.length}
          </div>
        </div>
        <div className="card">
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Presupuesto Reabastecimiento</div>
          <div style={{ fontSize: 22, fontWeight: 900, color: 'var(--amber-text)' }}>
            ${totalBudgetUsd.toFixed(2)} <span style={{ fontSize: 13 }}>({totalBudgetBs.toFixed(0)} Bs)</span>
          </div>
        </div>
      </div>

      {criticalSupplies.length > 0 && (
        <div
          className="card"
          style={{ background: 'var(--excl-bg)', borderColor: '#e53935', display: 'flex', alignItems: 'center', gap: 12 }}
        >
          <AlertTriangle size={24} color="#ef4444" />
          <div>
            <div style={{ fontWeight: 800, fontSize: 14 }}>¡Alerta de Reabastecimiento Crítico!</div>
            <div style={{ fontSize: 12.5, color: 'var(--excl-text)' }}>
              {criticalSupplies.length} insumo(s) han llegado a su punto mínimo. Revisa las sugerencias de compra.
            </div>
          </div>
        </div>
      )}

      </div>

      <div className="kds-sticky-bar">
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between' }}>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center' }}>
            <button type="button" className={`chip ${tab === 'ALL' ? 'active' : ''}`} onClick={() => setTab('ALL')}>
              Todos los Insumos ({supplies.length})
            </button>
            <button type="button" className={`chip ${tab === 'RESTOCK' ? 'active' : ''}`} onClick={() => setTab('RESTOCK')}>
              <ShoppingCart size={13} /> Sugerencias de Compra ({restockRecommendations.length})
            </button>
          </div>

          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center' }}>
            {tab === 'ALL' && (
              <div style={{ position: 'relative', minWidth: 200, flex: '0 1 260px' }}>
                <Search size={14} style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: '#9ca3af', pointerEvents: 'none' }} />
                <input
                  className="input"
                  style={{ paddingLeft: 30, minHeight: 36 }}
                  placeholder="Buscar insumo..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                />
              </div>
            )}
            {isHeaderCollapsed && canManageInventory && (
              <button type="button" className="btn btn-sm btn-primary" onClick={() => setEditingSupply('NEW')}>
                <Plus size={14} /> Nuevo
              </button>
            )}
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={() => {
                if (isHeaderCollapsed || isCleanViewMode) {
                  handleExpandHeader();
                } else {
                  setHeaderCollapsed(true);
                }
              }}
              style={{
                borderColor: isHeaderCollapsed || isCleanViewMode ? '#2dd4bf' : undefined,
                color: isHeaderCollapsed || isCleanViewMode ? '#5eead4' : undefined
              }}
              title={isHeaderCollapsed || isCleanViewMode ? 'Mostrar barra superior y resumen' : 'Ocultar encabezado para ver más insumos'}
            >
              {isHeaderCollapsed || isCleanViewMode ? <Eye size={14} /> : <EyeOff size={14} />}
              {isHeaderCollapsed || isCleanViewMode ? 'Mostrar Barra' : 'Ocultar'}
            </button>
          </div>
        </div>
      </div>

      {tab === 'ALL' ? (
        <div className="grid-cards">
          {filteredSupplies.map((sup) => {
            const isOut = Boolean(sup.outOfStock) || sup.currentStock <= 0;
            const isCrit = isOut || sup.currentStock <= sup.minStockThreshold;
            const pct = sup.minStockThreshold > 0 ? Math.min(100, Math.max(0, (sup.currentStock / (sup.minStockThreshold * 2)) * 100)) : 100;
            return (
              <div key={sup.id} className="card" style={{ borderColor: isCrit ? '#d32f2f' : undefined }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                  <div>
                    <div style={{ fontWeight: 800, fontSize: 15 }}>
                      {sup.name}{' '}
                      {isOut ? (
                        <span
                          className="badge-pill"
                          style={{ background: '#7f1d1d', border: '1px solid #ef4444', color: '#fecaca', marginLeft: 6 }}
                        >
                          SIN EXISTENCIA
                        </span>
                      ) : isCrit ? (
                        <span className="badge-pill" style={{ background: '#d32f2f', color: '#fff', marginLeft: 6 }}>
                          CRÍTICO
                        </span>
                      ) : null}
                    </div>
                    <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 2 }}>
                      Mínimo: {sup.minStockThreshold} {sup.unit} • Costo: ${sup.costUsd.toFixed(2)}/{sup.unit}
                    </div>
                  </div>
                  <div style={{ textAlign: 'right', fontWeight: 900, fontSize: 17, color: isCrit ? 'var(--red-text)' : 'var(--text-white)' }}>
                    {sup.currentStock.toFixed(2)} {sup.unit}
                  </div>
                </div>

                <div style={{ height: 6, background: 'var(--bg-variant)', borderRadius: 4, overflow: 'hidden', margin: '10px 0' }}>
                  <div style={{ width: `${pct}%`, height: '100%', background: isCrit ? '#d32f2f' : '#43a047' }} />
                </div>

                <div style={{ display: 'flex', gap: 6, justifyContent: 'flex-end', flexWrap: 'wrap' }}>
                  {canManageInventory && (
                    <>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        onClick={() => void setSupplyOutOfStock(sup.id, !sup.outOfStock)}
                        style={{
                          background: sup.outOfStock ? '#14532d' : '#3f1d1d',
                          borderColor: sup.outOfStock ? '#22c55e' : '#ef4444',
                          color: '#fff'
                        }}
                        title="Activar o desactivar disponibilidad inmediata en el menú POS"
                      >
                        {sup.outOfStock ? '✓ Disponible' : '⛔ Agotado'}
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        onClick={() => adjustSupplyStock(sup.id, -1, sup.currentStock)}
                        title="Descontar 1 unidad rápidamente"
                      >
                        <Minus size={13} /> 1
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        onClick={() => adjustSupplyStock(sup.id, 1, sup.currentStock)}
                        title="Sumar 1 unidad rápidamente"
                      >
                        <Plus size={13} /> 1
                      </button>
                    </>
                  )}
                  <button type="button" className="btn btn-sm btn-primary" onClick={() => setSupplyToRestock(sup)}>
                    <Plus size={14} /> Reponer
                  </button>
                  {canManageInventory && (
                    <>
                      <button type="button" className="btn btn-sm btn-surface" onClick={() => setEditingSupply(sup)}>
                        <Edit3 size={14} /> Editar
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-danger-outline"
                        onClick={() => setSupplyToDelete(sup)}
                        title="Eliminar insumo"
                      >
                        <Trash2 size={13} />
                      </button>
                    </>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      ) : restockRecommendations.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: 36, color: 'var(--green-text)', fontWeight: 700 }}>
          ¡Excelente! Todos los insumos tienen stock saludable.
        </div>
      ) : (
        <div className="grid-cards">
          {restockRecommendations.map((item) => (
            <div key={item.supply.id} className="card" style={{ borderColor: '#f59e0b' }}>
              <div style={{ fontWeight: 800, fontSize: 15.5 }}>{item.supply.name}</div>
              <div style={{ fontSize: 12.5, color: 'var(--red-text)', marginTop: 4 }}>
                Stock actual: {item.supply.currentStock.toFixed(2)} {item.supply.unit} (Faltan {item.shortageAmount.toFixed(1)} {item.supply.unit})
              </div>
              <div style={{ fontSize: 13.5, fontWeight: 800, color: 'var(--amber-text)', margin: '8px 0' }}>
                Comprar +{item.toBuyAmount} {item.supply.unit} • Est: ${item.estimatedCostUsd.toFixed(2)} ({item.estimatedCostBs.toFixed(0)} Bs)
              </div>
              <div style={{ display: 'flex', gap: 8 }}>
                <button
                  type="button"
                  className="btn btn-sm btn-primary"
                  style={{ flex: 1 }}
                  onClick={() => restockSupply(item.supply.id, item.toBuyAmount)}
                >
                  Registrar Compra (+{item.toBuyAmount} {item.supply.unit})
                </button>
                <button type="button" className="btn btn-sm btn-surface" onClick={() => setSupplyToRestock(item.supply)}>
                  Otra Cant.
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Modal Reponer Stock */}
      {supplyToRestock && (
        <RestockModal
          supply={supplyToRestock}
          exchangeRate={config.exchangeRateUsdToBs || 65}
          onClose={() => setSupplyToRestock(null)}
          onConfirm={async (amount) => {
            await restockSupply(supplyToRestock.id, amount);
            setSupplyToRestock(null);
          }}
        />
      )}

      {/* Modal Crear / Editar Insumo */}
      {editingSupply && (
        <EditSupplyModal
          initial={editingSupply === 'NEW' ? null : editingSupply}
          onClose={() => setEditingSupply(null)}
          onSave={async (sup) => {
            await saveSupply(sup);
            setEditingSupply(null);
          }}
          onDelete={
            editingSupply !== 'NEW'
              ? async () => {
                  await deleteSupply(editingSupply.id);
                  setEditingSupply(null);
                }
              : undefined
          }
        />
      )}

      {/* Modal Confirmación Eliminar Insumo */}
      {supplyToDelete && (
        <div className="modal-backdrop" onClick={() => setSupplyToDelete(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0, color: '#ef4444' }}>¿Eliminar Insumo?</h3>
            <p style={{ color: 'var(--text-soft)', fontSize: 13.5 }}>
              Se eliminará <strong>{supplyToDelete.name}</strong> del inventario en la nube.
            </p>
            <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end', marginTop: 16 }}>
              <button type="button" className="btn btn-outline" onClick={() => setSupplyToDelete(null)}>Cancelar</button>
              <button
                type="button"
                className="btn btn-primary"
                onClick={async () => {
                  const id = supplyToDelete.id;
                  setSupplyToDelete(null);
                  await deleteSupply(id);
                }}
              >
                <Trash2 size={15} /> Sí, Eliminar
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

const RestockModal: React.FC<{
  supply: SupplyDoc;
  exchangeRate: number;
  onClose: () => void;
  onConfirm: (amount: number) => Promise<void>;
}> = ({ supply, exchangeRate, onClose, onConfirm }) => {
  const [val, setVal] = useState(String(supply.recommendedRestock || 10));
  const amount = parseFloat(val) || 0;
  const costUsd = amount * supply.costUsd;

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
          <h3 style={{ margin: 0 }}>Reabastecer: {supply.name}</h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}><X size={16} /></button>
        </div>
        <p style={{ fontSize: 12.5, color: 'var(--text-muted)', marginTop: 0 }}>
          Stock actual: {supply.currentStock.toFixed(2)} {supply.unit}
        </p>
        <label className="label">Cantidad a ingresar ({supply.unit})</label>
        <input className="input" type="number" step="0.1" value={val} onChange={(e) => setVal(e.target.value)} />
        <div style={{ margin: '10px 0 16px', color: 'var(--amber-text)', fontWeight: 800, fontSize: 13 }}>
          Costo estimado: ${costUsd.toFixed(2)} USD • {(costUsd * exchangeRate).toFixed(2)} Bs
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <button type="button" className="btn btn-outline" style={{ flex: 1 }} onClick={onClose}>Cancelar</button>
          <button
            type="button"
            className="btn btn-primary"
            style={{ flex: 1 }}
            disabled={amount <= 0}
            onClick={() => onConfirm(amount)}
          >
            Registrar Ingreso
          </button>
        </div>
      </div>
    </div>
  );
};

const EditSupplyModal: React.FC<{
  initial: SupplyDoc | null;
  onClose: () => void;
  onSave: (sup: SupplyDoc) => Promise<void>;
  onDelete?: () => Promise<void>;
}> = ({ initial, onClose, onSave, onDelete }) => {
  const [name, setName] = useState(initial?.name || '');
  const [stock, setStock] = useState(String(initial?.currentStock ?? 10));
  const [threshold, setThreshold] = useState(String(initial?.minStockThreshold ?? 5));
  const [cost, setCost] = useState(String(initial?.costUsd ?? 2));
  const [rec, setRec] = useState(String(initial?.recommendedRestock ?? 10));
  const [unit, setUnit] = useState(initial?.unit || 'kg');
  const [outOfStock, setOutOfStock] = useState(Boolean(initial?.outOfStock));

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 style={{ margin: 0 }}>{initial ? 'Editar Insumo' : 'Nuevo Insumo'}</h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}><X size={16} /></button>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div>
            <label className="label">Nombre del Insumo</label>
            <input className="input" value={name} onChange={(e) => setName(e.target.value)} />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
            <div>
              <label className="label">Stock Actual</label>
              <input className="input" type="number" step="0.1" value={stock} onChange={(e) => setStock(e.target.value)} />
            </div>
            <div>
              <label className="label">Punto Crítico</label>
              <input className="input" type="number" step="0.1" value={threshold} onChange={(e) => setThreshold(e.target.value)} />
            </div>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
            <div>
              <label className="label">Costo USD ($)</label>
              <input className="input" type="number" step="0.01" value={cost} onChange={(e) => setCost(e.target.value)} />
            </div>
            <div>
              <label className="label">Compra Sugerida</label>
              <input className="input" type="number" step="0.1" value={rec} onChange={(e) => setRec(e.target.value)} />
            </div>
          </div>
          <div>
            <label className="label">Unidad de Medida</label>
            <div style={{ display: 'flex', gap: 6 }}>
              {['kg', 'g', 'ud', 'lt', 'porc'].map((u) => (
                <button key={u} type="button" className={`chip ${unit === u ? 'active' : ''}`} onClick={() => setUnit(u)}>
                  {u}
                </button>
              ))}
            </div>
          </div>
          <label style={{ display: 'flex', alignItems: 'center', gap: 8, cursor: 'pointer', fontSize: 13, fontWeight: 700, color: 'var(--red-text)' }}>
            <input
              type="checkbox"
              checked={outOfStock}
              onChange={(e) => setOutOfStock(e.target.checked)}
              style={{ width: 17, height: 17 }}
            />
            Marcar Sin Existencia (oculta automáticamente platos dependientes en POS)
          </label>
        </div>

        <div style={{ display: 'flex', gap: 8, marginTop: 18 }}>
          {onDelete && (
            <button type="button" className="btn btn-danger-outline" onClick={onDelete}>
              <Trash2 size={15} />
            </button>
          )}
          <button type="button" className="btn btn-outline" style={{ flex: 1 }} onClick={onClose}>Cancelar</button>
          <button
            type="button"
            className="btn btn-primary"
            style={{ flex: 1 }}
            disabled={!name.trim()}
            onClick={() =>
              onSave({
                id: initial?.id || '',
                name: name.trim(),
                currentStock: Math.max(0, parseFloat(stock) || 0),
                minStockThreshold: parseFloat(threshold) || 5,
                unit,
                costUsd: parseFloat(cost) || 0,
                recommendedRestock: parseFloat(rec) || 10,
                outOfStock
              })
            }
          >
            Guardar
          </button>
        </div>
      </div>
    </div>
  );
};
