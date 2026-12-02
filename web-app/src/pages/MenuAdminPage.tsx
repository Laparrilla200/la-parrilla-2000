import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { BookOpen, Edit3, Eye, EyeOff, Plus, Search, Trash2, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import {
  isUserAdmin,
  parseExtras,
  parseFlavorOptions,
  parseIngredients,
  type IngredientRequirement,
  type MenuItemDoc,
  type MenuItemExtra,
  type MenuItemFlavorOption,
  type SupplyDoc
} from '../types/models';

const CATEGORIES = ['Todas', 'Parrillas', 'Pizzas', 'Hamburguesas & Pepitos', 'Combos', 'Entradas & Guarniciones', 'Bebidas'];

export const MenuAdminPage: React.FC = () => {
  const {
    loggedUser,
    simulateStaff,
    menuItems,
    supplies,
    config,
    saveMenuItem,
    deleteMenuItem,
    isHeaderCollapsed,
    setHeaderCollapsed,
    isCleanViewMode,
    toggleCleanViewMode
  } = useApp();
  const canEdit = (isUserAdmin(loggedUser) && !simulateStaff) || Boolean(loggedUser?.canUseMenuApp);

  const [category, setCategory] = useState('Todas');
  const [searchQuery, setSearchQuery] = useState('');
  const [togglingId, setTogglingId] = useState<string | null>(null);
  const [editingDish, setEditingDish] = useState<MenuItemDoc | 'NEW' | null>(null);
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

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return menuItems.filter((m) => {
      const matchCat = category === 'Todas' || m.category.toLowerCase() === category.toLowerCase();
      if (!matchCat) return false;
      if (!q) return true;
      return (
        m.name.toLowerCase().includes(q) ||
        (m.description || '').toLowerCase().includes(q) ||
        m.category.toLowerCase().includes(q)
      );
    });
  }, [menuItems, category, searchQuery]);

  const handleToggleAvailable = async (dish: MenuItemDoc) => {
    if (!canEdit || togglingId === dish.id) return;
    setTogglingId(dish.id);
    try {
      await saveMenuItem({
        ...dish,
        isAvailable: dish.isAvailable === false
      });
    } finally {
      setTogglingId(null);
    }
  };

  return (
    <div ref={containerRef} style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div
        style={{
          maxHeight: isHeaderCollapsed ? 0 : 260,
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
            <BookOpen size={24} color="#e53935" />
            <div>
              <h2 style={{ margin: 0, fontSize: 19, fontWeight: 900 }}>Menú, Extras y Recetas</h2>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Configura platos, precios, extras opcionales y los insumos a descontar automáticamente
              </div>
            </div>
          </div>
          {canEdit && (
            <button type="button" className="btn btn-primary" onClick={() => setEditingDish('NEW')}>
              <Plus size={16} /> Nuevo Plato
            </button>
          )}
        </div>
      </div>

      <div className="kds-sticky-bar">
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between' }}>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            {CATEGORIES.map((c) => (
              <button key={c} type="button" className={`chip ${category === c ? 'active' : ''}`} onClick={() => setCategory(c)}>
                {c}
              </button>
            ))}
          </div>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center' }}>
            <div style={{ position: 'relative', minWidth: 200, flex: '0 1 260px' }}>
              <Search size={15} style={{ position: 'absolute', left: 11, top: '50%', transform: 'translateY(-50%)', pointerEvents: 'none', color: 'var(--text-muted)' }} />
              <input
                className="input"
                style={{ paddingLeft: 34, paddingRight: searchQuery ? 32 : 12, minHeight: 36 }}
                placeholder="Buscar plato, extra o categoría..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
              />
              {searchQuery && (
                <button
                  type="button"
                  onClick={() => setSearchQuery('')}
                  aria-label="Limpiar búsqueda"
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
            {isHeaderCollapsed && canEdit && (
              <button type="button" className="btn btn-sm btn-primary" onClick={() => setEditingDish('NEW')}>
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
              title={isHeaderCollapsed || isCleanViewMode ? 'Mostrar barra superior y título' : 'Ocultar encabezado para ver más platos'}
            >
              {isHeaderCollapsed || isCleanViewMode ? <Eye size={14} /> : <EyeOff size={14} />}
              {isHeaderCollapsed || isCleanViewMode ? 'Mostrar Barra' : 'Ocultar'}
            </button>
          </div>
        </div>
      </div>

      {filtered.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: 28, color: 'var(--text-muted)' }}>
          No se encontraron platos con ese filtro.
        </div>
      ) : (
        <div className="grid-cards">
          {filtered.map((dish) => {
            const ingredients = parseIngredients(dish.ingredientsJson);
            const extras = parseExtras(dish.extrasJson);
            const flavorOptions = parseFlavorOptions(dish.flavorOptionsJson);
            const isAvailable = dish.isAvailable !== false;
            return (
              <div
                key={dish.id}
                className="card"
                style={{
                  display: 'flex',
                  flexDirection: 'column',
                  justifyContent: 'space-between',
                  gap: 10,
                  opacity: isAvailable ? 1 : 0.78
                }}
              >
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                    <span style={{ fontSize: 11, fontWeight: 700, color: 'var(--amber-text)', textTransform: 'uppercase' }}>
                      {dish.category}
                    </span>
                    {canEdit ? (
                      <button
                        type="button"
                        className="btn btn-sm"
                        disabled={togglingId === dish.id}
                        onClick={() => handleToggleAvailable(dish)}
                        title="Cambiar disponibilidad en un toque"
                        style={{
                          background: isAvailable ? '#1b5e20' : '#4b5563',
                          color: '#fff',
                          borderRadius: 999,
                          minHeight: 28,
                          padding: '3px 10px',
                          fontSize: 11
                        }}
                      >
                        {isAvailable ? <Eye size={12} /> : <EyeOff size={12} />}
                        {togglingId === dish.id ? '...' : isAvailable ? 'Disponible' : 'Pausado'}
                      </button>
                    ) : (
                      <span
                        className="badge-pill"
                        style={{ background: isAvailable ? '#1b5e20' : '#4b5563', color: '#fff' }}
                      >
                        {isAvailable ? 'Disponible' : 'Pausado'}
                      </span>
                    )}
                  </div>
                  <h3 style={{ margin: '4px 0', fontSize: 16, fontWeight: 800 }}>{dish.name}</h3>
                  {dish.description && (
                    <p style={{ margin: '0 0 8px', fontSize: 12, color: 'var(--text-muted)' }}>{dish.description}</p>
                  )}

                  <div style={{ fontSize: 17, fontWeight: 900, color: 'var(--text-white)', marginBottom: 8 }}>
                    ${dish.priceUsd.toFixed(2)} USD{' '}
                    <span style={{ fontSize: 12, color: 'var(--amber-text)' }}>
                      ({(dish.priceUsd * (config.exchangeRateUsdToBs || 65)).toFixed(2)} Bs)
                    </span>
                  </div>

                  {ingredients.length > 0 && (
                    <div style={{ background: 'var(--bg-subtle)', border: '1px solid var(--border-dark)', padding: 8, borderRadius: 8, marginBottom: 6 }}>
                      <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--text-muted)', marginBottom: 4 }}>
                        Insumos vinculados ({ingredients.length}):
                      </div>
                      {ingredients.map((ing, i) => (
                        <div key={i} style={{ fontSize: 11.5, color: 'var(--text-soft)' }}>
                          • {ing.supplyName}: {ing.quantityRequired} {ing.unit}
                        </div>
                      ))}
                    </div>
                  )}

                  {extras.length > 0 && (
                    <div style={{ background: 'var(--excl-bg)', border: '1px solid var(--border-dark)', padding: 8, borderRadius: 8, marginBottom: dish.isConfigurableOptions ? 6 : 0 }}>
                      <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--red-text)', marginBottom: 4 }}>
                        Extras disponibles ({extras.length}):
                      </div>
                      {extras.map((ex, i) => (
                        <div key={i} style={{ fontSize: 11.5, color: 'var(--text-soft)', marginBottom: 2 }}>
                          + {ex.name} (<strong>${ex.priceUsd.toFixed(2)}</strong>)
                          {ex.supplyName && ex.quantityRequired ? (
                            <span style={{ color: 'var(--blue-text)', fontSize: 10.5, marginLeft: 6 }}>
                              • Descuenta {ex.quantityRequired} {ex.unit || ''} de {ex.supplyName}
                            </span>
                          ) : null}
                        </div>
                      ))}
                    </div>
                  )}

                  {dish.isConfigurableOptions && (
                    <div style={{ background: 'var(--note-bg)', border: '1px solid rgba(251,191,36,0.35)', padding: 8, borderRadius: 8 }}>
                      <div style={{ fontSize: 11, fontWeight: 800, color: 'var(--amber-text)', marginBottom: 4 }}>
                        Configurable: {dish.requiredOptionUnits || 6} uds exactas • {flavorOptions.length} sabores
                      </div>
                      {flavorOptions.length === 0 ? (
                        <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Sin sabores configurados aún</div>
                      ) : (
                        flavorOptions.map((fl, i) => (
                          <div key={i} style={{ fontSize: 11.5, color: 'var(--text-soft)', marginBottom: 2 }}>
                            • <strong>{fl.name}</strong>
                            {fl.supplyName ? (
                              <span style={{ color: 'var(--amber-text)', fontSize: 10.5, marginLeft: 6 }}>
                                (-{fl.quantityRequired} {fl.unit} de {fl.supplyName} c/u)
                              </span>
                            ) : (
                              <span style={{ color: 'var(--text-muted)', fontSize: 10.5, marginLeft: 6 }}>
                                (sin insumo vinculado)
                              </span>
                            )}
                          </div>
                        ))
                      )}
                    </div>
                  )}
                </div>

                {canEdit && (
                  <div style={{ display: 'flex', gap: 6 }}>
                    <button type="button" className="btn btn-sm btn-surface" style={{ flex: 1 }} onClick={() => setEditingDish(dish)}>
                      <Edit3 size={14} /> Editar Plato, Extras y Receta
                    </button>
                    <button
                      type="button"
                      className="btn btn-sm btn-danger-outline"
                      title="Eliminar plato del menú"
                      onClick={() => {
                        if (window.confirm(`¿Eliminar "${dish.name}" del menú?`)) {
                          void deleteMenuItem(dish.id);
                        }
                      }}
                    >
                      <Trash2 size={14} />
                    </button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      {editingDish && (
        <DishEditorModal
          initial={editingDish === 'NEW' ? null : editingDish}
          supplies={supplies}
          onClose={() => setEditingDish(null)}
          onSave={async (doc) => {
            await saveMenuItem(doc);
            setEditingDish(null);
          }}
          onDelete={
            editingDish !== 'NEW'
              ? async () => {
                  await deleteMenuItem(editingDish.id);
                  setEditingDish(null);
                }
              : undefined
          }
        />
      )}
    </div>
  );
};

const DishEditorModal: React.FC<{
  initial: MenuItemDoc | null;
  supplies: SupplyDoc[];
  onClose: () => void;
  onSave: (dish: MenuItemDoc) => Promise<void>;
  onDelete?: () => Promise<void>;
}> = ({ initial, supplies, onClose, onSave, onDelete }) => {
  const [name, setName] = useState(initial?.name || '');
  const [description, setDescription] = useState(initial?.description || '');
  const [category, setCategory] = useState(initial?.category || 'Parrillas');
  const [priceUsd, setPriceUsd] = useState(String(initial?.priceUsd ?? 10));
  const [isAvailable, setIsAvailable] = useState(initial?.isAvailable !== false);
  const [ingredients, setIngredients] = useState<IngredientRequirement[]>(() =>
    parseIngredients(initial?.ingredientsJson)
  );
  const [extras, setExtras] = useState<MenuItemExtra[]>(() => parseExtras(initial?.extrasJson));
  const [isConfigurableOptions, setIsConfigurableOptions] = useState(Boolean(initial?.isConfigurableOptions));
  const [requiredOptionUnits, setRequiredOptionUnits] = useState(
    String(Math.max(1, Number(initial?.requiredOptionUnits ?? 6) || 6))
  );
  const [flavorOptions, setFlavorOptions] = useState<MenuItemFlavorOption[]>(() =>
    parseFlavorOptions(initial?.flavorOptionsJson)
  );

  const [selectedSupplyId, setSelectedSupplyId] = useState(supplies[0]?.id || '');
  const [supplyQty, setSupplyQty] = useState('0.2');
  const [supplyRemovable, setSupplyRemovable] = useState(true);
  const [extraName, setExtraName] = useState('');
  const [extraPrice, setExtraPrice] = useState('1.50');
  const [extraSupplyId, setExtraSupplyId] = useState('');
  const [extraSupplyQty, setExtraSupplyQty] = useState('0.1');

  const [flavorName, setFlavorName] = useState('');
  const [flavorSupplyId, setFlavorSupplyId] = useState(supplies[0]?.id || '');
  const [flavorSupplyQty, setFlavorSupplyQty] = useState('1');

  const activeSupplyId = selectedSupplyId || supplies[0]?.id || '';

  const addIngredient = () => {
    const sup = supplies.find((s) => s.id === activeSupplyId);
    if (!sup) return;
    setIngredients((prev) => [
      ...prev,
      {
        supplyId: sup.id,
        supplyName: sup.name,
        quantityRequired: parseFloat(supplyQty) || 0.1,
        unit: sup.unit,
        isRemovable: supplyRemovable
      }
    ]);
  };

  const addExtra = () => {
    if (!extraName.trim()) return;
    const sup = extraSupplyId ? supplies.find((s) => s.id === extraSupplyId) : undefined;
    const qtyNum = sup ? Math.max(0.01, parseFloat(extraSupplyQty) || 0.1) : 0;
    setExtras((prev) => [
      ...prev,
      {
        name: extraName.trim(),
        priceUsd: parseFloat(extraPrice) || 1.0,
        supplyId: sup?.id || '',
        supplyName: sup?.name || '',
        quantityRequired: qtyNum,
        unit: sup?.unit || ''
      }
    ]);
    setExtraName('');
    setExtraSupplyId('');
  };

  const addFlavorOption = () => {
    const clean = flavorName.trim();
    if (!clean) return;
    const sup = flavorSupplyId ? supplies.find((s) => s.id === flavorSupplyId) : undefined;
    const qtyNum = Math.max(0.01, parseFloat(flavorSupplyQty) || 1);
    const nextItem: MenuItemFlavorOption = {
      name: clean,
      supplyId: sup?.id || '',
      supplyName: sup?.name || '',
      quantityRequired: qtyNum,
      unit: sup?.unit || 'ud'
    };
    setFlavorOptions((prev) => {
      const idx = prev.findIndex((f) => f.name.toLowerCase() === clean.toLowerCase());
      if (idx >= 0) {
        const copy = [...prev];
        copy[idx] = nextItem;
        return copy;
      }
      return [...prev, nextItem];
    });
    setFlavorName('');
    setFlavorSupplyQty('1');
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" style={{ maxWidth: 720 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 style={{ margin: 0 }}>{initial ? 'Editar Plato del Menú' : 'Crear Nuevo Plato'}</h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}><X size={16} /></button>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: 10, marginBottom: 10 }}>
          <div>
            <label className="label">Nombre del Plato</label>
            <input className="input" value={name} onChange={(e) => setName(e.target.value)} />
          </div>
          <div>
            <label className="label">Precio USD ($)</label>
            <input className="input" type="number" step="0.1" value={priceUsd} onChange={(e) => setPriceUsd(e.target.value)} />
          </div>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr auto', gap: 10, alignItems: 'end', marginBottom: 10 }}>
          <div>
            <label className="label">Categoría</label>
            <select className="select" value={category} onChange={(e) => setCategory(e.target.value)}>
              {CATEGORIES.filter((c) => c !== 'Todas').map((c) => (
                <option key={c} value={c}>{c}</option>
              ))}
            </select>
          </div>
          <label style={{ display: 'flex', alignItems: 'center', gap: 8, paddingBottom: 10, cursor: 'pointer', fontSize: 13 }}>
            <input type="checkbox" checked={isAvailable} onChange={(e) => setIsAvailable(e.target.checked)} />
            Disponible para venta
          </label>
        </div>

        <div style={{ marginBottom: 14 }}>
          <label className="label">Descripción</label>
          <input className="input" value={description} onChange={(e) => setDescription(e.target.value)} />
        </div>

        {/* Sección Insumos */}
        <div className="card" style={{ background: 'var(--bg-subtle)', marginBottom: 12 }}>
          <div style={{ fontWeight: 800, fontSize: 13.5, marginBottom: 8 }}>
            1. Insumos de la Receta (Se descuentan solos al vender)
          </div>
          {ingredients.map((ing, idx) => (
            <div key={idx} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6, fontSize: 13 }}>
              <span>
                • {ing.supplyName}: <strong>{ing.quantityRequired} {ing.unit}</strong>{' '}
                <span style={{ fontSize: 11, color: ing.isRemovable ? 'var(--text-muted)' : 'var(--amber-text)' }}>
                  ({ing.isRemovable ? 'Opcional / Removible' : 'Obligatorio'})
                </span>
              </span>
              <button type="button" className="btn btn-sm btn-danger-outline" onClick={() => setIngredients((p) => p.filter((_, i) => i !== idx))}>
                <Trash2 size={12} />
              </button>
            </div>
          ))}
          {supplies.length > 0 && (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 8 }}>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                <select className="select" style={{ flex: 2, minWidth: 180 }} value={activeSupplyId} onChange={(e) => setSelectedSupplyId(e.target.value)}>
                  {supplies.map((s) => (
                    <option key={s.id} value={s.id}>{s.name} ({s.unit})</option>
                  ))}
                </select>
                <input className="input" style={{ width: 90 }} type="number" step="0.05" value={supplyQty} onChange={(e) => setSupplyQty(e.target.value)} />
                <button type="button" className="btn btn-surface" onClick={addIngredient}>+ Añadir</button>
              </div>
              <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 12, color: 'var(--text-soft)', cursor: 'pointer' }}>
                <input type="checkbox" checked={supplyRemovable} onChange={(e) => setSupplyRemovable(e.target.checked)} />
                El cliente puede pedir el plato SIN este ingrediente
              </label>
            </div>
          )}
        </div>

        {/* Sección Extras con Descuento de Inventario */}
        <div className="card" style={{ background: 'var(--bg-subtle)', marginBottom: 16 }}>
          <div style={{ fontWeight: 800, fontSize: 13.5, marginBottom: 4 }}>
            2. Extras Opcionales (Con descuento automático en inventario)
          </div>
          <div style={{ fontSize: 11.5, color: 'var(--text-muted)', marginBottom: 8 }}>
            Opcionalmente vincula cada extra a un insumo para que al elegirlo también descuente del inventario.
          </div>
          {extras.map((ex, idx) => (
            <div key={idx} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6, fontSize: 13, background: 'var(--bg-surface)', border: '1px solid var(--border-dark)', padding: '6px 8px', borderRadius: 6 }}>
              <div>
                <span>+ {ex.name} (<strong style={{ color: 'var(--green-text)' }}>${ex.priceUsd.toFixed(2)}</strong>)</span>
                {ex.supplyName && ex.quantityRequired ? (
                  <div style={{ fontSize: 11, color: 'var(--blue-text)' }}>
                    ↳ Descuenta: {ex.quantityRequired} {ex.unit || ''} de {ex.supplyName}
                  </div>
                ) : (
                  <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Sin insumo vinculado</div>
                )}
              </div>
              <button type="button" className="btn btn-sm btn-danger-outline" onClick={() => setExtras((p) => p.filter((_, i) => i !== idx))}>
                <Trash2 size={12} />
              </button>
            </div>
          ))}
          <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: 8, marginTop: 8 }}>
            <input className="input" placeholder="Nombre del extra (ej. Queso extra)" value={extraName} onChange={(e) => setExtraName(e.target.value)} />
            <input className="input" type="number" step="0.1" placeholder="Precio $" value={extraPrice} onChange={(e) => setExtraPrice(e.target.value)} />
          </div>
          <div style={{ display: 'flex', gap: 8, marginTop: 8, flexWrap: 'wrap' }}>
            <select
              className="select"
              style={{ flex: 2, minWidth: 180 }}
              value={extraSupplyId}
              onChange={(e) => setExtraSupplyId(e.target.value)}
            >
              <option value="">-- Sin descontar inventario --</option>
              {supplies.map((s) => (
                <option key={s.id} value={s.id}>Descontar: {s.name} ({s.unit})</option>
              ))}
            </select>
            {extraSupplyId && (
              <input
                className="input"
                style={{ width: 95 }}
                type="number"
                step="0.05"
                placeholder="Cant."
                value={extraSupplyQty}
                onChange={(e) => setExtraSupplyQty(e.target.value)}
              />
            )}
            <button type="button" className="btn btn-surface" onClick={addExtra}>+ Extra</button>
          </div>
        </div>

        {/* Sección 3: Configurable por Sabores / Opciones */}
        <div className="card" style={{ background: 'var(--bg-subtle)', marginBottom: 16 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10, marginBottom: isConfigurableOptions ? 10 : 0 }}>
            <div>
              <div style={{ fontWeight: 800, fontSize: 13.5, color: 'var(--amber-text)' }}>
                3. Configurable por Sabores / Opciones (Cantidad fija)
              </div>
              <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                Ej. Ración de tequeños de 6 uds repartida entre Queso, Guayaba, etc. con descuento exacto por sabor.
              </div>
            </div>
            <label style={{ display: 'flex', alignItems: 'center', gap: 6, cursor: 'pointer', fontSize: 12.5, fontWeight: 700, whiteSpace: 'nowrap' }}>
              <input
                type="checkbox"
                checked={isConfigurableOptions}
                onChange={(e) => setIsConfigurableOptions(e.target.checked)}
              />
              Activar
            </label>
          </div>

          {isConfigurableOptions && (
            <>
              <div style={{ marginBottom: 10 }}>
                <label className="label">Cantidad total exacta de unidades por ración (ej. 5, 6, 10, 12)</label>
                <input
                  className="input"
                  type="number"
                  min={1}
                  step={1}
                  value={requiredOptionUnits}
                  onChange={(e) => setRequiredOptionUnits(e.target.value)}
                />
              </div>

              {flavorOptions.map((fl, idx) => (
                <div
                  key={idx}
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    marginBottom: 6,
                    fontSize: 13,
                    background: 'var(--bg-surface)',
                    border: '1px solid var(--border-dark)',
                    padding: '6px 8px',
                    borderRadius: 6
                  }}
                >
                  <div>
                    <div style={{ fontWeight: 700 }}>• {fl.name}</div>
                    <div style={{ fontSize: 11, color: fl.supplyName ? 'var(--amber-text)' : 'var(--text-muted)' }}>
                      {fl.supplyName
                        ? `↳ Descuenta ${fl.quantityRequired} ${fl.unit} de ${fl.supplyName} por unidad elegida`
                        : 'Sin insumo vinculado'}
                    </div>
                  </div>
                  <button
                    type="button"
                    className="btn btn-sm btn-danger-outline"
                    onClick={() => setFlavorOptions((p) => p.filter((_, i) => i !== idx))}
                  >
                    <Trash2 size={12} />
                  </button>
                </div>
              ))}

              <div style={{ display: 'grid', gridTemplateColumns: '1.3fr 1.6fr 0.7fr auto', gap: 8, marginTop: 8, alignItems: 'center' }}>
                <input
                  className="input"
                  placeholder="Sabor (ej. Queso)"
                  value={flavorName}
                  onChange={(e) => setFlavorName(e.target.value)}
                />
                <select
                  className="select"
                  value={flavorSupplyId}
                  onChange={(e) => setFlavorSupplyId(e.target.value)}
                >
                  <option value="">-- Sin insumo --</option>
                  {supplies.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name} ({s.currentStock.toFixed(1)} {s.unit})
                    </option>
                  ))}
                </select>
                <input
                  className="input"
                  type="number"
                  step="0.1"
                  min="0.01"
                  title="Cantidad del insumo que descuenta cada unidad elegida"
                  placeholder="Cant/ud"
                  value={flavorSupplyQty}
                  onChange={(e) => setFlavorSupplyQty(e.target.value)}
                />
                <button type="button" className="btn btn-surface" onClick={addFlavorOption}>
                  + Sabor
                </button>
              </div>
            </>
          )}
        </div>

        <div style={{ display: 'flex', gap: 8 }}>
          {onDelete && (
            <button type="button" className="btn btn-danger-outline" onClick={onDelete}><Trash2 size={15} /> Eliminar</button>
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
                description: description.trim(),
                category,
                priceUsd: parseFloat(priceUsd) || 10,
                isAvailable,
                ingredientsJson: JSON.stringify(ingredients),
                extrasJson: JSON.stringify(extras),
                isConfigurableOptions,
                requiredOptionUnits: Math.max(1, parseInt(requiredOptionUnits, 10) || 6),
                flavorOptionsJson: JSON.stringify(flavorOptions)
              })
            }
          >
            Guardar Plato
          </button>
        </div>
      </div>
    </div>
  );
};
