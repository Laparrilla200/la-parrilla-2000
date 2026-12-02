import React, { useMemo, useState } from 'react';
import {
  CheckCircle,
  CreditCard,
  Edit3,
  Eye,
  Flame,
  Minus,
  Monitor,
  Phone,
  Plus,
  Printer,
  Receipt,
  Save,
  Search,
  ShoppingCart,
  SlidersHorizontal,
  Sparkles,
  Trash2,
  UserPlus,
  Users,
  X,
  Zap
} from 'lucide-react';
import { SpecialPrintModal } from '../components/SpecialPrintModal';
import { useApp } from '../context/AppContext';
import { generateKitchenTicketHtml, generateOrderReceiptHtml } from '../utils/thermalPrinter';
import {
  formatPaymentMethodLabel,
  formatSelectedFlavorsLines,
  getEffectiveCustomerVisits,
  getFlavorAvailabilityList,
  isDishAvailableWithSupplies,
  isUserAdmin,
  parseCartItems,
  parseExtras,
  parseIngredients,
  type CartOrderItem,
  type CustomerDebtGroup,
  type CustomerDoc,
  type MenuItemDoc,
  type MenuItemExtra,
  type OrderDoc,
  type PaymentCurrency,
  type PaymentMethod,
  type PaymentSplit,
  type SelectedFlavorOption,
  type SupplyDoc
} from '../types/models';

const CATEGORIES = ['Todas', 'Parrillas', 'Pizzas', 'Hamburguesas & Pepitos', 'Combos', 'Entradas & Guarniciones', 'Bebidas'];
const TABLE_PRESETS = ['Mesa 1', 'Mesa 2', 'Mesa 3', 'Mesa 4', 'Mesa 5', 'Mesa 6', 'Barra', 'Para Llevar', 'Delivery'];

export const PosPage: React.FC = () => {
  const {
    loggedUser,
    simulateStaff,
    menuItems,
    supplies,
    cart,
    config,
    customers,
    customerName,
    setCustomerName,
    customerPhone,
    setCustomerPhone,
    tableOrDestination,
    setTableOrDestination,
    selectRegisteredCustomer,
    saveCustomer,
    deleteCustomer,
    todayUnpaidOrders,
    previousDaysDebtGroups,
    paidOrders,
    paperWidth,
    setPaperWidth,
    addToCart,
    updateCartQuantity,
    updateCartItem,
    clearCart,
    submitFastOrderToKitchen,
    submitOrderAndCheckout,
    markOrderPaid,
    quickPayOrderCash,
    settleCustomerDebtGroup,
    editOpenOrder,
    cancelOrder,
    deleteOrder,
    reprintOrderReceipt,
    printKitchenComanda,
    sendPrintJobToPc,
    showToast
  } = useApp();

  const canBill = useMemo(() => {
    if (!loggedUser) return false;
    if (isUserAdmin(loggedUser) && !simulateStaff) return true;
    return loggedUser.canUseBillingPc ?? loggedUser.canUseBillingApp ?? false;
  }, [loggedUser, simulateStaff]);

  const [accountsTab, setAccountsTab] = useState<'PENDING' | 'ACCUMULATED' | 'PAID'>('PENDING');
  const [selectedCategory, setSelectedCategory] = useState('Todas');
  const [menuSearch, setMenuSearch] = useState('');
  const [orderNote, setOrderNote] = useState('');
  const [customizingDish, setCustomizingDish] = useState<MenuItemDoc | null>(null);
  const [editingCartIndex, setEditingCartIndex] = useState<number | null>(null);
  const [checkoutTargetOrder, setCheckoutTargetOrder] = useState<OrderDoc | 'CART' | null>(null);
  const [editingOpenOrder, setEditingOpenOrder] = useState<OrderDoc | null>(null);
  const [detailOrder, setDetailOrder] = useState<OrderDoc | null>(null);
  const [orderToDelete, setOrderToDelete] = useState<OrderDoc | null>(null);
  const [quickPayConfirmOrder, setQuickPayConfirmOrder] = useState<OrderDoc | null>(null);
  const [quickPayMethod, setQuickPayMethod] = useState<PaymentMethod>('USD_EFECTIVO');
  const [quickPayTipPercent, setQuickPayTipPercent] = useState<number>(0);
  const [quickPayNoTip, setQuickPayNoTip] = useState<boolean>(true);
  const [quickPayRef, setQuickPayRef] = useState<string>('');
  const [showCustomersModal, setShowCustomersModal] = useState(false);
  const [showSpecialPrintModal, setShowSpecialPrintModal] = useState(false);
  const [settlingDebtGroup, setSettlingDebtGroup] = useState<CustomerDebtGroup | null>(null);
  const [settleGroupMethod, setSettleGroupMethod] = useState<PaymentMethod>('USD_EFECTIVO');

  const availableDishes = useMemo(
    () => menuItems.filter((m) => isDishAvailableWithSupplies(m, supplies)),
    [menuItems, supplies]
  );
  const hiddenDishesCount = Math.max(0, menuItems.length - availableDishes.length);

  const filteredDishes = useMemo(() => {
    const q = menuSearch.trim().toLowerCase();
    return availableDishes.filter((m) => {
      const catMatch =
        selectedCategory === 'Todas' || m.category.toLowerCase() === selectedCategory.toLowerCase();
      if (!catMatch) return false;
      if (!q) return true;
      return (
        m.name.toLowerCase().includes(q) ||
        (m.description || '').toLowerCase().includes(q) ||
        m.category.toLowerCase().includes(q)
      );
    });
  }, [availableDishes, selectedCategory, menuSearch]);

  const matchingCustomers = useMemo(() => {
    const nq = customerName.trim().toLowerCase();
    const pq = customerPhone.trim().toLowerCase();
    const hasQuery = (nq.length > 0 && nq !== 'cliente') || pq.length > 0;
    if (!hasQuery) return [];
    return customers
      .filter(
        (c) =>
          (nq.length > 0 && nq !== 'cliente' && c.name.toLowerCase().includes(nq)) ||
          (pq.length > 0 && c.phone.toLowerCase().includes(pq))
      )
      .slice(0, 5);
  }, [customers, customerName, customerPhone]);

  const totalCartUsd = cart.reduce((sum, i) => sum + i.priceUsd * i.quantity, 0);
  const totalCartBs = totalCartUsd * (config.exchangeRateUsdToBs || 65);
  const cartCount = cart.reduce((sum, i) => sum + i.quantity, 0);

  const handleQuickSaveCustomer = async () => {
    const cleanName = customerName.trim();
    const cleanPhone = customerPhone.trim();
    if ((!cleanName || cleanName.toLowerCase() === 'cliente') && !cleanPhone) {
      setShowCustomersModal(true);
      return;
    }
    const now = Date.now();
    await saveCustomer({
      id: '',
      name: cleanName && cleanName.toLowerCase() !== 'cliente' ? cleanName : `Cliente ${cleanPhone}`,
      phone: cleanPhone,
      lastTableOrDestination: tableOrDestination.trim() || 'Mesa 1',
      notes: '',
      totalOrders: 0,
      visitCount: 0,
      totalSpentUsd: 0,
      lastVisitAt: now,
      createdAt: now
    });
  };

  return (
    <div className="grid-pos">
      {/* Columna Izquierda: Cliente/Teléfono/Mesa, Cuentas y Catálogo */}
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        {/* Barra Cliente / Teléfono / Mesa / Impresora */}
        <div className="card">
          <div className="pos-customer-grid">
            <div>
              <label className="label">Cliente</label>
              <input
                className="input"
                value={customerName}
                onChange={(e) => setCustomerName(e.target.value)}
                placeholder="Nombre del cliente"
              />
            </div>
            <div>
              <label className="label">Teléfono del Cliente</label>
              <div style={{ position: 'relative' }}>
                <Phone
                  size={14}
                  style={{ position: 'absolute', left: 11, top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }}
                />
                <input
                  className="input"
                  type="tel"
                  style={{ paddingLeft: 32 }}
                  value={customerPhone}
                  onChange={(e) => setCustomerPhone(e.target.value)}
                  placeholder="Ej. 0414-0000000"
                />
              </div>
            </div>
            <div>
              <label className="label">Mesa / Destino</label>
              <input
                className="input"
                value={tableOrDestination}
                onChange={(e) => setTableOrDestination(e.target.value)}
                placeholder="Mesa 1 / Delivery"
              />
            </div>
            <div style={{ display: 'flex', gap: 6 }}>
              <button
                type="button"
                className="btn btn-surface"
                style={{ height: 44, padding: '0 10px' }}
                onClick={() => void handleQuickSaveCustomer()}
                title="Guardar nombre, teléfono y mesa en el directorio"
              >
                <Save size={15} color="var(--green-text)" />
              </button>
              <button
                type="button"
                className="btn btn-surface"
                style={{ height: 44, whiteSpace: 'nowrap' }}
                onClick={() => setShowCustomersModal(true)}
                title="Buscar, editar o registrar clientes"
              >
                <Users size={15} color="var(--blue-text)" /> Clientes ({customers.length})
              </button>
            </div>
          </div>

          {matchingCustomers.length > 0 && (
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 10, alignItems: 'center' }}>
              <span style={{ fontSize: 11, color: 'var(--blue-text)', fontWeight: 700 }}>Coincidencias:</span>
              {matchingCustomers.map((c) => (
                <button
                  key={c.id}
                  type="button"
                  className="chip"
                  style={{ borderColor: '#38bdf8', color: 'var(--blue-text)' }}
                  onClick={() => selectRegisteredCustomer(c)}
                >
                  👤 {c.name} {c.phone ? `• ${c.phone}` : ''} ({getEffectiveCustomerVisits(c)} vis. •{' '}
                  {c.lastTableOrDestination || 'Mesa'})
                </button>
              ))}
            </div>
          )}

          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 10 }}>
            {TABLE_PRESETS.map((preset) => (
              <button
                key={preset}
                type="button"
                className={`chip ${tableOrDestination.toLowerCase() === preset.toLowerCase() ? 'active' : ''}`}
                onClick={() => setTableOrDestination(preset)}
              >
                {preset}
              </button>
            ))}
          </div>

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
              <Printer size={15} color="var(--text-muted)" />
              <span style={{ fontSize: 12, color: 'var(--text-muted)', fontWeight: 600 }}>Impresora SAT 15T2U:</span>
              <button
                type="button"
                className={`chip ${paperWidth === 58 ? 'active' : ''}`}
                onClick={() => setPaperWidth(58)}
              >
                58mm (48mm útil)
              </button>
              <button
                type="button"
                className={`chip ${paperWidth === 80 ? 'active' : ''}`}
                onClick={() => setPaperWidth(80)}
              >
                80mm (72mm útil)
              </button>
              <button
                type="button"
                className="btn btn-sm"
                style={{ background: '#581c87', color: '#f3e8ff', border: '1px solid #a855f7' }}
                onClick={() => setShowSpecialPrintModal(true)}
                title="Escribir dedicatoria o hacer un dibujo e imprimirlo en la impresora registrada"
              >
                <Sparkles size={14} /> Hoja Especial
              </button>
            </div>
            <div style={{ fontSize: 12.5, fontWeight: 800, color: 'var(--green-text)' }}>
              Tasa del Día: {(config.exchangeRateUsdToBs || 65).toFixed(2)} Bs/$
            </div>
          </div>
        </div>

        {/* Cuentas Abiertas (Hoy / Acumuladas por Cliente / Pagadas) */}
        <div
          className={`card ${
            (accountsTab === 'PENDING' && todayUnpaidOrders.length > 0) ||
            (accountsTab === 'ACCUMULATED' && previousDaysDebtGroups.length > 0)
              ? 'card-crimson'
              : ''
          }`}
        >
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8, marginBottom: 10 }}>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <button
                type="button"
                className={`btn btn-sm ${accountsTab === 'PENDING' ? 'btn-primary' : 'btn-surface'}`}
                onClick={() => setAccountsTab('PENDING')}
              >
                <Receipt size={14} /> ⏳ Por Cobrar Hoy ({todayUnpaidOrders.length})
              </button>
              <button
                type="button"
                className={`btn btn-sm ${accountsTab === 'ACCUMULATED' ? 'btn-orange' : 'btn-surface'}`}
                onClick={() => setAccountsTab('ACCUMULATED')}
              >
                📒 Acumuladas ({previousDaysDebtGroups.length})
              </button>
              <button
                type="button"
                className={`btn btn-sm ${accountsTab === 'PAID' ? 'btn-green' : 'btn-surface'}`}
                onClick={() => setAccountsTab('PAID')}
              >
                <CheckCircle size={14} /> ✅ Pagadas ({paidOrders.length})
              </button>
            </div>
            <span style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
              Cuentas de días pasados se agrupan por cliente en «Acumuladas»
            </span>
          </div>

          {accountsTab === 'PENDING' ? (
            todayUnpaidOrders.length === 0 ? (
              <div style={{ fontSize: 12.5, color: 'var(--text-muted)', padding: '6px 0' }}>
                ✅ Todas las cuentas de hoy están cobradas y al día.
                {previousDaysDebtGroups.length > 0
                  ? ` (${previousDaysDebtGroups.length} cliente(s) con cuentas pendientes de días anteriores en «Acumuladas»)`
                  : ''}
              </div>
            ) : (
              <div style={{ display: 'flex', gap: 10, overflowX: 'auto', paddingBottom: 4 }}>
                {todayUnpaidOrders.map((order) => {
                  const items = parseCartItems(order.itemsJson);
                  const preview = items.map((i) => `${i.quantity}x ${i.dishName}`).join(', ');
                  return (
                    <div
                      key={order.id}
                      style={{
                        minWidth: 280,
                        maxWidth: 320,
                        background: 'var(--bg-surface)',
                        border: '1px solid var(--border-dark)',
                        borderRadius: 10,
                        padding: 10,
                        display: 'flex',
                        flexDirection: 'column',
                        gap: 8
                      }}
                    >
                      <div
                        style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', cursor: 'pointer' }}
                        onClick={() => setDetailOrder(order)}
                        title="Clic para ver el detalle completo de la cuenta"
                      >
                        <div style={{ flex: 1, minWidth: 0 }}>
                          <div style={{ fontWeight: 800, fontSize: 13 }}>
                            #{order.orderNumber} • {order.tableOrDestination}
                          </div>
                          <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                            {order.customerName}
                            {order.customerPhone ? ` • 📞 ${order.customerPhone}` : ''}
                          </div>
                          {preview && (
                            <div
                              style={{
                                fontSize: 11,
                                color: 'var(--text-soft)',
                                marginTop: 3,
                                whiteSpace: 'nowrap',
                                overflow: 'hidden',
                                textOverflow: 'ellipsis'
                              }}
                            >
                              {preview}
                            </div>
                          )}
                        </div>
                        <div style={{ textAlign: 'right', marginLeft: 8 }}>
                          <div style={{ fontWeight: 900, fontSize: 14, color: 'var(--amber-text)' }}>
                            ${order.totalUsd.toFixed(2)}
                          </div>
                          <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>{order.totalBs.toFixed(0)} Bs</div>
                        </div>
                      </div>

                      <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                        <button
                          type="button"
                          className="btn btn-sm btn-surface"
                          onClick={() => setDetailOrder(order)}
                          title="Ver platos e info de la cuenta"
                        >
                          <Eye size={13} />
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-blue"
                          onClick={() => {
                            const html = generateOrderReceiptHtml(order, items, config, paperWidth);
                            void sendPrintJobToPc({
                              jobType: 'RECEIPT',
                              order,
                              title: `Cuenta #${order.orderNumber}`,
                              html,
                              paperWidth
                            });
                          }}
                          title="Imprimir cuenta directo en SAT 15T2U vía PC"
                        >
                          <Monitor size={13} /> PC 15T2U
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-surface"
                          onClick={() => setEditingOpenOrder(order)}
                          title="Editar mesa, cliente, teléfono o platos"
                        >
                          <Edit3 size={13} color="var(--blue-text)" /> Editar
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-green"
                          disabled={!canBill}
                          onClick={() => {
                            setQuickPayMethod('USD_EFECTIVO');
                            setQuickPayTipPercent(0);
                            setQuickPayNoTip(true);
                            setQuickPayRef('');
                            setQuickPayConfirmOrder(order);
                          }}
                        >
                          <Zap size={13} /> PAGADO
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-primary"
                          disabled={!canBill}
                          onClick={() => setCheckoutTargetOrder(order)}
                        >
                          COBRAR
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-danger-outline"
                          onClick={() => setOrderToDelete(order)}
                          title="Eliminar cuenta"
                        >
                          <Trash2 size={13} />
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            )
          ) : accountsTab === 'ACCUMULATED' ? (
            previousDaysDebtGroups.length === 0 ? (
              <div style={{ fontSize: 12.5, color: 'var(--text-muted)', padding: '6px 0' }}>
                ✅ No hay cuentas acumuladas sin cobrar de días anteriores.
              </div>
            ) : (
              <div style={{ display: 'flex', gap: 12, overflowX: 'auto', paddingBottom: 4 }}>
                {previousDaysDebtGroups.map((group) => (
                  <div
                    key={group.groupKey}
                    style={{
                      minWidth: 300,
                      maxWidth: 340,
                      background: 'var(--note-bg)',
                      border: '1px solid #f59e0b',
                      borderRadius: 10,
                      padding: 12,
                      display: 'flex',
                      flexDirection: 'column',
                      gap: 8
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                      <div>
                        <div style={{ fontWeight: 900, fontSize: 14, color: 'var(--yellow-text)' }}>
                          📒 {group.customerName}
                        </div>
                        <div style={{ fontSize: 11.5, color: 'var(--text-soft)' }}>
                          {group.customerPhone ? `📞 ${group.customerPhone} • ` : ''}
                          {group.orders.length} cuenta(s) acumulada(s)
                        </div>
                      </div>
                      <div style={{ textAlign: 'right' }}>
                        <div style={{ fontWeight: 900, fontSize: 16, color: 'var(--amber-text)' }}>
                          ${group.totalDebtUsd.toFixed(2)}
                        </div>
                        <div style={{ fontSize: 11, color: 'var(--yellow-text)' }}>{group.totalDebtBs.toFixed(0)} Bs</div>
                      </div>
                    </div>

                    <div
                      style={{
                        display: 'flex',
                        flexDirection: 'column',
                        gap: 4,
                        maxHeight: 135,
                        overflowY: 'auto',
                        background: 'var(--bg-deep)',
                        border: '1px solid var(--border-dark)',
                        borderRadius: 8,
                        padding: 6
                      }}
                    >
                      {group.orders.map((ord) => (
                        <div
                          key={ord.id}
                          style={{
                            display: 'flex',
                            justifyContent: 'space-between',
                            alignItems: 'center',
                            gap: 6,
                            fontSize: 11.5,
                            borderBottom: '1px dashed var(--border-dark)',
                            paddingBottom: 4
                          }}
                        >
                          <div style={{ cursor: 'pointer', flex: 1 }} onClick={() => setDetailOrder(ord)}>
                            <div style={{ fontWeight: 700, color: 'var(--text-soft)' }}>
                              #{ord.orderNumber} • {ord.tableOrDestination}
                            </div>
                            <div style={{ fontSize: 10.5, color: 'var(--text-muted)' }}>
                              {new Date(ord.timestamp).toLocaleDateString('es-VE', {
                                day: '2-digit',
                                month: '2-digit'
                              })}{' '}
                              • ${ord.totalUsd.toFixed(2)}
                            </div>
                          </div>
                          <div style={{ display: 'flex', gap: 4 }}>
                            <button
                              type="button"
                              className="btn btn-sm btn-surface"
                              onClick={() => setDetailOrder(ord)}
                              title="Ver detalle"
                            >
                              <Eye size={12} />
                            </button>
                            <button
                              type="button"
                              className="btn btn-sm btn-primary"
                              disabled={!canBill}
                              onClick={() => setCheckoutTargetOrder(ord)}
                              title="Cobrar solo esta cuenta"
                            >
                              Cobrar
                            </button>
                            <button
                              type="button"
                              className="btn btn-sm btn-danger-outline"
                              onClick={() => setOrderToDelete(ord)}
                              title="Eliminar cuenta"
                            >
                              <Trash2 size={12} />
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>

                    <button
                      type="button"
                      className="btn btn-green btn-sm"
                      style={{ width: '100%', minHeight: 38 }}
                      disabled={!canBill}
                      onClick={() => {
                        setSettleGroupMethod('USD_EFECTIVO');
                        setSettlingDebtGroup(group);
                      }}
                    >
                      <Zap size={14} /> Liquidar Todo (${group.totalDebtUsd.toFixed(2)})
                    </button>
                  </div>
                ))}
              </div>
            )
          ) : paidOrders.length === 0 ? (
            <div style={{ fontSize: 12.5, color: 'var(--text-muted)', padding: '6px 0' }}>
              Aún no se han registrado cobros en el historial reciente.
            </div>
          ) : (
            <div style={{ display: 'flex', gap: 10, overflowX: 'auto', paddingBottom: 4 }}>
              {paidOrders.map((order) => {
                const items = parseCartItems(order.itemsJson);
                return (
                  <div
                    key={order.id}
                    style={{
                      minWidth: 280,
                      background: 'rgba(46, 125, 50, 0.12)',
                      border: '1px solid #2e7d32',
                      borderRadius: 10,
                      padding: 10,
                      display: 'flex',
                      flexDirection: 'column',
                      gap: 8
                    }}
                  >
                    <div
                      style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', cursor: 'pointer' }}
                      onClick={() => setDetailOrder(order)}
                      title="Clic para ver platos pagados, referencia y teléfono"
                    >
                      <div>
                        <div style={{ fontWeight: 800, fontSize: 13, color: 'var(--green-text)' }}>
                          ✅ #{order.orderNumber} • {order.tableOrDestination}
                        </div>
                        <div style={{ fontSize: 11, color: 'var(--text-soft)' }}>
                          ${(order.totalUsd + (order.tipUsd || 0)).toFixed(2)} ({order.totalBs.toFixed(0)} Bs) •{' '}
                          {formatPaymentMethodLabel(order.paymentMethod, order.paymentCurrency)}
                        </div>
                        {(order.tipUsd || 0) > 0 ? (
                          <div style={{ fontSize: 10.5, color: 'var(--green-text)', fontWeight: 700 }}>
                            💚 Propina: ${(order.tipUsd || 0).toFixed(2)}
                          </div>
                        ) : order.noTip ? (
                          <div style={{ fontSize: 10.5, color: 'var(--text-muted)' }}>Sin propina</div>
                        ) : null}
                        {(order.customerName || order.customerPhone) && (
                          <div style={{ fontSize: 10.5, color: 'var(--text-muted)' }}>
                            {order.customerName}
                            {order.customerPhone ? ` • 📞 ${order.customerPhone}` : ''}
                          </div>
                        )}
                        {order.referenceCode && order.referenceCode !== 'COBRO_RAPIDO' && (
                          <div style={{ fontSize: 10.5, color: 'var(--blue-text)', fontWeight: 700 }}>
                            Ref: {order.referenceCode}
                          </div>
                        )}
                      </div>
                    </div>
                    <div style={{ display: 'flex', gap: 6 }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        onClick={() => setDetailOrder(order)}
                        title="Ver detalle completo de cuenta pagada"
                      >
                        <Eye size={13} /> Detalle
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        style={{ flex: 1 }}
                        onClick={() => reprintOrderReceipt(order)}
                      >
                        <Printer size={13} color="var(--blue-text)" /> Factura
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-blue"
                        onClick={() => {
                          const html = generateOrderReceiptHtml(order, items, config, paperWidth);
                          void sendPrintJobToPc({
                            jobType: 'RECEIPT',
                            order,
                            title: `Factura #${order.orderNumber}`,
                            html,
                            paperWidth
                          });
                        }}
                        title="Imprimir directo en SAT 15T2U vía PC"
                      >
                        <Monitor size={13} /> PC
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-danger-outline"
                        onClick={() => setOrderToDelete(order)}
                        title="Eliminar cuenta"
                      >
                        <Trash2 size={13} />
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Categorías y Buscador del Catálogo (Sticky en la vista al desplazarse) */}
        <div className="pos-sticky-toolbar">
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            {CATEGORIES.map((cat) => (
              <button
                key={cat}
                type="button"
                className={`chip ${selectedCategory === cat ? 'active' : ''}`}
                onClick={() => setSelectedCategory(cat)}
              >
                {cat}
              </button>
            ))}
          </div>
          <div style={{ position: 'relative', minWidth: 220, flex: '0 1 280px' }}>
            <Search size={14} style={{ position: 'absolute', left: 10, top: '50%', transform: 'translateY(-50%)', color: 'var(--text-muted)' }} />
            <input
              className="input"
              data-testid="pos_menu_search_input"
              style={{ paddingLeft: 30, paddingRight: menuSearch ? 32 : 12, paddingTop: 7, paddingBottom: 7, fontSize: 13 }}
              placeholder="Buscar plato del menú por nombre..."
              value={menuSearch}
              onChange={(e) => setMenuSearch(e.target.value)}
            />
            {menuSearch && (
              <button
                type="button"
                data-testid="pos_menu_search_clear_btn"
                onClick={() => setMenuSearch('')}
                aria-label="Limpiar búsqueda de plato"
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
        </div>

        {hiddenDishesCount > 0 && (
          <div
            style={{
              background: 'var(--note-bg)',
              border: '1px solid rgba(245, 158, 11, 0.45)',
              borderRadius: 10,
              padding: '8px 12px',
              fontSize: 12,
              color: 'var(--yellow-text)',
              fontWeight: 600
            }}
          >
            ⚠️ {hiddenDishesCount} plato(s) oculto(s) automáticamente del menú por falta de insumos en stock (se rehabilitan al reponer inventario).
          </div>
        )}

        <div className="grid-cards">
          {filteredDishes.map((dish) => {
            const qtyInCart = cart
              .filter((c) => c.menuItemId === dish.id)
              .reduce((s, c) => s + c.quantity, 0);
            const priceBs = dish.priceUsd * (config.exchangeRateUsdToBs || 65);
            const recipeCount = parseIngredients(dish.ingredientsJson).length;
            const extrasCount = parseExtras(dish.extrasJson).length;
            return (
              <div
                key={dish.id}
                className="card"
                onClick={() => {
                  if (dish.isAvailable !== false) setCustomizingDish(dish);
                }}
                style={{
                  display: 'flex',
                  flexDirection: 'column',
                  justifyContent: 'space-between',
                  opacity: dish.isAvailable === false ? 0.5 : 1,
                  cursor: dish.isAvailable === false ? 'not-allowed' : 'pointer'
                }}
                title={dish.isAvailable === false ? 'Plato pausado' : 'Clic para personalizar insumos y extras'}
              >
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8, alignItems: 'center' }}>
                    <span style={{ fontSize: 11, fontWeight: 700, color: 'var(--amber-text)', textTransform: 'uppercase' }}>
                      {dish.category}
                    </span>
                    {qtyInCart > 0 && (
                      <span className="badge-pill" style={{ background: '#d32f2f', color: '#fff' }}>
                        {qtyInCart} en comanda
                      </span>
                    )}
                  </div>
                  <h3 style={{ margin: '4px 0', fontSize: 15.5, fontWeight: 800 }}>{dish.name}</h3>
                  {dish.description && (
                    <p style={{ margin: '0 0 8px', fontSize: 12, color: 'var(--text-muted)', lineHeight: 1.4 }}>
                      {dish.description}
                    </p>
                  )}
                  {(recipeCount > 0 || extrasCount > 0 || dish.isConfigurableOptions) && (
                    <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 8 }}>
                      {dish.isConfigurableOptions && (
                        <span
                          style={{
                            fontSize: 10.5,
                            color: 'var(--amber-text)',
                            background: 'var(--note-bg)',
                            border: '1px solid rgba(245, 158, 11, 0.45)',
                            padding: '2px 7px',
                            borderRadius: 999,
                            fontWeight: 800
                          }}
                        >
                          🎛️ Configurable ({dish.requiredOptionUnits || 6} uds)
                        </span>
                      )}
                      {recipeCount > 0 && (
                        <span style={{ fontSize: 10.5, color: 'var(--green-text)', background: 'rgba(46,125,50,0.16)', padding: '2px 7px', borderRadius: 999 }}>
                          {recipeCount} insumo{recipeCount === 1 ? '' : 's'}
                        </span>
                      )}
                      {extrasCount > 0 && (
                        <span style={{ fontSize: 10.5, color: 'var(--yellow-text)', background: 'var(--note-bg)', padding: '2px 7px', borderRadius: 999 }}>
                          +{extrasCount} extra{extrasCount === 1 ? '' : 's'}
                        </span>
                      )}
                    </div>
                  )}
                </div>

                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', marginBottom: 10 }}>
                    <span style={{ fontSize: 18, fontWeight: 900, color: 'var(--text-white)' }}>
                      ${dish.priceUsd.toFixed(2)}
                    </span>
                    <span style={{ fontSize: 12, fontWeight: 700, color: 'var(--amber-text)' }}>
                      {priceBs.toFixed(2)} Bs
                    </span>
                  </div>

                  <div style={{ display: 'flex', gap: 8 }}>
                    <button
                      type="button"
                      className="btn btn-surface btn-sm"
                      style={{ flex: 1 }}
                      disabled={dish.isAvailable === false}
                      onClick={(e) => {
                        e.stopPropagation();
                        setCustomizingDish(dish);
                      }}
                      title="Quitar ingredientes del menú o agregar extras/insumos"
                    >
                      <SlidersHorizontal size={14} /> Personalizar
                    </button>
                    {qtyInCart > 0 && (
                      <button
                        type="button"
                        className="btn btn-surface btn-sm"
                        onClick={(e) => {
                          e.stopPropagation();
                          let idx = cart.findIndex(
                            (c) =>
                              c.menuItemId === dish.id &&
                              (!c.excludedIngredientNames || c.excludedIngredientNames.length === 0) &&
                              (!c.selectedExtras || c.selectedExtras.length === 0) &&
                              (!c.selectedFlavors || c.selectedFlavors.length === 0)
                          );
                          if (idx < 0) {
                            idx = cart.map((c) => c.menuItemId).lastIndexOf(dish.id);
                          }
                          if (idx >= 0) updateCartQuantity(idx, cart[idx].quantity - 1);
                        }}
                      >
                        <Minus size={14} />
                      </button>
                    )}
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={dish.isAvailable === false}
                      onClick={(e) => {
                        e.stopPropagation();
                        if (dish.isConfigurableOptions) {
                          setCustomizingDish(dish);
                          return;
                        }
                        addToCart({
                          menuItemId: dish.id,
                          dishName: dish.name,
                          quantity: 1,
                          priceUsd: dish.priceUsd,
                          excludedIngredientNames: [],
                          specialInstructions: '',
                          selectedExtras: []
                        });
                      }}
                    >
                      <Plus size={15} /> {dish.isConfigurableOptions ? 'Elegir Sabores' : 'Agregar'}
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Columna Derecha: Comanda Actual (Sticky en escritorio, flujo libre en móvil) */}
      <div id="pos-cart-section" className="card card-crimson pos-cart-panel">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <ShoppingCart size={20} color="#e53935" />
            <div>
              <div style={{ fontWeight: 800, fontSize: 16 }}>Comanda Actual ({cartCount})</div>
              <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                {tableOrDestination} • {customerName}
                {customerPhone ? ` • ${customerPhone}` : ''}
              </div>
            </div>
          </div>
          {cart.length > 0 && (
            <button type="button" className="btn btn-sm btn-danger-outline" onClick={clearCart}>
              Vaciar
            </button>
          )}
        </div>

        {/* Datos rápidos de Mesa / Cliente / Teléfono siempre accesibles en la Comanda */}
        <div
          style={{
            background: 'var(--bg-subtle)',
            border: '1px solid var(--border-dark)',
            borderRadius: 10,
            padding: 10,
            marginBottom: 10,
            display: 'flex',
            flexDirection: 'column',
            gap: 6
          }}
        >
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 6 }}>
            <div>
              <label className="label" style={{ fontSize: 10.5, marginBottom: 2 }}>Mesa / Destino</label>
              <input
                className="input"
                style={{ padding: '6px 8px', fontSize: 12.5 }}
                value={tableOrDestination}
                onChange={(e) => setTableOrDestination(e.target.value)}
                placeholder="Mesa 1 / Delivery"
              />
            </div>
            <div>
              <label className="label" style={{ fontSize: 10.5, marginBottom: 2 }}>Teléfono Cliente</label>
              <input
                className="input"
                type="tel"
                style={{ padding: '6px 8px', fontSize: 12.5 }}
                value={customerPhone}
                onChange={(e) => setCustomerPhone(e.target.value)}
                placeholder="0414-0000000"
              />
            </div>
          </div>
          <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
            <input
              className="input"
              style={{ padding: '6px 8px', fontSize: 12.5, flex: 1 }}
              value={customerName}
              onChange={(e) => setCustomerName(e.target.value)}
              placeholder="Nombre del cliente"
            />
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={() => void handleQuickSaveCustomer()}
              title="Guardar cliente en directorio"
            >
              <Save size={13} color="var(--green-text)" />
            </button>
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={() => setShowCustomersModal(true)}
              title="Buscar cliente registrado"
            >
              <Users size={13} color="var(--blue-text)" />
            </button>
          </div>
          <div style={{ display: 'flex', gap: 4, overflowX: 'auto', paddingBottom: 2 }}>
            {TABLE_PRESETS.map((preset) => (
              <button
                key={preset}
                type="button"
                className={`chip ${tableOrDestination.toLowerCase() === preset.toLowerCase() ? 'active' : ''}`}
                style={{ fontSize: 10.5, padding: '3px 8px', whiteSpace: 'nowrap' }}
                onClick={() => setTableOrDestination(preset)}
              >
                {preset}
              </button>
            ))}
          </div>
        </div>

        {cart.length === 0 ? (
          <div style={{ padding: '24px 12px', textAlign: 'center', color: 'var(--text-muted)', fontSize: 13 }}>
            Agrega platos del menú para enviar la comanda a cocina o cobrar directamente.
          </div>
        ) : (
          <>
            <div className="pos-cart-items-list">
              {cart.map((item, idx) => (
                <div
                  key={`${item.menuItemId}-${idx}`}
                  style={{
                    background: 'var(--bg-surface)',
                    borderRadius: 10,
                    padding: 10,
                    border: '1px solid var(--border-dark)'
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                    <div style={{ fontWeight: 700, fontSize: 13.5 }}>
                      {item.dishName}
                      {item.requiredFlavorUnits && item.selectedFlavors?.some((f) => f.count > 0)
                        ? ` (${item.requiredFlavorUnits} uds)`
                        : ''}
                    </div>
                    <div style={{ fontWeight: 800, color: 'var(--amber-text)', fontSize: 13.5 }}>
                      ${(item.priceUsd * item.quantity).toFixed(2)}
                    </div>
                  </div>
                  {item.selectedFlavors && item.selectedFlavors.some((f) => f.count > 0) && (
                    <div
                      style={{
                        fontSize: 11.5,
                        color: 'var(--amber-text)',
                        fontWeight: 800,
                        marginTop: 3,
                        background: 'var(--note-bg)',
                        padding: '4px 7px',
                        borderRadius: 6,
                        borderLeft: '3px solid #f59e0b'
                      }}
                    >
                      {formatSelectedFlavorsLines(item.selectedFlavors).map((line, fi) => (
                        <div key={fi}>{line}</div>
                      ))}
                    </div>
                  )}
                  {item.excludedIngredientNames.length > 0 && (
                    <div style={{ fontSize: 11.5, color: 'var(--red-text)', fontWeight: 700, marginTop: 3 }}>
                      ⚠️ SIN: {item.excludedIngredientNames.join(', ').toUpperCase()}
                    </div>
                  )}
                  {item.selectedExtras && item.selectedExtras.length > 0 && (
                    <div style={{ fontSize: 11.5, color: 'var(--blue-text)', fontWeight: 700, marginTop: 2 }}>
                      + Extras/Insumos: {item.selectedExtras.map((e) => e.name).join(', ')}
                    </div>
                  )}
                  {item.specialInstructions && (
                    <div style={{ fontSize: 11.5, color: 'var(--yellow-text)', marginTop: 2 }}>
                      👉 Nota: {item.specialInstructions}
                    </div>
                  )}
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 8, gap: 6, flexWrap: 'wrap' }}>
                    <span style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                      ${item.priceUsd.toFixed(2)} c/u
                    </span>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        title="Quitar ingredientes, agregar extras o modificar este plato"
                        onClick={() => setEditingCartIndex(idx)}
                      >
                        <SlidersHorizontal size={12} color="var(--blue-text)" /> Personalizar
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        onClick={() => updateCartQuantity(idx, item.quantity - 1)}
                      >
                        <Minus size={13} />
                      </button>
                      <span style={{ fontWeight: 800, minWidth: 20, textAlign: 'center' }}>{item.quantity}</span>
                      <button
                        type="button"
                        className="btn btn-sm btn-surface"
                        onClick={() => updateCartQuantity(idx, item.quantity + 1)}
                      >
                        <Plus size={13} />
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-danger-outline"
                        title="Quitar plato de la comanda"
                        onClick={() => updateCartQuantity(idx, 0)}
                      >
                        <Trash2 size={13} />
                      </button>
                    </div>
                  </div>
                </div>
              ))}
            </div>

            <div style={{ marginBottom: 12 }}>
              <label className="label">Observación general de la comanda (opcional)</label>
              <input
                className="input"
                value={orderNote}
                onChange={(e) => setOrderNote(e.target.value)}
                placeholder="Ej. Para llevar, salsa aparte, término medio..."
              />
            </div>

            <div style={{ borderTop: '1px dashed var(--border-dark)', paddingTop: 10, marginBottom: 12 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 17, fontWeight: 900 }}>
                <span>TOTAL USD:</span>
                <span>${totalCartUsd.toFixed(2)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 14, fontWeight: 800, color: 'var(--amber-text)' }}>
                <span>TOTAL Bs:</span>
                <span>{totalCartBs.toFixed(2)} Bs</span>
              </div>
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              <button
                type="button"
                className="btn btn-orange"
                style={{ width: '100%', height: 46 }}
                onClick={() => {
                  submitFastOrderToKitchen(orderNote);
                  setOrderNote('');
                }}
              >
                <Flame size={18} /> ⚡ Enviar a Cocina e Imprimir ({paperWidth}mm)
              </button>
              <button
                type="button"
                className="btn btn-primary"
                style={{ width: '100%', height: 46 }}
                disabled={!canBill}
                onClick={() => setCheckoutTargetOrder('CART')}
              >
                <CreditCard size={18} /> 💳 Cobrar Directo e Imprimir Factura
              </button>
            </div>
          </>
        )}
      </div>

      {/* Barra Flotante Móvil para hacer el pedido o ir al carrito sin quedarse bloqueado */}
      {cart.length > 0 && (
        <div className="mobile-cart-fab-bar" aria-label="Acciones rápidas del pedido">
          <button
            type="button"
            className="btn btn-sm btn-surface"
            style={{ flex: 1, justifyContent: 'flex-start', textAlign: 'left' }}
            onClick={() => {
              document.getElementById('pos-cart-section')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }}
          >
            <ShoppingCart size={15} color="#ffb300" />
            <span>
              <strong>{cartCount}</strong> • ${totalCartUsd.toFixed(2)}
            </span>
          </button>
          <button
            type="button"
            className="btn btn-sm btn-orange"
            onClick={() => {
              submitFastOrderToKitchen(orderNote);
              setOrderNote('');
            }}
          >
            <Flame size={14} /> Cocina
          </button>
          <button
            type="button"
            className="btn btn-sm btn-primary"
            disabled={!canBill}
            onClick={() => setCheckoutTargetOrder('CART')}
          >
            <CreditCard size={14} /> Cobrar
          </button>
        </div>
      )}

      {/* Modal Personalizar Plato, Ingredientes, Extras e Insumos */}
      {customizingDish && (
        <CustomizeDishModal
          dish={customizingDish}
          supplies={supplies}
          exchangeRate={config.exchangeRateUsdToBs || 65}
          onClose={() => setCustomizingDish(null)}
          onConfirm={(itemsToAdd) => {
            itemsToAdd.forEach((it) => addToCart(it));
            setCustomizingDish(null);
          }}
        />
      )}

      {/* Modal Editar/Personalizar Ítem ya agregado al Carrito */}
      {editingCartIndex !== null && cart[editingCartIndex] && (() => {
        const cartItem = cart[editingCartIndex];
        const linkedDish: MenuItemDoc = menuItems.find((m) => m.id === cartItem.menuItemId) || {
          id: cartItem.menuItemId,
          name: cartItem.dishName,
          description: '',
          category: 'Personalizado',
          priceUsd: cartItem.priceUsd,
          isAvailable: true,
          ingredientsJson: '[]',
          extrasJson: '[]'
        };
        return (
          <CustomizeDishModal
            dish={linkedDish}
            supplies={supplies}
            initialCartItem={cartItem}
            exchangeRate={config.exchangeRateUsdToBs || 65}
            onClose={() => setEditingCartIndex(null)}
            onConfirm={(itemsUpdated) => {
              if (itemsUpdated[0]) {
                updateCartItem(editingCartIndex, itemsUpdated[0]);
              }
              setEditingCartIndex(null);
            }}
          />
        );
      })()}

      {/* Modal Cobro Multi-Moneda, Datos Cliente/Mesa y Propinas */}
      {checkoutTargetOrder && (
        <CheckoutModal
          totalUsd={checkoutTargetOrder === 'CART' ? totalCartUsd : checkoutTargetOrder.totalUsd}
          exchangeRate={config.exchangeRateUsdToBs || 65}
          initialCustomerName={checkoutTargetOrder === 'CART' ? customerName : checkoutTargetOrder.customerName}
          initialCustomerPhone={checkoutTargetOrder === 'CART' ? customerPhone : checkoutTargetOrder.customerPhone || ''}
          initialTable={checkoutTargetOrder === 'CART' ? tableOrDestination : checkoutTargetOrder.tableOrDestination}
          title={
            checkoutTargetOrder === 'CART'
              ? `Cobrar Pedido (${tableOrDestination})`
              : `Cobrar Cuenta #${checkoutTargetOrder.orderNumber} (${checkoutTargetOrder.tableOrDestination})`
          }
          onClose={() => setCheckoutTargetOrder(null)}
          onConfirm={async (pay) => {
            if (checkoutTargetOrder === 'CART') {
              await submitOrderAndCheckout({ ...pay, isPaid: true, notes: orderNote });
              setOrderNote('');
            } else {
              await markOrderPaid(checkoutTargetOrder, pay);
            }
            setCheckoutTargetOrder(null);
          }}
        />
      )}

      {/* Modal Editar Cuenta Abierta */}
      {editingOpenOrder && (
        <EditOpenOrderModal
          order={editingOpenOrder}
          menuItems={menuItems}
          supplies={supplies}
          exchangeRate={config.exchangeRateUsdToBs || 65}
          onClose={() => setEditingOpenOrder(null)}
          onCancelOrder={async () => {
            const targetId = editingOpenOrder.id;
            setEditingOpenOrder(null);
            await cancelOrder(targetId, true);
          }}
          onSave={async (updatedItems, newlyAdded, notes, orderMeta, removedItems) => {
            await editOpenOrder(editingOpenOrder.id, updatedItems, newlyAdded, notes, orderMeta, removedItems);
            setEditingOpenOrder(null);
          }}
        />
      )}

      {/* Modal Detalle Completo de Cuenta (Pendiente o Pagada) */}
      {detailOrder && (
        <OrderDetailModal
          order={detailOrder}
          canBill={canBill}
          onClose={() => setDetailOrder(null)}
          onReprintReceipt={() => reprintOrderReceipt(detailOrder)}
          onPrintKitchen={() => printKitchenComanda(detailOrder)}
          onSendReceiptToPc={() => {
            const items = parseCartItems(detailOrder.itemsJson);
            const html = generateOrderReceiptHtml(detailOrder, items, config, paperWidth);
            void sendPrintJobToPc({
              jobType: 'RECEIPT',
              order: detailOrder,
              title: `Factura #${detailOrder.orderNumber}`,
              html,
              paperWidth
            });
          }}
          onSendKitchenToPc={() => {
            const items = parseCartItems(detailOrder.itemsJson);
            const html = generateKitchenTicketHtml(detailOrder, items, paperWidth);
            void sendPrintJobToPc({
              jobType: 'KITCHEN',
              order: detailOrder,
              title: `Comanda #${detailOrder.orderNumber}`,
              html,
              paperWidth
            });
          }}
          onEdit={() => {
            const target = detailOrder;
            setDetailOrder(null);
            setEditingOpenOrder(target);
          }}
          onCheckout={() => {
            const target = detailOrder;
            setDetailOrder(null);
            setCheckoutTargetOrder(target);
          }}
          onCancelRestore={async () => {
            const targetId = detailOrder.id;
            setDetailOrder(null);
            await cancelOrder(targetId, true);
          }}
        />
      )}

      {/* Confirmación Pago Rápido (Con método y propina rápida opcional) */}
      {quickPayConfirmOrder && (
        <div className="modal-backdrop" onClick={() => setQuickPayConfirmOrder(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>Confirmar Cobro Rápido #{quickPayConfirmOrder.orderNumber}</h3>
            <p style={{ color: 'var(--text-soft)', fontSize: 13.5, marginBottom: 10 }}>
              <strong>{quickPayConfirmOrder.tableOrDestination}</strong> ({quickPayConfirmOrder.customerName}
              {quickPayConfirmOrder.customerPhone ? ` • 📞 ${quickPayConfirmOrder.customerPhone}` : ''}) • Consumo:{' '}
              <strong style={{ color: 'var(--amber-text)' }}>${quickPayConfirmOrder.totalUsd.toFixed(2)}</strong>. Saldrá de «Por Cobrar»
              al instante.
            </p>

            <div className="label">Método rápido</div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 10 }}>
              {(
                [
                  ['USD_EFECTIVO', '💵 Efectivo $'],
                  ['PAGO_MOVIL', '📱 Pago Móvil'],
                  ['PUNTO_VENTA', '💳 Punto'],
                  ['TRANSFERENCIA', '🏦 Transferencia'],
                  ['ZELLE', '💠 Zelle']
                ] as Array<[PaymentMethod, string]>
              ).map(([m, label]) => (
                <button
                  key={m}
                  type="button"
                  className={`chip ${quickPayMethod === m ? 'active' : ''}`}
                  onClick={() => setQuickPayMethod(m)}
                >
                  {label}
                </button>
              ))}
            </div>

            <div className="label">Propina rápida (Opcional)</div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 8 }}>
              <button
                type="button"
                className={`chip ${quickPayNoTip ? 'active' : ''}`}
                onClick={() => {
                  setQuickPayNoTip(true);
                  setQuickPayTipPercent(0);
                }}
              >
                No dejó propina
              </button>
              {[5, 10, 15].map((pct) => (
                <button
                  key={pct}
                  type="button"
                  className={`chip ${!quickPayNoTip && quickPayTipPercent === pct ? 'active' : ''}`}
                  onClick={() => {
                    setQuickPayNoTip(false);
                    setQuickPayTipPercent(pct);
                  }}
                >
                  +{pct}% (${((quickPayConfirmOrder.totalUsd * pct) / 100).toFixed(2)})
                </button>
              ))}
            </div>

            <div style={{ marginBottom: 10 }}>
              <label className="label">Referencia / Comprobante (opcional)</label>
              <input
                className="input"
                value={quickPayRef}
                onChange={(e) => setQuickPayRef(e.target.value)}
                placeholder="Últimos dígitos, lote o nota breve..."
              />
            </div>

            <div style={{ fontSize: 13, fontWeight: 800, color: '#86efac', marginBottom: 12 }}>
              Total final: $
              {(
                quickPayConfirmOrder.totalUsd +
                (quickPayNoTip ? 0 : (quickPayConfirmOrder.totalUsd * quickPayTipPercent) / 100)
              ).toFixed(2)}
            </div>

            <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-outline" onClick={() => setQuickPayConfirmOrder(null)}>
                Cancelar
              </button>
              <button
                type="button"
                className="btn btn-green"
                onClick={() => {
                  const target = quickPayConfirmOrder;
                  const tipUsdVal = quickPayNoTip ? 0 : Number(((target.totalUsd * quickPayTipPercent) / 100).toFixed(2));
                  const currency =
                    quickPayMethod === 'PAGO_MOVIL' ||
                    quickPayMethod === 'PUNTO_VENTA' ||
                    quickPayMethod === 'TRANSFERENCIA'
                      ? 'VES'
                      : 'USD';
                  const cleanRef = quickPayRef.trim();
                  setQuickPayConfirmOrder(null);
                  void quickPayOrderCash(target, {
                    tipUsd: tipUsdVal,
                    tipPercent: quickPayNoTip ? 0 : quickPayTipPercent,
                    noTip: quickPayNoTip,
                    paymentMethod: quickPayMethod,
                    paymentCurrency: currency,
                    referenceCode: cleanRef
                  });
                }}
              >
                ✓ Sí, Marcar PAGADO
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Confirmación Eliminar Cuenta */}
      {orderToDelete && (
        <div className="modal-backdrop" onClick={() => setOrderToDelete(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0, color: '#ef4444' }}>¿Eliminar Cuenta #{orderToDelete.orderNumber}?</h3>
            <p style={{ color: '#d4d4d8', fontSize: 13.5 }}>
              Esta acción borrará la cuenta ({orderToDelete.tableOrDestination}) de forma definitiva en la nube. Ideal para
              limpiar pedidos de prueba.
            </p>
            <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end', marginTop: 16 }}>
              <button type="button" className="btn btn-outline" onClick={() => setOrderToDelete(null)}>
                Volver
              </button>
              <button
                type="button"
                className="btn btn-primary"
                onClick={async () => {
                  const id = orderToDelete.id;
                  setOrderToDelete(null);
                  await deleteOrder(id);
                  showToast('Cuenta eliminada');
                }}
              >
                <Trash2 size={15} /> Sí, Eliminar Definitivamente
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Modal Directorio, Creación y Edición de Clientes */}
      {showCustomersModal && (
        <CustomersDirectoryModal
          customers={customers}
          initialName={customerName === 'Cliente' ? '' : customerName}
          initialPhone={customerPhone}
          initialTable={tableOrDestination}
          onClose={() => setShowCustomersModal(false)}
          onSelect={(c) => {
            selectRegisteredCustomer(c);
            setShowCustomersModal(false);
          }}
          onSave={saveCustomer}
          onDelete={deleteCustomer}
        />
      )}

      {/* Confirmación Liquidar Deuda Acumulada por Cliente */}
      {settlingDebtGroup && (
        <div className="modal-backdrop" onClick={() => setSettlingDebtGroup(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0, color: '#fbbf24' }}>
              Liquidar Cuentas Acumuladas — {settlingDebtGroup.customerName}
            </h3>
            <p style={{ color: '#d4d4d8', fontSize: 13.5, marginBottom: 10 }}>
              Se marcarán como <strong>PAGADAS</strong> las{' '}
              <strong>{settlingDebtGroup.orders.length} cuenta(s) pendientes</strong> de días anteriores por un total de{' '}
              <strong style={{ color: '#ffb300' }}>${settlingDebtGroup.totalDebtUsd.toFixed(2)} USD</strong> (
              {settlingDebtGroup.totalDebtBs.toFixed(0)} Bs) y desaparecerán inmediatamente de esta sección.
            </p>
            <div className="label">Método de pago recibido</div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 14 }}>
              {(
                [
                  ['USD_EFECTIVO', '💵 Efectivo $'],
                  ['PAGO_MOVIL', '📱 Pago Móvil (Bs)'],
                  ['PUNTO_VENTA', '💳 Punto (Bs)'],
                  ['TRANSFERENCIA', '🏦 Transferencia'],
                  ['ZELLE', '💠 Zelle ($)']
                ] as Array<[PaymentMethod, string]>
              ).map(([m, label]) => (
                <button
                  key={m}
                  type="button"
                  className={`chip ${settleGroupMethod === m ? 'active' : ''}`}
                  onClick={() => setSettleGroupMethod(m)}
                >
                  {label}
                </button>
              ))}
            </div>
            <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}>
              <button type="button" className="btn btn-outline" onClick={() => setSettlingDebtGroup(null)}>
                Cancelar
              </button>
              <button
                type="button"
                className="btn btn-green"
                onClick={async () => {
                  const targetGroup = settlingDebtGroup;
                  const cur =
                    settleGroupMethod === 'PAGO_MOVIL' ||
                    settleGroupMethod === 'PUNTO_VENTA' ||
                    settleGroupMethod === 'TRANSFERENCIA'
                      ? 'VES'
                      : 'USD';
                  setSettlingDebtGroup(null);
                  await settleCustomerDebtGroup(targetGroup, settleGroupMethod, cur);
                }}
              >
                <Zap size={15} /> Confirmar Liquidación Total
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Modal Hoja Especial con Dibujo y Mensaje para Impresora Registrada */}
      {showSpecialPrintModal && (
        <SpecialPrintModal
          initialCustomerName={customerName}
          onClose={() => setShowSpecialPrintModal(false)}
        />
      )}
    </div>
  );
};

const CustomizeDishModal: React.FC<{
  dish: MenuItemDoc;
  supplies: SupplyDoc[];
  exchangeRate: number;
  initialCartItem?: CartOrderItem;
  onClose: () => void;
  onConfirm: (items: CartOrderItem[]) => void;
}> = ({ dish, supplies, exchangeRate, initialCartItem, onClose, onConfirm }) => {
  const recipe = useMemo(() => parseIngredients(dish.ingredientsJson), [dish]);
  const extras = useMemo(() => parseExtras(dish.extrasJson), [dish]);
  const flavorAvailList = useMemo(
    () => (dish.isConfigurableOptions ? getFlavorAvailabilityList(dish, supplies) : []),
    [dish, supplies]
  );
  const availableFlavors = useMemo(() => flavorAvailList.filter((a) => a.isAvailable), [flavorAvailList]);
  const hiddenFlavorsCount = Math.max(0, flavorAvailList.length - availableFlavors.length);

  const [qty, setQty] = useState(initialCartItem?.quantity || 1);
  const [flavorCounts, setFlavorCounts] = useState<Record<string, number>>(() => {
    const map: Record<string, number> = {};
    if (initialCartItem?.selectedFlavors) {
      for (const f of initialCartItem.selectedFlavors) {
        if (f.count > 0) map[f.name] = f.count;
      }
    }
    return map;
  });
  const [excluded, setExcluded] = useState<string[]>(initialCartItem?.excludedIngredientNames || []);
  const [selectedExtras, setSelectedExtras] = useState<number[]>(() => {
    if (!initialCartItem?.selectedExtras?.length) return [];
    const indices: number[] = [];
    extras.forEach((ex, i) => {
      if (
        initialCartItem.selectedExtras?.some(
          (se) =>
            se.name.trim().toLowerCase() === ex.name.trim().toLowerCase() &&
            (!se.supplyId || se.supplyId === ex.supplyId)
        )
      ) {
        indices.push(i);
      }
    });
    return indices;
  });
  const [directSupplyExtras, setDirectSupplyExtras] = useState<MenuItemExtra[]>(() => {
    if (!initialCartItem?.selectedExtras?.length) return [];
    return initialCartItem.selectedExtras.filter(
      (se) =>
        !extras.some(
          (ex) =>
            ex.name.trim().toLowerCase() === se.name.trim().toLowerCase() &&
            (!se.supplyId || se.supplyId === ex.supplyId)
        )
    );
  });
  const [pickedSupplyId, setPickedSupplyId] = useState(supplies[0]?.id || '');
  const [pickedSupplyQty, setPickedSupplyQty] = useState('1');
  const [pickedSupplyPrice, setPickedSupplyPrice] = useState('0');
  const [notes, setNotes] = useState(initialCartItem?.specialInstructions || '');

  const isConfigurable = Boolean(dish.isConfigurableOptions);
  const requiredUnits = isConfigurable
    ? Math.max(1, Number(dish.requiredOptionUnits || initialCartItem?.requiredFlavorUnits || 6))
    : 0;
  const selectedUnitsTotal = availableFlavors.reduce(
    (sum, a) => sum + (flavorCounts[a.option.name] || 0),
    0
  );
  const remainingUnits = Math.max(0, requiredUnits - selectedUnitsTotal);
  const flavorsComplete =
    !isConfigurable || (availableFlavors.length > 0 && selectedUnitsTotal === requiredUnits);
  const canIncrementPortion = availableFlavors.every((a) => {
    const c = flavorCounts[a.option.name] || 0;
    return c === 0 || a.maxUnits >= Number.MAX_SAFE_INTEGER || c * (qty + 1) <= a.maxUnits;
  });

  const menuExtrasTotal = selectedExtras.reduce((sum, idx) => sum + (Number(extras[idx]?.priceUsd) || 0), 0);
  const directExtrasTotal = directSupplyExtras.reduce((sum, ex) => sum + (Number(ex.priceUsd) || 0), 0);
  const totalUnitUsd = dish.priceUsd + menuExtrasTotal + directExtrasTotal;
  const totalOrderUsd = totalUnitUsd * qty;
  const totalOrderBs = totalOrderUsd * exchangeRate;

  const isIngredientExcluded = (supplyName: string) =>
    excluded.some((x) => x.trim().toLowerCase() === supplyName.trim().toLowerCase());

  const toggleIngredient = (supplyName: string) => {
    const key = supplyName.trim().toLowerCase();
    setExcluded((prev) =>
      prev.some((x) => x.trim().toLowerCase() === key)
        ? prev.filter((x) => x.trim().toLowerCase() !== key)
        : [...prev, supplyName]
    );
  };

  const addDirectSupplyDeduction = () => {
    const sup = supplies.find((s) => s.id === pickedSupplyId);
    if (!sup) return;
    const reqQty = parseFloat(pickedSupplyQty);
    if (!Number.isFinite(reqQty) || reqQty <= 0) return;
    const extraUsd = Math.max(0, parseFloat(pickedSupplyPrice) || 0);
    setDirectSupplyExtras((prev) => [
      ...prev,
      {
        name: `${reqQty}${sup.unit} ${sup.name}`,
        priceUsd: extraUsd,
        supplyId: sup.id,
        supplyName: sup.name,
        quantityRequired: reqQty,
        unit: sup.unit
      }
    ]);
    setPickedSupplyQty('1');
    setPickedSupplyPrice('0');
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" style={{ maxWidth: 620 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <div>
            <h3 style={{ margin: 0 }}>{dish.name}</h3>
            <div style={{ fontSize: 13.5, color: 'var(--amber-text)', fontWeight: 800 }}>
              ${totalUnitUsd.toFixed(2)} • {(totalUnitUsd * exchangeRate).toFixed(2)} Bs c/u
            </div>
          </div>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        {/* 0. Selector Rápido de Sabores / Opciones con Cantidad Exacta */}
        {isConfigurable && (
          <div style={{ marginBottom: 14 }}>
            <div
              data-testid="flavor_selector_counter"
              style={{
                padding: '10px 12px',
                borderRadius: 10,
                marginBottom: 8,
                background: selectedUnitsTotal === requiredUnits ? 'rgba(34,197,94,0.14)' : 'var(--note-bg)',
                border: `1.5px solid ${selectedUnitsTotal === requiredUnits ? '#22c55e' : '#f59e0b'}`,
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                gap: 8,
                flexWrap: 'wrap'
              }}
            >
              <div>
                <div
                  style={{
                    fontWeight: 900,
                    fontSize: 13.5,
                    color: selectedUnitsTotal === requiredUnits ? 'var(--green-text)' : 'var(--amber-text)'
                  }}
                >
                  Elige {requiredUnits} unidades: {selectedUnitsTotal}/{requiredUnits} seleccionadas
                </div>
                {hiddenFlavorsCount > 0 && (
                  <div style={{ fontSize: 11, color: 'var(--red-text)', fontWeight: 700, marginTop: 2 }}>
                    ⛔ {hiddenFlavorsCount} sabor(es) oculto(s) por insumo agotado
                  </div>
                )}
              </div>
              <span
                style={{
                  fontWeight: 900,
                  fontSize: 12,
                  color: selectedUnitsTotal === requiredUnits ? 'var(--green-text)' : 'var(--red-text)'
                }}
              >
                {selectedUnitsTotal === requiredUnits ? '✓ ¡Completo!' : `Faltan ${remainingUnits}`}
              </span>
            </div>

            {availableFlavors.length === 0 ? (
              <div style={{ fontSize: 12.5, color: 'var(--red-text)', fontWeight: 700 }}>
                No hay sabores con stock disponible en este momento.
              </div>
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                {availableFlavors.map((avail) => {
                  const opt = avail.option;
                  const cur = flavorCounts[opt.name] || 0;
                  const maxPerPortion =
                    avail.maxUnits >= Number.MAX_SAFE_INTEGER
                      ? Number.MAX_SAFE_INTEGER
                      : Math.floor(avail.maxUnits / Math.max(1, qty));
                  const canPlus = remainingUnits > 0 && cur < maxPerPortion;

                  return (
                    <div
                      key={opt.name}
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'space-between',
                        gap: 10,
                        padding: '8px 10px',
                        borderRadius: 10,
                        background: cur > 0 ? 'var(--note-bg)' : 'var(--bg-surface)',
                        border: `1px solid ${cur > 0 ? '#f59e0b' : 'var(--border-dark)'}`
                      }}
                    >
                      <div style={{ flex: 1 }}>
                        <div style={{ fontWeight: 800, fontSize: 13.5, color: 'var(--text-white)' }}>{opt.name}</div>
                        <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                          {avail.maxUnits >= Number.MAX_SAFE_INTEGER
                            ? opt.supplyName || 'Disponible'
                            : `${opt.supplyName} • Máx ${avail.maxUnits} uds en stock`}
                        </div>
                      </div>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                        <button
                          type="button"
                          className="btn btn-surface btn-sm"
                          style={{ minWidth: 38, minHeight: 38 }}
                          disabled={cur <= 0}
                          data-testid={`flavor_minus_${opt.name}`}
                          onClick={() =>
                            setFlavorCounts((prev) => ({
                              ...prev,
                              [opt.name]: Math.max(0, (prev[opt.name] || 0) - 1)
                            }))
                          }
                        >
                          <Minus size={14} />
                        </button>
                        <span
                          style={{
                            fontWeight: 900,
                            fontSize: 16,
                            minWidth: 24,
                            textAlign: 'center',
                            color: cur > 0 ? 'var(--amber-text)' : 'var(--text-muted)'
                          }}
                        >
                          {cur}
                        </span>
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          style={{ minWidth: 38, minHeight: 38 }}
                          disabled={!canPlus}
                          data-testid={`flavor_plus_${opt.name}`}
                          onClick={() => {
                            if (!canPlus) return;
                            setFlavorCounts((prev) => ({
                              ...prev,
                              [opt.name]: (prev[opt.name] || 0) + 1
                            }));
                          }}
                        >
                          <Plus size={14} />
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        )}

        {/* 1. Personalizar Insumos (Desmarca para excluir del plato y stock) */}
        <div style={{ marginBottom: 14 }}>
          <div className="label" style={{ color: 'var(--text-soft)', fontWeight: 800, marginBottom: 6 }}>
            Personalizar Insumos (Desmarca para excluir del plato y stock):
          </div>
          {recipe.length === 0 ? (
            <div style={{ fontSize: 12, color: 'var(--text-muted)', fontStyle: 'italic' }}>
              Este ítem no tiene ingredientes base configurados.
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {recipe.map((ing) => {
                const isIncluded = !isIngredientExcluded(ing.supplyName);
                return (
                  <label
                    key={ing.supplyId || ing.supplyName}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 10,
                      padding: '8px 10px',
                      borderRadius: 8,
                      cursor: 'pointer',
                      background: isIncluded ? 'rgba(46,125,50,0.14)' : 'var(--excl-bg)',
                      border: `1px solid ${isIncluded ? 'rgba(46,125,50,0.45)' : 'rgba(239,68,68,0.55)'}`
                    }}
                  >
                    <input
                      type="checkbox"
                      checked={isIncluded}
                      onChange={() => toggleIngredient(ing.supplyName)}
                      style={{ width: 18, height: 18, accentColor: '#d32f2f', cursor: 'pointer' }}
                    />
                    <div style={{ flex: 1 }}>
                      <div
                        style={{
                          fontSize: 13,
                          fontWeight: isIncluded ? 600 : 800,
                          color: isIncluded ? 'var(--text-white)' : 'var(--red-text)'
                        }}
                      >
                        {isIncluded
                          ? ing.supplyName
                          : `SIN ${ing.supplyName.toUpperCase()} (No descontar)`}
                      </div>
                      <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                        {ing.quantityRequired} {ing.unit}
                        {ing.isRemovable === false ? ' (Base)' : ''}
                      </div>
                    </div>
                  </label>
                );
              })}
            </div>
          )}
        </div>

        {/* 2. Extras Opcionales */}
        {extras.length > 0 && (
          <div style={{ marginBottom: 14 }}>
            <div className="label" style={{ color: 'var(--amber-text)', fontWeight: 800, marginBottom: 6 }}>
              Extras Opcionales (Se suman al precio y descuentan stock si aplica):
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {extras.map((ex, idx) => {
                const active = selectedExtras.includes(idx);
                return (
                  <label
                    key={`${ex.name}-${idx}`}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: 10,
                      padding: '8px 10px',
                      borderRadius: 8,
                      cursor: 'pointer',
                      background: active ? 'var(--note-bg)' : 'var(--bg-surface)',
                      border: `1px solid ${active ? '#ffb300' : 'var(--border-dark)'}`
                    }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, flex: 1 }}>
                      <input
                        type="checkbox"
                        checked={active}
                        onChange={() =>
                          setSelectedExtras((prev) =>
                            active ? prev.filter((x) => x !== idx) : [...prev, idx]
                          )
                        }
                        style={{ width: 18, height: 18, accentColor: '#ffb300', cursor: 'pointer' }}
                      />
                      <div>
                        <div style={{ fontSize: 13, fontWeight: active ? 800 : 600, color: active ? 'var(--yellow-text)' : 'var(--text-white)' }}>
                          + {ex.name}
                        </div>
                        {ex.supplyName && Number(ex.quantityRequired) > 0 && (
                          <div style={{ fontSize: 11, color: 'var(--blue-text)' }}>
                            Descuenta: {ex.quantityRequired} {ex.unit || ''} de {ex.supplyName}
                          </div>
                        )}
                      </div>
                    </div>
                    <span style={{ fontSize: 13, fontWeight: 800, color: 'var(--green-text)' }}>
                      +${Number(ex.priceUsd).toFixed(2)}
                    </span>
                  </label>
                );
              })}
            </div>
          </div>
        )}

        {/* 3. Insumo adicional directo del inventario */}
        {supplies.length > 0 && (
          <div className="card" style={{ background: 'var(--bg-subtle)', padding: 10, marginBottom: 14 }}>
            <div className="label" style={{ color: 'var(--blue-text)' }}>
              Descontar / Agregar insumo extra directo del inventario (opcional):
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 80px 80px auto', gap: 6, alignItems: 'end' }}>
              <div>
                <label className="label" style={{ fontSize: 10.5 }}>Insumo</label>
                <select
                  className="select"
                  value={pickedSupplyId || supplies[0]?.id || ''}
                  onChange={(e) => setPickedSupplyId(e.target.value)}
                >
                  {supplies.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name} ({s.currentStock.toFixed(1)} {s.unit})
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="label" style={{ fontSize: 10.5 }}>Cant.</label>
                <input
                  className="input"
                  type="number"
                  step="0.05"
                  min="0.05"
                  value={pickedSupplyQty}
                  onChange={(e) => setPickedSupplyQty(e.target.value)}
                />
              </div>
              <div>
                <label className="label" style={{ fontSize: 10.5 }}>+Precio $</label>
                <input
                  className="input"
                  type="number"
                  step="0.25"
                  min="0"
                  value={pickedSupplyPrice}
                  onChange={(e) => setPickedSupplyPrice(e.target.value)}
                />
              </div>
              <button type="button" className="btn btn-sm btn-primary" style={{ height: 40 }} onClick={addDirectSupplyDeduction}>
                <Plus size={14} /> Añadir
              </button>
            </div>
            {directSupplyExtras.length > 0 && (
              <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginTop: 8 }}>
                {directSupplyExtras.map((ds, i) => (
                  <button
                    key={`${ds.supplyId}-${i}`}
                    type="button"
                    className="chip active"
                    onClick={() => setDirectSupplyExtras((prev) => prev.filter((_, idx) => idx !== i))}
                    title="Clic para quitar"
                  >
                    + {ds.name} (${Number(ds.priceUsd).toFixed(2)}) ✕
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        {/* 4. Instrucción para cocina */}
        <div style={{ marginBottom: 14 }}>
          <label className="label">Instrucción para cocina (ej. Término 3/4)</label>
          <input
            className="input"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Ej. Carne término 3/4, bien cocida, sin sal..."
          />
        </div>

        {/* 5. Selector de Cantidad */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 16 }}>
          <span style={{ fontWeight: 800, fontSize: 14 }}>Cantidad:</span>
          <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <button type="button" className="btn btn-surface btn-sm" onClick={() => setQty(Math.max(1, qty - 1))}>
              <Minus size={14} />
            </button>
            <span style={{ fontWeight: 900, fontSize: 17, minWidth: 24, textAlign: 'center' }}>{qty}</span>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              disabled={!canIncrementPortion}
              onClick={() => canIncrementPortion && setQty(qty + 1)}
            >
              <Plus size={14} />
            </button>
          </div>
        </div>

        <button
          type="button"
          className="btn btn-primary"
          disabled={!flavorsComplete}
          data-testid="confirm_custom_item_btn"
          style={{ width: '100%', height: 46, fontSize: 14, fontWeight: 800 }}
          onClick={() => {
            const chosenExtras = [...selectedExtras.map((i) => extras[i]).filter(Boolean), ...directSupplyExtras];
            const chosenExtraNames = chosenExtras.map((e) => e.name);
            const displayName =
              chosenExtraNames.length > 0 ? `${dish.name} (+ ${chosenExtraNames.join(', ')})` : dish.name;
            const chosenFlavors: SelectedFlavorOption[] = availableFlavors
              .map((avail) => {
                const count = flavorCounts[avail.option.name] || 0;
                if (count <= 0) return null;
                return {
                  name: avail.option.name,
                  count,
                  supplyId: avail.option.supplyId,
                  supplyName: avail.option.supplyName,
                  quantityRequired: avail.option.quantityRequired,
                  unit: avail.option.unit
                };
              })
              .filter((x): x is SelectedFlavorOption => Boolean(x));

            onConfirm([
              {
                menuItemId: dish.id,
                dishName: displayName,
                quantity: qty,
                priceUsd: totalUnitUsd,
                excludedIngredientNames: excluded,
                specialInstructions: notes.trim(),
                selectedExtras: chosenExtras,
                selectedFlavors: chosenFlavors,
                requiredFlavorUnits: chosenFlavors.length > 0 ? requiredUnits : 0
              }
            ]);
          }}
        >
          {!flavorsComplete
            ? `Faltan ${remainingUnits} unidad(es) (${selectedUnitsTotal}/${requiredUnits})`
            : initialCartItem
              ? `Guardar Cambios ($${totalOrderUsd.toFixed(2)} • ${totalOrderBs.toFixed(2)} Bs)`
              : `Agregar a la Comanda ($${totalOrderUsd.toFixed(2)} • ${totalOrderBs.toFixed(2)} Bs)`}
        </button>
      </div>
    </div>
  );
};

const CheckoutModal: React.FC<{
  title: string;
  totalUsd: number;
  exchangeRate: number;
  initialCustomerName: string;
  initialCustomerPhone: string;
  initialTable: string;
  onClose: () => void;
  onConfirm: (params: {
    paymentMethod: string;
    paymentCurrency: PaymentCurrency | string;
    amountUsdPaid: number;
    amountPagoMovilBs: number;
    amountPuntoVentaBs: number;
    amountTransferBs: number;
    paymentSplitsJson: string;
    tipUsd: number;
    tipPercent: number;
    noTip: boolean;
    referenceCode: string;
    customerName: string;
    customerPhone: string;
    tableOrDestination: string;
  }) => Promise<void>;
}> = ({
  title,
  totalUsd,
  exchangeRate,
  initialCustomerName,
  initialCustomerPhone,
  initialTable,
  onClose,
  onConfirm
}) => {
  const [editCustomerName, setEditCustomerName] = useState(initialCustomerName || 'Cliente');
  const [editCustomerPhone, setEditCustomerPhone] = useState(initialCustomerPhone || '');
  const [editTable, setEditTable] = useState(initialTable || 'Mesa 1');

  // Propina configurable
  const [noTip, setNoTip] = useState(false);
  const [tipPercentText, setTipPercentText] = useState('0');
  const [tipUsdText, setTipUsdText] = useState('0.00');

  const parsedTipUsd = noTip ? 0 : Math.max(0, parseFloat(tipUsdText) || 0);
  const parsedTipPercent = noTip ? 0 : Math.max(0, parseFloat(tipPercentText) || 0);
  const grandTotalUsd = totalUsd + parsedTipUsd;
  const grandTotalBs = grandTotalUsd * exchangeRate;

  // Moneda (Solo USD o Bolívares Bs) y Método Flexible
  const [currency, setCurrency] = useState<PaymentCurrency>('USD');
  const [method, setMethod] = useState<PaymentMethod>('USD_EFECTIVO');
  const [usdText, setUsdText] = useState(grandTotalUsd.toFixed(2));
  const [pmText, setPmText] = useState('0');
  const [pvText, setPvText] = useState('0');
  const [transferBsText, setTransferBsText] = useState('0');
  const [refCode, setRefCode] = useState('');
  const [saving, setSaving] = useState(false);

  const syncAmountsFor = (nextMethod: PaymentMethod, nextCurrency: PaymentCurrency, nextGrandUsd: number) => {
    const nextGrandBs = nextGrandUsd * exchangeRate;
    if (nextMethod === 'USD_EFECTIVO' || nextMethod === 'ZELLE') {
      setUsdText(nextGrandUsd.toFixed(2));
      setPmText('0');
      setPvText('0');
      setTransferBsText('0');
    } else if (nextMethod === 'PAGO_MOVIL') {
      setUsdText('0');
      setPmText(nextGrandBs.toFixed(2));
      setPvText('0');
      setTransferBsText('0');
    } else if (nextMethod === 'PUNTO_VENTA') {
      setUsdText('0');
      setPmText('0');
      setPvText(nextGrandBs.toFixed(2));
      setTransferBsText('0');
    } else if (nextMethod === 'TRANSFERENCIA') {
      if (nextCurrency === 'VES') {
        setUsdText('0');
        setPmText('0');
        setPvText('0');
        setTransferBsText(nextGrandBs.toFixed(2));
      } else {
        setUsdText(nextGrandUsd.toFixed(2));
        setPmText('0');
        setPvText('0');
        setTransferBsText('0');
      }
    }
  };

  const applyTipPercent = (pct: number) => {
    setNoTip(false);
    setTipPercentText(String(pct));
    const tipAmt = (totalUsd * pct) / 100;
    setTipUsdText(tipAmt.toFixed(2));
    syncAmountsFor(method, currency, totalUsd + tipAmt);
  };

  const handleTipUsdChange = (val: string) => {
    setNoTip(false);
    setTipUsdText(val);
    const num = parseFloat(val) || 0;
    const pct = totalUsd > 0 ? (num / totalUsd) * 100 : 0;
    setTipPercentText(pct.toFixed(1));
    syncAmountsFor(method, currency, totalUsd + Math.max(0, num));
  };

  const handleTipPercentInput = (val: string) => {
    setNoTip(false);
    setTipPercentText(val);
    const pct = Math.max(0, parseFloat(val) || 0);
    const tipAmt = (totalUsd * pct) / 100;
    setTipUsdText(tipAmt.toFixed(2));
    syncAmountsFor(method, currency, totalUsd + tipAmt);
  };

  const toggleNoTip = (checked: boolean) => {
    setNoTip(checked);
    if (checked) {
      setTipPercentText('0');
      setTipUsdText('0.00');
      syncAmountsFor(method, currency, totalUsd);
    }
  };

  const selectCurrency = (c: PaymentCurrency) => {
    setCurrency(c);
    if (c === 'VES') {
      const nextM: PaymentMethod = method === 'USD_EFECTIVO' || method === 'ZELLE' || method === 'MIXTO' ? 'PAGO_MOVIL' : method;
      setMethod(nextM);
      syncAmountsFor(nextM, c, grandTotalUsd);
    } else if (c === 'USD') {
      const nextM: PaymentMethod =
        method === 'PAGO_MOVIL' || method === 'PUNTO_VENTA' || method === 'MIXTO' ? 'USD_EFECTIVO' : method;
      setMethod(nextM);
      syncAmountsFor(nextM, c, grandTotalUsd);
    } else if (c === 'MIXTO') {
      setMethod('MIXTO');
    }
  };

  const selectMethod = (m: PaymentMethod) => {
    setMethod(m);
    let nextCurrency = currency;
    if (m === 'PAGO_MOVIL' || m === 'PUNTO_VENTA') nextCurrency = 'VES';
    else if (m === 'USD_EFECTIVO' || m === 'ZELLE') nextCurrency = 'USD';
    else if (m === 'MIXTO') nextCurrency = 'MIXTO';
    setCurrency(nextCurrency);
    syncAmountsFor(m, nextCurrency, grandTotalUsd);
  };

  const handleConfirm = async () => {
    if (saving) return;
    setSaving(true);
    try {
      const usdVal = parseFloat(usdText) || 0;
      const pmVal = parseFloat(pmText) || 0;
      const pvVal = parseFloat(pvText) || 0;
      const trVal = parseFloat(transferBsText) || 0;

      const splits: PaymentSplit[] = [];
      if (usdVal > 0) {
        splits.push({
          method: method === 'ZELLE' ? 'ZELLE' : method === 'TRANSFERENCIA' ? 'TRANSFERENCIA' : 'USD_EFECTIVO',
          currency: 'USD',
          amount: usdVal,
          equivalentUsd: usdVal,
          exchangeRateUsed: 1,
          reference: refCode.trim()
        });
      }
      if (pmVal > 0) {
        splits.push({
          method: 'PAGO_MOVIL',
          currency: 'VES',
          amount: pmVal,
          equivalentUsd: pmVal / exchangeRate,
          exchangeRateUsed: exchangeRate,
          reference: refCode.trim()
        });
      }
      if (pvVal > 0) {
        splits.push({
          method: 'PUNTO_VENTA',
          currency: 'VES',
          amount: pvVal,
          equivalentUsd: pvVal / exchangeRate,
          exchangeRateUsed: exchangeRate,
          reference: refCode.trim()
        });
      }
      if (trVal > 0) {
        splits.push({
          method: 'TRANSFERENCIA',
          currency: 'VES',
          amount: trVal,
          equivalentUsd: trVal / exchangeRate,
          exchangeRateUsed: exchangeRate,
          reference: refCode.trim()
        });
      }

      await onConfirm({
        paymentMethod: method,
        paymentCurrency: currency,
        amountUsdPaid: usdVal,
        amountPagoMovilBs: pmVal,
        amountPuntoVentaBs: pvVal,
        amountTransferBs: trVal,
        paymentSplitsJson: JSON.stringify(splits),
        tipUsd: parsedTipUsd,
        tipPercent: parsedTipPercent,
        noTip,
        referenceCode: refCode.trim(),
        customerName: editCustomerName.trim() || 'Cliente',
        customerPhone: editCustomerPhone.trim(),
        tableOrDestination: editTable.trim() || 'Mesa 1'
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" style={{ maxWidth: 660 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 style={{ margin: 0 }}>{title}</h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        {/* Datos editables de Cliente, Teléfono y Mesa al momento de cobrar */}
        <div className="card" style={{ background: 'var(--bg-subtle)', marginBottom: 12, padding: 10 }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 8 }}>
            <div>
              <label className="label">Cliente</label>
              <input
                className="input"
                value={editCustomerName}
                onChange={(e) => setEditCustomerName(e.target.value)}
                placeholder="Nombre del cliente"
              />
            </div>
            <div>
              <label className="label">Teléfono</label>
              <input
                className="input"
                type="tel"
                value={editCustomerPhone}
                onChange={(e) => setEditCustomerPhone(e.target.value)}
                placeholder="0414-0000000"
              />
            </div>
            <div>
              <label className="label">Mesa / Destino</label>
              <input
                className="input"
                value={editTable}
                onChange={(e) => setEditTable(e.target.value)}
                placeholder="Mesa 1 / Delivery"
              />
            </div>
          </div>
          <div style={{ display: 'flex', gap: 5, flexWrap: 'wrap', marginTop: 8 }}>
            {TABLE_PRESETS.map((preset) => (
              <button
                key={preset}
                type="button"
                className={`chip ${editTable.toLowerCase() === preset.toLowerCase() ? 'active' : ''}`}
                style={{ fontSize: 10.5, padding: '3px 8px' }}
                onClick={() => setEditTable(preset)}
              >
                {preset}
              </button>
            ))}
          </div>
        </div>

        {/* Resumen Consumo + Propina + Total */}
        <div className="card" style={{ background: 'var(--bg-surface)', marginBottom: 12 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, color: 'var(--text-soft)' }}>
            <span>Consumo Neto:</span>
            <strong>${totalUsd.toFixed(2)} USD</strong>
          </div>
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              fontSize: 13,
              color: noTip ? 'var(--text-muted)' : 'var(--green-text)',
              marginTop: 4
            }}
          >
            <span>Propina {noTip ? '(No dejó)' : `(${parsedTipPercent.toFixed(0)}%)`}:</span>
            <strong>+${parsedTipUsd.toFixed(2)} USD</strong>
          </div>
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              fontWeight: 900,
              fontSize: 18,
              marginTop: 6,
              borderTop: '1px solid var(--border-dark)',
              paddingTop: 6
            }}
          >
            <span>Total a Cobrar:</span>
            <span>${grandTotalUsd.toFixed(2)} USD</span>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--amber-text)', fontWeight: 800, fontSize: 13.5 }}>
            <span>Equivalente en Bolívares:</span>
            <span>{grandTotalBs.toFixed(2)} Bs</span>
          </div>
        </div>

        {/* Sección Propina Configurable */}
        <div className="card" style={{ background: 'var(--bg-subtle)', marginBottom: 12, padding: 12 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8, flexWrap: 'wrap', gap: 6 }}>
            <span className="label" style={{ margin: 0, color: 'var(--green-text)' }}>💚 Propina (Opcional y Configurable)</span>
            <label
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: 6,
                fontSize: 12.5,
                cursor: 'pointer',
                color: noTip ? 'var(--red-text)' : 'var(--text-soft)'
              }}
            >
              <input type="checkbox" checked={noTip} onChange={(e) => toggleNoTip(e.target.checked)} />
              No dejó propina
            </label>
          </div>

          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 8 }}>
            {[0, 5, 10, 15].map((pct) => (
              <button
                key={pct}
                type="button"
                className={`chip ${!noTip && Math.round(parsedTipPercent) === pct && pct > 0 ? 'active' : ''}`}
                onClick={() => applyTipPercent(pct)}
              >
                {pct === 0 ? 'Limpiar ($0)' : `${pct}% ($${((totalUsd * pct) / 100).toFixed(2)})`}
              </button>
            ))}
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
            <div>
              <label className="label">Porcentaje (%)</label>
              <input
                className="input"
                type="number"
                step="0.5"
                min="0"
                disabled={noTip}
                value={tipPercentText}
                onChange={(e) => handleTipPercentInput(e.target.value)}
              />
            </div>
            <div>
              <label className="label">Monto Exacto Propina ($ USD)</label>
              <input
                className="input"
                type="number"
                step="0.25"
                min="0"
                disabled={noTip}
                value={tipUsdText}
                onChange={(e) => handleTipUsdChange(e.target.value)}
              />
            </div>
          </div>
        </div>

        {/* Selector de Moneda (Solo USD o Bolívares Bs) */}
        <div className="label">Moneda (Dólares USD o Bolívares Bs)</div>
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 10 }}>
          {(['USD', 'VES', 'MIXTO'] as PaymentCurrency[]).map((c) => (
            <button
              key={c}
              type="button"
              className={`chip ${currency === c ? 'active' : ''}`}
              onClick={() => selectCurrency(c)}
            >
              {c === 'USD' ? 'Dólares ($ USD)' : c === 'VES' ? 'Bolívares (Bs)' : 'Mixto ($ + Bs)'}
            </button>
          ))}
        </div>

        {/* Métodos de Pago Flexibles */}
        <div className="label">Método de Pago</div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(130px, 1fr))', gap: 6, marginBottom: 12 }}>
          {(
            [
              ['USD_EFECTIVO', '💵 Efectivo $'],
              ['PAGO_MOVIL', '📱 Pago Móvil (Bs)'],
              ['PUNTO_VENTA', '💳 Punto Venta (Bs)'],
              ['TRANSFERENCIA', '🏦 Transferencia'],
              ['ZELLE', '💠 Zelle ($)'],
              ['MIXTO', '🔄 Pago Mixto ($ + Bs)']
            ] as Array<[PaymentMethod, string]>
          ).map(([m, label]) => (
            <button
              key={m}
              type="button"
              className={`btn btn-sm ${method === m ? 'btn-primary' : 'btn-surface'}`}
              onClick={() => selectMethod(m)}
            >
              {label}
            </button>
          ))}
        </div>

        {/* Campos dinámicos por método/moneda (Solo USD y Bs) */}
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 8, marginBottom: 12 }}>
          {(method === 'USD_EFECTIVO' || method === 'ZELLE' || method === 'MIXTO' || (method === 'TRANSFERENCIA' && currency !== 'VES')) && (
            <div>
              <label className="label">{method === 'ZELLE' ? 'Zelle ($ USD)' : 'Efectivo ($ USD)'}</label>
              <input className="input" type="number" step="0.01" value={usdText} onChange={(e) => setUsdText(e.target.value)} />
            </div>
          )}
          {(method === 'PAGO_MOVIL' || method === 'MIXTO') && (
            <div>
              <label className="label">Pago Móvil (Bs)</label>
              <input className="input" type="number" step="0.01" value={pmText} onChange={(e) => setPmText(e.target.value)} />
            </div>
          )}
          {(method === 'PUNTO_VENTA' || method === 'MIXTO') && (
            <div>
              <label className="label">Punto Venta (Bs)</label>
              <input className="input" type="number" step="0.01" value={pvText} onChange={(e) => setPvText(e.target.value)} />
            </div>
          )}
          {((method === 'TRANSFERENCIA' && currency === 'VES') || method === 'MIXTO') && (
            <div>
              <label className="label">Transferencia (Bs)</label>
              <input
                className="input"
                type="number"
                step="0.01"
                value={transferBsText}
                onChange={(e) => setTransferBsText(e.target.value)}
              />
            </div>
          )}
        </div>

        <div style={{ marginBottom: 14 }}>
          <label className="label">Referencia / Lote / Nota de Pago (opcional)</label>
          <input
            className="input"
            value={refCode}
            onChange={(e) => setRefCode(e.target.value)}
            placeholder="Ej. Ref 482910 o Banco Banesco"
          />
        </div>

        <button
          type="button"
          className="btn btn-green"
          style={{ width: '100%', height: 48 }}
          disabled={saving}
          onClick={handleConfirm}
        >
          ✓ Confirmar Cobro (${grandTotalUsd.toFixed(2)}) e Imprimir Factura
        </button>
      </div>
    </div>
  );
};

const EditOpenOrderModal: React.FC<{
  order: OrderDoc;
  menuItems: MenuItemDoc[];
  supplies: SupplyDoc[];
  exchangeRate: number;
  onClose: () => void;
  onCancelOrder: () => Promise<void>;
  onSave: (
    updatedItems: CartOrderItem[],
    newlyAdded: CartOrderItem[],
    notes: string,
    orderMeta: { customerName: string; customerPhone: string; tableOrDestination: string },
    removedItems: CartOrderItem[]
  ) => Promise<void>;
}> = ({ order, menuItems, supplies, exchangeRate, onClose, onCancelOrder, onSave }) => {
  const [items, setItems] = useState<CartOrderItem[]>(() => parseCartItems(order.itemsJson));
  const [newlyAdded, setNewlyAdded] = useState<CartOrderItem[]>([]);
  const [removedItems, setRemovedItems] = useState<CartOrderItem[]>([]);
  const [notes, setNotes] = useState(order.notes || '');
  const [editCustomerName, setEditCustomerName] = useState(order.customerName || 'Cliente');
  const [editCustomerPhone, setEditCustomerPhone] = useState(order.customerPhone || '');
  const [editTable, setEditTable] = useState(order.tableOrDestination || 'Mesa 1');
  const [addCategory, setAddCategory] = useState('Todas');
  const [selectedDishId, setSelectedDishId] = useState(menuItems[0]?.id || '');
  const [customizingNewDish, setCustomizingNewDish] = useState<MenuItemDoc | null>(null);
  const [editingItemIdx, setEditingItemIdx] = useState<number | null>(null);

  const newTotalUsd = items.reduce((s, i) => s + i.priceUsd * i.quantity, 0);

  const quickDishes = useMemo(() => {
    if (addCategory === 'Todas') return menuItems.filter((m) => m.isAvailable !== false);
    return menuItems.filter(
      (m) => m.isAvailable !== false && m.category.toLowerCase() === addCategory.toLowerCase()
    );
  }, [menuItems, addCategory]);

  const appendNewCartItem = (newItem: CartOrderItem) => {
    const normalizeFlavors = (list?: SelectedFlavorOption[]) =>
      (list || [])
        .filter((f) => f.count > 0)
        .map((f) => `${f.name.trim().toLowerCase()}:${f.count}:${f.supplyId || ''}`)
        .sort()
        .join('|');

    setItems((prev) => {
      const existingIdx = prev.findIndex(
        (p) =>
          p.menuItemId === newItem.menuItemId &&
          p.dishName === newItem.dishName &&
          p.priceUsd === newItem.priceUsd &&
          (p.specialInstructions || '').trim().toLowerCase() === (newItem.specialInstructions || '').trim().toLowerCase() &&
          JSON.stringify(p.excludedIngredientNames || []) === JSON.stringify(newItem.excludedIngredientNames || []) &&
          JSON.stringify(p.selectedExtras || []) === JSON.stringify(newItem.selectedExtras || []) &&
          normalizeFlavors(p.selectedFlavors) === normalizeFlavors(newItem.selectedFlavors)
      );
      if (existingIdx >= 0) {
        const copy = [...prev];
        copy[existingIdx] = { ...copy[existingIdx], quantity: copy[existingIdx].quantity + newItem.quantity };
        return copy;
      }
      return [...prev, newItem];
    });
    setNewlyAdded((prev) => [...prev, newItem]);
  };

  const addDishUnit = (dish: MenuItemDoc) => {
    if (dish.isConfigurableOptions) {
      setCustomizingNewDish(dish);
      return;
    }
    appendNewCartItem({
      menuItemId: dish.id,
      dishName: dish.name,
      quantity: 1,
      priceUsd: dish.priceUsd,
      excludedIngredientNames: [],
      specialInstructions: 'Adición a cuenta abierta'
    });
  };

  const incrementItemQty = (idx: number) => {
    const target = items[idx];
    if (!target) return;
    setItems((prev) => prev.map((it, i) => (i === idx ? { ...it, quantity: it.quantity + 1 } : it)));
    setNewlyAdded((prev) => [...prev, { ...target, quantity: 1 }]);
  };

  const decrementItemQty = (idx: number) => {
    const target = items[idx];
    if (!target) return;
    setRemovedItems((prev) => [...prev, { ...target, quantity: 1 }]);
    if (target.quantity <= 1) {
      setItems((prev) => prev.filter((_, i) => i !== idx));
    } else {
      setItems((prev) => prev.map((it, i) => (i === idx ? { ...it, quantity: it.quantity - 1 } : it)));
    }
  };

  const removeEntireItem = (idx: number) => {
    const target = items[idx];
    if (!target) return;
    setRemovedItems((prev) => [...prev, target]);
    setItems((prev) => prev.filter((_, i) => i !== idx));
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" style={{ maxWidth: 680 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 style={{ margin: 0 }}>Editar Cuenta Abierta #{order.orderNumber}</h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        {/* Edición de Cliente, Teléfono y Mesa */}
        <div className="card" style={{ background: '#1e1e26', marginBottom: 12, padding: 10 }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 8 }}>
            <div>
              <label className="label">Cliente</label>
              <input
                className="input"
                value={editCustomerName}
                onChange={(e) => setEditCustomerName(e.target.value)}
                placeholder="Nombre"
              />
            </div>
            <div>
              <label className="label">Teléfono</label>
              <input
                className="input"
                type="tel"
                value={editCustomerPhone}
                onChange={(e) => setEditCustomerPhone(e.target.value)}
                placeholder="0414-0000000"
              />
            </div>
            <div>
              <label className="label">Mesa / Destino</label>
              <input
                className="input"
                value={editTable}
                onChange={(e) => setEditTable(e.target.value)}
                placeholder="Mesa 1 / Delivery"
              />
            </div>
          </div>
          <div style={{ display: 'flex', gap: 5, flexWrap: 'wrap', marginTop: 8 }}>
            {TABLE_PRESETS.map((preset) => (
              <button
                key={preset}
                type="button"
                className={`chip ${editTable.toLowerCase() === preset.toLowerCase() ? 'active' : ''}`}
                style={{ fontSize: 10.5, padding: '3px 8px' }}
                onClick={() => setEditTable(preset)}
              >
                {preset}
              </button>
            ))}
          </div>
        </div>

        {/* Lista de platos actuales con + / - y eliminar (restaura inventario) */}
        <div className="label">Platos y Bebidas en la Cuenta ({items.length}) — eliminar devuelve insumos al stock</div>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 6, maxHeight: 200, overflowY: 'auto', marginBottom: 12 }}>
          {items.map((it, idx) => (
            <div
              key={idx}
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                background: '#25252d',
                padding: 8,
                borderRadius: 8,
                gap: 8
              }}
            >
              <div style={{ flex: 1 }}>
                <div style={{ fontWeight: 700, fontSize: 13 }}>
                  {it.dishName}
                  {it.requiredFlavorUnits && it.selectedFlavors?.some((f) => f.count > 0)
                    ? ` (${it.requiredFlavorUnits} uds)`
                    : ''}
                </div>
                {it.selectedFlavors && it.selectedFlavors.some((f) => f.count > 0) && (
                  <div style={{ fontSize: 11, color: '#fbbf24', fontWeight: 700 }}>
                    {formatSelectedFlavorsLines(it.selectedFlavors).join(' / ')}
                  </div>
                )}
                {it.excludedIngredientNames?.length > 0 && (
                  <div style={{ fontSize: 10.5, color: '#fca5a5' }}>
                    SIN: {it.excludedIngredientNames.join(', ')}
                  </div>
                )}
                {it.selectedExtras && it.selectedExtras.length > 0 && (
                  <div style={{ fontSize: 10.5, color: '#93c5fd', fontWeight: 700 }}>
                    + Extras: {it.selectedExtras.map((e) => e.name).join(', ')}
                  </div>
                )}
                {it.specialInstructions && (
                  <div style={{ fontSize: 10.5, color: '#fde047' }}>
                    👉 {it.specialInstructions}
                  </div>
                )}
                <div style={{ fontSize: 11.5, color: '#ffb300' }}>
                  ${it.priceUsd.toFixed(2)} c/u • Subtotal: ${(it.priceUsd * it.quantity).toFixed(2)}
                </div>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                {menuItems.some((m) => m.id === it.menuItemId) && (
                  <button
                    type="button"
                    className="btn btn-sm btn-surface"
                    onClick={() => setEditingItemIdx(idx)}
                    title="Quitar o agregar ingredientes / extras de este plato"
                  >
                    <SlidersHorizontal size={13} color="#38bdf8" />
                  </button>
                )}
                <button type="button" className="btn btn-sm btn-surface" onClick={() => decrementItemQty(idx)}>
                  <Minus size={13} />
                </button>
                <span style={{ fontWeight: 900, minWidth: 20, textAlign: 'center' }}>{it.quantity}</span>
                <button type="button" className="btn btn-sm btn-surface" onClick={() => incrementItemQty(idx)}>
                  <Plus size={13} />
                </button>
                <button
                  type="button"
                  className="btn btn-sm btn-danger-outline"
                  onClick={() => removeEntireItem(idx)}
                  title="Eliminar plato y devolver stock"
                >
                  <Trash2 size={13} />
                </button>
              </div>
            </div>
          ))}
        </div>

        {/* Agregar rápido por categorías o selector */}
        <div className="label">Agregar Platos o Bebidas Adicionales</div>
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 8 }}>
          {CATEGORIES.map((c) => (
            <button
              key={c}
              type="button"
              className={`chip ${addCategory === c ? 'active' : ''}`}
              style={{ fontSize: 11, padding: '4px 9px' }}
              onClick={() => setAddCategory(c)}
            >
              {c}
            </button>
          ))}
        </div>
        <div style={{ display: 'flex', gap: 6, overflowX: 'auto', paddingBottom: 6, marginBottom: 8 }}>
          {quickDishes.map((dish) => (
            <button
              key={dish.id}
              type="button"
              className="chip"
              style={{ whiteSpace: 'nowrap', borderColor: '#38bdf8', color: '#e0f2fe' }}
              onClick={() => addDishUnit(dish)}
            >
              + {dish.name} (${dish.priceUsd.toFixed(2)})
            </button>
          ))}
        </div>

        <div style={{ display: 'flex', gap: 8, marginBottom: 12, flexWrap: 'wrap' }}>
          <select className="select" style={{ flex: 1 }} value={selectedDishId} onChange={(e) => setSelectedDishId(e.target.value)}>
            {menuItems.map((m) => (
              <option key={m.id} value={m.id}>
                {m.name} (${m.priceUsd.toFixed(2)})
              </option>
            ))}
          </select>
          <button
            type="button"
            className="btn btn-surface"
            onClick={() => {
              const dish = menuItems.find((m) => m.id === selectedDishId);
              if (dish) setCustomizingNewDish(dish);
            }}
          >
            <SlidersHorizontal size={15} /> Personalizar
          </button>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => {
              const dish = menuItems.find((m) => m.id === selectedDishId);
              if (dish) addDishUnit(dish);
            }}
          >
            <Plus size={16} /> Añadir
          </button>
        </div>

        <div style={{ marginBottom: 14 }}>
          <label className="label">Observaciones de la cuenta</label>
          <input className="input" value={notes} onChange={(e) => setNotes(e.target.value)} />
        </div>

        <div style={{ display: 'flex', justifyContent: 'space-between', fontWeight: 900, marginBottom: 14 }}>
          <span>Nuevo Total:</span>
          <span style={{ color: '#ffb300' }}>
            ${newTotalUsd.toFixed(2)} ({(newTotalUsd * exchangeRate).toFixed(2)} Bs)
          </span>
        </div>

        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-danger-outline"
            onClick={() => {
              if (window.confirm(`¿Cancelar el pedido #${order.orderNumber} y devolver sus insumos al stock?`)) {
                void onCancelOrder();
              }
            }}
          >
            <Trash2 size={15} /> Cancelar Pedido (Restaurar Stock)
          </button>
          <button
            type="button"
            className="btn btn-green"
            style={{ flex: 1, height: 46 }}
            disabled={items.length === 0}
            onClick={() =>
              onSave(
                items,
                newlyAdded,
                notes,
                {
                  customerName: editCustomerName.trim() || 'Cliente',
                  customerPhone: editCustomerPhone.trim(),
                  tableOrDestination: editTable.trim() || 'Mesa 1'
                },
                removedItems
              )
            }
          >
            Guardar Cambios y Notificar a Cocina
          </button>
        </div>
      </div>

      {customizingNewDish && (
        <CustomizeDishModal
          dish={customizingNewDish}
          supplies={supplies}
          exchangeRate={exchangeRate}
          onClose={() => setCustomizingNewDish(null)}
          onConfirm={(itemsToAdd) => {
            itemsToAdd.forEach((it) => appendNewCartItem(it));
            setCustomizingNewDish(null);
          }}
        />
      )}

      {editingItemIdx !== null && items[editingItemIdx] && (() => {
        const prevItem = items[editingItemIdx];
        const linkedDish = menuItems.find((m) => m.id === prevItem.menuItemId);
        if (!linkedDish) return null;
        return (
          <CustomizeDishModal
            dish={linkedDish}
            supplies={supplies}
            exchangeRate={exchangeRate}
            initialCartItem={prevItem}
            onClose={() => setEditingItemIdx(null)}
            onConfirm={(updatedList) => {
              const updated = updatedList[0];
              if (!updated) return;
              // Restituir insumos del ítem anterior y descontar los del ítem actualizado
              setRemovedItems((prev) => [...prev, prevItem]);
              setNewlyAdded((prev) => [...prev, updated]);
              setItems((prev) => prev.map((it, i) => (i === editingItemIdx ? updated : it)));
              setEditingItemIdx(null);
            }}
          />
        );
      })()}
    </div>
  );
};

const OrderDetailModal: React.FC<{
  order: OrderDoc;
  canBill: boolean;
  onClose: () => void;
  onReprintReceipt: () => void;
  onPrintKitchen: () => void;
  onSendReceiptToPc: () => void;
  onSendKitchenToPc: () => void;
  onEdit: () => void;
  onCheckout: () => void;
  onCancelRestore: () => Promise<void>;
}> = ({
  order,
  canBill,
  onClose,
  onReprintReceipt,
  onPrintKitchen,
  onSendReceiptToPc,
  onSendKitchenToPc,
  onEdit,
  onCheckout,
  onCancelRestore
}) => {
  const items = useMemo(() => parseCartItems(order.itemsJson), [order.itemsJson]);
  const totalWithTipUsd = (order.totalUsd || 0) + (order.tipUsd || 0);
  const totalWithTipBs = (order.totalBs || 0) + (order.tipBs || 0);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" style={{ maxWidth: 620 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <div>
            <h3 style={{ margin: 0 }}>
              {order.isPaid ? `✅ Cuenta Pagada #${order.orderNumber}` : `⏳ Cuenta Abierta #${order.orderNumber}`}
            </h3>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
              {new Date(order.timestamp).toLocaleString('es-VE')} • Atendido por: {order.createdBy || 'Sistema'}
            </div>
          </div>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <div className="card" style={{ background: 'var(--bg-subtle)', marginBottom: 12, padding: 12 }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 8, fontSize: 13 }}>
            <div>
              <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Mesa / Destino</div>
              <strong style={{ color: 'var(--amber-text)' }}>{order.tableOrDestination || 'Mesa'}</strong>
            </div>
            <div>
              <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Cliente</div>
              <strong>{order.customerName || 'Cliente'}</strong>
            </div>
            <div>
              <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>Teléfono</div>
              <strong style={{ color: 'var(--blue-text)' }}>{order.customerPhone || 'No anotado'}</strong>
            </div>
          </div>
        </div>

        <div className="label">Platos y Consumos ({items.length})</div>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 6, maxHeight: 220, overflowY: 'auto', marginBottom: 12 }}>
          {items.map((it, idx) => (
            <div key={idx} style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-dark)', padding: '8px 10px', borderRadius: 8 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontWeight: 700, fontSize: 13 }}>
                <span>
                  {it.quantity}x {it.dishName}
                  {it.requiredFlavorUnits && it.selectedFlavors?.some((f) => f.count > 0)
                    ? ` (${it.requiredFlavorUnits} uds)`
                    : ''}
                </span>
                <span style={{ color: 'var(--amber-text)' }}>${(it.priceUsd * it.quantity).toFixed(2)}</span>
              </div>
              {it.selectedFlavors && it.selectedFlavors.some((f) => f.count > 0) && (
                <div style={{ fontSize: 11.5, color: 'var(--amber-text)', fontWeight: 700, marginTop: 3 }}>
                  {formatSelectedFlavorsLines(it.selectedFlavors).join(' / ')}
                </div>
              )}
              {it.excludedIngredientNames?.length > 0 && (
                <div style={{ fontSize: 11, color: 'var(--red-text)', marginTop: 2 }}>
                  ⚠️ SIN: {it.excludedIngredientNames.join(', ').toUpperCase()}
                </div>
              )}
              {it.selectedExtras && it.selectedExtras.length > 0 && (
                <div style={{ fontSize: 11, color: 'var(--blue-text)', fontWeight: 700, marginTop: 2 }}>
                  ➕ EXTRAS: {it.selectedExtras.map((e) => e.name).join(', ')}
                </div>
              )}
              {it.specialInstructions && (
                <div style={{ fontSize: 11, color: 'var(--yellow-text)', marginTop: 2 }}>👉 {it.specialInstructions}</div>
              )}
            </div>
          ))}
        </div>

        {order.notes && (
          <div style={{ background: 'var(--note-bg)', border: '1px solid rgba(245, 158, 11, 0.35)', padding: 8, borderRadius: 8, fontSize: 12, color: 'var(--note-text)', marginBottom: 12 }}>
            Observación: {order.notes}
          </div>
        )}

        <div className="card" style={{ background: 'var(--bg-subtle)', marginBottom: 14, padding: 12 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
            <span>Consumo Neto:</span>
            <strong>${order.totalUsd.toFixed(2)} USD</strong>
          </div>
          {(order.tipUsd || 0) > 0 && (
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, color: 'var(--green-text)', marginTop: 4 }}>
              <span>Propina ({order.tipPercent?.toFixed(0) || 0}%):</span>
              <strong>+${(order.tipUsd || 0).toFixed(2)} USD</strong>
            </div>
          )}
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              fontSize: 17,
              fontWeight: 900,
              marginTop: 6,
              paddingTop: 6,
              borderTop: '1px solid var(--border-dark)'
            }}
          >
            <span>Total {order.isPaid ? 'Pagado' : 'a Cobrar'}:</span>
            <span style={{ color: 'var(--amber-text)' }}>
              ${totalWithTipUsd.toFixed(2)} ({totalWithTipBs.toFixed(0)} Bs)
            </span>
          </div>
          {order.isPaid && (
            <div style={{ fontSize: 12, color: 'var(--text-soft)', marginTop: 6 }}>
              Método: <strong>{formatPaymentMethodLabel(order.paymentMethod, order.paymentCurrency)}</strong>
              {order.referenceCode ? ` • Ref: ${order.referenceCode}` : ''}
            </div>
          )}
        </div>

        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-surface btn-sm" onClick={onPrintKitchen}>
            <Printer size={14} /> Comanda Cocina
          </button>
          <button type="button" className="btn btn-surface btn-sm" onClick={onReprintReceipt}>
            <Printer size={14} color="var(--blue-text)" /> Factura Local
          </button>
          <button
            type="button"
            className="btn btn-blue btn-sm"
            data-testid="detail_send_kitchen_pc_btn"
            onClick={onSendKitchenToPc}
          >
            <Monitor size={14} /> Comanda (PC 15tu2)
          </button>
          <button
            type="button"
            className="btn btn-blue btn-sm"
            data-testid="detail_send_receipt_pc_btn"
            onClick={onSendReceiptToPc}
          >
            <Monitor size={14} /> Imprimir (vía PC / 15tu2)
          </button>
          {!order.isPaid && (
            <>
              <button type="button" className="btn btn-surface btn-sm" onClick={onEdit}>
                <Edit3 size={14} color="var(--blue-text)" /> Editar
              </button>
              <button type="button" className="btn btn-primary btn-sm" disabled={!canBill} onClick={onCheckout}>
                <CreditCard size={14} /> Cobrar
              </button>
            </>
          )}
          {order.status !== 'CANCELADO' && (
            <button
              type="button"
              className="btn btn-danger-outline btn-sm"
              onClick={() => {
                if (window.confirm(`¿Cancelar pedido #${order.orderNumber} y restaurar insumos al inventario?`)) {
                  void onCancelRestore();
                }
              }}
            >
              <Trash2 size={14} /> Cancelar (Restaurar Stock)
            </button>
          )}
        </div>
      </div>
    </div>
  );
};

const CustomersDirectoryModal: React.FC<{
  customers: CustomerDoc[];
  initialName: string;
  initialPhone: string;
  initialTable: string;
  onClose: () => void;
  onSelect: (customer: CustomerDoc) => void;
  onSave: (customer: CustomerDoc) => Promise<void>;
  onDelete: (customerId: string) => Promise<void>;
}> = ({ customers, initialName, initialPhone, initialTable, onClose, onSelect, onSave, onDelete }) => {
  const [searchQuery, setSearchQuery] = useState('');
  const [showAddForm, setShowAddForm] = useState(false);
  const [editingCustomer, setEditingCustomer] = useState<CustomerDoc | null>(null);
  const [formName, setFormName] = useState(initialName);
  const [formPhone, setFormPhone] = useState(initialPhone);
  const [formTable, setFormTable] = useState(initialTable || 'Mesa 1');
  const [formNotes, setFormNotes] = useState('');

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return customers;
    return customers.filter(
      (c) =>
        c.name.toLowerCase().includes(q) ||
        c.phone.toLowerCase().includes(q) ||
        c.lastTableOrDestination.toLowerCase().includes(q)
    );
  }, [customers, searchQuery]);

  const openNewForm = () => {
    setEditingCustomer(null);
    setFormName(initialName);
    setFormPhone(initialPhone);
    setFormTable(initialTable || 'Mesa 1');
    setFormNotes('');
    setShowAddForm(true);
  };

  const openEditForm = (cust: CustomerDoc) => {
    setEditingCustomer(cust);
    setFormName(cust.name);
    setFormPhone(cust.phone);
    setFormTable(cust.lastTableOrDestination || 'Mesa 1');
    setFormNotes(cust.notes || '');
    setShowAddForm(true);
  };

  const handleSaveForm = async () => {
    if (!formName.trim() && !formPhone.trim()) return;
    const now = Date.now();
    await onSave({
      id: editingCustomer?.id || '',
      name: formName.trim() || `Cliente ${formPhone.trim()}`,
      phone: formPhone.trim(),
      lastTableOrDestination: formTable.trim() || 'Mesa 1',
      notes: formNotes.trim(),
      totalOrders: editingCustomer?.totalOrders || 0,
      visitCount: editingCustomer?.visitCount || 0,
      totalSpentUsd: editingCustomer?.totalSpentUsd || 0,
      lastVisitAt: editingCustomer?.lastVisitAt || now,
      createdAt: editingCustomer?.createdAt || now
    });
    setShowAddForm(false);
    setEditingCustomer(null);
    setFormName('');
    setFormPhone('');
    setFormNotes('');
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" style={{ maxWidth: 660 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <div>
            <h3 style={{ margin: 0 }}>Directorio de Clientes ({customers.length})</h3>
            <div style={{ fontSize: 11.5, color: '#38bdf8' }}>
              Sincronizado con la nube — busca, registra o edita nombre, teléfono y mesa
            </div>
          </div>
          <div style={{ display: 'flex', gap: 6 }}>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => (showAddForm && !editingCustomer ? setShowAddForm(false) : openNewForm())}
            >
              <UserPlus size={14} /> Nuevo
            </button>
            <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
              <X size={16} />
            </button>
          </div>
        </div>

        {showAddForm && (
          <div className="card" style={{ background: '#24242d', marginBottom: 12 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
              <span style={{ fontWeight: 800, fontSize: 13, color: '#ffb300' }}>
                {editingCustomer ? `Editar Cliente: ${editingCustomer.name}` : 'Registrar Cliente en el Sistema'}
              </span>
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={() => {
                  setShowAddForm(false);
                  setEditingCustomer(null);
                }}
              >
                <X size={13} />
              </button>
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: 8, marginBottom: 8 }}>
              <input
                className="input"
                placeholder="Nombre completo"
                value={formName}
                onChange={(e) => setFormName(e.target.value)}
              />
              <input
                className="input"
                type="tel"
                placeholder="Teléfono (0414...)"
                value={formPhone}
                onChange={(e) => setFormPhone(e.target.value)}
              />
              <input
                className="input"
                placeholder="Mesa habitual / Delivery"
                value={formTable}
                onChange={(e) => setFormTable(e.target.value)}
              />
            </div>
            <div style={{ display: 'flex', gap: 8 }}>
              <input
                className="input"
                placeholder="Notas o preferencias (opcional)"
                value={formNotes}
                onChange={(e) => setFormNotes(e.target.value)}
              />
              <button type="button" className="btn btn-green" onClick={handleSaveForm}>
                {editingCustomer ? 'Actualizar' : 'Guardar'}
              </button>
            </div>
          </div>
        )}

        <div style={{ position: 'relative', marginBottom: 12 }}>
          <Search size={14} style={{ position: 'absolute', left: 10, top: 12, color: '#9ca3af' }} />
          <input
            className="input"
            style={{ paddingLeft: 30 }}
            placeholder="Buscar cliente por nombre, teléfono o mesa..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: 8, maxHeight: '48vh', overflowY: 'auto' }}>
          {filtered.length === 0 ? (
            <div style={{ textAlign: 'center', color: '#9ca3af', padding: 28, fontSize: 13 }}>
              {customers.length === 0
                ? 'Aún no hay clientes registrados. Se guardan automáticamente al tomar pedidos con nombre o teléfono.'
                : 'No se encontraron coincidencias.'}
            </div>
          ) : (
            filtered.map((cust) => (
              <div
                key={cust.id}
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  background: '#25252d',
                  padding: '10px 12px',
                  borderRadius: 10,
                  gap: 10
                }}
              >
                <div style={{ flex: 1 }}>
                  <div style={{ fontWeight: 800, fontSize: 14 }}>{cust.name}</div>
                  {cust.phone && (
                    <div style={{ fontSize: 12, color: '#38bdf8', fontWeight: 700 }}>📞 {cust.phone}</div>
                  )}
                  <div style={{ fontSize: 11.5, color: '#9ca3af' }}>
                    {getEffectiveCustomerVisits(cust)} visitas • Mesa: {cust.lastTableOrDestination || 'N/A'} •{' '}
                    {cust.totalOrders} pedidos (${cust.totalSpentUsd.toFixed(2)})
                  </div>
                  {cust.notes && <div style={{ fontSize: 11.5, color: '#fde047' }}>Nota: {cust.notes}</div>}
                </div>
                <div style={{ display: 'flex', gap: 6 }}>
                  <button type="button" className="btn btn-green btn-sm" onClick={() => onSelect(cust)}>
                    Usar
                  </button>
                  <button
                    type="button"
                    className="btn btn-surface btn-sm"
                    onClick={() => openEditForm(cust)}
                    title="Editar nombre, teléfono o mesa del cliente"
                  >
                    <Edit3 size={13} color="#38bdf8" />
                  </button>
                  <button
                    type="button"
                    className="btn btn-danger-outline btn-sm"
                    onClick={() => onDelete(cust.id)}
                    title="Eliminar cliente"
                  >
                    <Trash2 size={13} />
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
