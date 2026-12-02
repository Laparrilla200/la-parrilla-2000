export type AppScreen =
  | 'POS'
  | 'KITCHEN'
  | 'INVENTORY'
  | 'HOUSE_CONSUMPTION'
  | 'CLOSURES'
  | 'MENU_ADMIN'
  | 'AI_ASSISTANT'
  | 'SETTINGS';

export type PaperWidth = 58 | 80;

export type OrderStatus = 'EN_COCINA' | 'LISTO' | 'ENTREGADO' | 'CANCELADO';

export type PaymentCurrency = 'USD' | 'VES' | 'MIXTO';

export type PaymentMethod =
  | 'USD_EFECTIVO'
  | 'PAGO_MOVIL'
  | 'PUNTO_VENTA'
  | 'TRANSFERENCIA'
  | 'ZELLE'
  | 'MIXTO'
  | 'PENDIENTE';

export interface PaymentSplit {
  method: string;
  currency: PaymentCurrency | string;
  amount: number;
  equivalentUsd: number;
  exchangeRateUsed: number;
  reference?: string;
}

export interface SystemUserDoc {
  id: string;
  username: string;
  password: string;
  displayName: string;
  role: 'ADMIN' | 'STAFF' | string;
  createdAt: number;
  isActive: boolean;
  // Permisos App Móvil
  canUsePosApp: boolean;
  canUseKitchenApp: boolean;
  canUseBillingApp: boolean;
  canUseInventoryApp: boolean;
  canUseClosuresApp: boolean;
  canUseMenuApp: boolean;
  canUseSettingsApp: boolean;
  // Permisos PC / Web
  canAccessPc: boolean;
  canUsePosPc: boolean;
  canUseKitchenPc: boolean;
  canUseBillingPc: boolean;
  canUseInventoryPc: boolean;
  canUseReportsPc: boolean;
  alarmSoundEnabled?: boolean;
}

export interface SupplyDoc {
  id: string;
  name: string;
  currentStock: number;
  minStockThreshold: number;
  unit: string;
  costUsd: number;
  recommendedRestock: number;
  outOfStock?: boolean;
}

export interface IngredientRequirement {
  supplyId: string;
  supplyName: string;
  quantityRequired: number;
  unit: string;
  isRemovable: boolean;
}

export interface MenuItemExtra {
  name: string;
  priceUsd: number;
  supplyId?: string;
  supplyName?: string;
  quantityRequired?: number;
  unit?: string;
}

export interface MenuItemFlavorOption {
  name: string;
  supplyId: string;
  supplyName: string;
  quantityRequired: number;
  unit: string;
}

export interface SelectedFlavorOption {
  name: string;
  count: number;
  supplyId: string;
  supplyName: string;
  quantityRequired: number;
  unit: string;
}

export interface FlavorOptionAvailability {
  option: MenuItemFlavorOption;
  supply?: SupplyDoc;
  isAvailable: boolean;
  maxUnits: number;
}

export interface MenuItemDoc {
  id: string;
  name: string;
  description: string;
  category: string;
  priceUsd: number;
  isAvailable: boolean;
  ingredientsJson: string;
  extrasJson: string;
  isConfigurableOptions?: boolean;
  requiredOptionUnits?: number;
  flavorOptionsJson?: string;
}

export interface CartOrderItem {
  menuItemId: string;
  dishName: string;
  quantity: number;
  priceUsd: number;
  excludedIngredientNames: string[];
  specialInstructions: string;
  selectedExtras?: MenuItemExtra[];
  selectedFlavors?: SelectedFlavorOption[];
  requiredFlavorUnits?: number;
}

export interface OrderDoc {
  id: string;
  orderNumber: number;
  customerName: string;
  customerPhone?: string;
  tableOrDestination: string;
  timestamp: number;
  status: OrderStatus | string;
  totalUsd: number;
  exchangeRate: number;
  totalBs: number;
  tipUsd?: number;
  tipBs?: number;
  tipPercent?: number;
  noTip?: boolean;
  paymentMethod: PaymentMethod | string;
  paymentCurrency?: PaymentCurrency | string;
  amountUsdPaid: number;
  amountPagoMovilBs: number;
  amountPuntoVentaBs: number;
  amountTransferBs?: number;
  amountOtherCurrency?: number;
  otherCurrencyCode?: string;
  otherCurrencyRate?: number;
  paymentSplitsJson?: string;
  referenceCode: string;
  notes: string;
  isPaid: boolean;
  paidAt?: number;
  createdBy: string;
  itemsJson: string;
  closureId?: string | null;
}

export interface CustomerDoc {
  id: string;
  name: string;
  phone: string;
  lastTableOrDestination: string;
  notes: string;
  totalOrders: number;
  visitCount?: number;
  totalSpentUsd: number;
  lastVisitAt: number;
  createdAt: number;
}

export interface ClosureTableEntry {
  orderNumber: number;
  tableOrDestination: string;
  customerName: string;
  netUsd: number;
  tipUsd: number;
  totalPaidUsd: number;
  totalPaidBs: number;
  paymentMethod: string;
  paymentCurrency: string;
  isPaid: boolean;
  timestamp: number;
}

export interface ClosureDoc {
  id: string;
  closureType: 'DIARIO' | 'SEMANAL' | 'MENSUAL' | string;
  closureNumber: number;
  timestamp: number;
  startDate: number;
  endDate: number;
  totalSalesUsd: number;
  totalSalesBs: number;
  netSalesUsd?: number;
  netSalesBs?: number;
  totalTipsUsd?: number;
  totalTipsBs?: number;
  totalUsdCash: number;
  totalPagoMovilBs: number;
  totalPuntoVentaBs: number;
  totalTransferBs?: number;
  totalOtherCurrencySummary?: string;
  orderCount: number;
  firstOrderNumber?: number;
  lastOrderNumber?: number;
  closedBy: string;
  notes: string;
  tableBreakdownJson?: string;
}

export interface UrgentAlertDoc {
  id: string;
  senderUsername: string;
  senderName: string;
  targetUsername: string;
  targetDisplayName: string;
  title: string;
  message: string;
  isHighVolumeAlarm: boolean;
  createdAt: number;
  status: 'ACTIVE' | 'RESPONDED' | string;
  respondedAt: number;
  respondedByUsername: string;
  respondedByName: string;
  responseText: string;
}

export interface CustomerDebtGroup {
  groupKey: string;
  customerName: string;
  customerPhone: string;
  orders: OrderDoc[];
  totalDebtUsd: number;
  totalDebtBs: number;
  oldestTimestamp: number;
}

export interface TipPayoutDoc {
  id: string;
  amountUsd: number;
  amountBs: number;
  paidTo: string;
  notes: string;
  paidBy: string;
  timestamp: number;
  isFullSettlement?: boolean;
}

export type InternalConsumptionGroup = 'JEFES' | 'FAMILIARES' | 'TRABAJADORES';

export interface InternalConsumptionItem {
  kind: 'MENU' | 'SUPPLY';
  id: string;
  name: string;
  quantity: number;
  unit: string;
  excludedIngredientNames?: string[];
  selectedExtras?: MenuItemExtra[];
  selectedFlavors?: SelectedFlavorOption[];
  requiredFlavorUnits?: number;
  unitValueUsd: number;
  totalValueUsd: number;
}

export interface InternalConsumptionPayment {
  id: string;
  amountUsd: number;
  amountBs: number;
  method: string;
  currency: string;
  note: string;
  recordedBy: string;
  timestamp: number;
}

export interface InternalConsumptionDoc {
  id: string;
  timestamp: number;
  consumerGroup: InternalConsumptionGroup | string;
  consumerName: string;
  itemSource: 'MENU' | 'SUPPLY' | 'MIXTO' | string;
  itemsSummary: string;
  deductedItemsJson: string;
  totalValueUsd: number;
  exchangeRate: number;
  totalValueBs: number;
  notes: string;
  recordedBy: string;
  paidUsd?: number;
  paidBs?: number;
  lastPaymentAt?: number;
  lastPaymentMethod?: string;
  paymentsJson?: string;
}

export type PrintJobStatus = 'pendiente' | 'imprimiendo' | 'impreso' | 'error';

export type PrintJobType = 'RECEIPT' | 'KITCHEN' | 'CLOSURE' | 'CONSUMPTION' | 'SPECIAL_SHEET' | 'OTHER';

export interface PrintJobDoc {
  id: string;
  status: PrintJobStatus | string;
  jobType: PrintJobType | string;
  orderId?: string;
  orderNumber?: number;
  tableOrDestination: string;
  customerName: string;
  itemsSummary: string;
  totalUsd: number;
  totalBs: number;
  exchangeRate: number;
  paperWidth: PaperWidth;
  title: string;
  html: string;
  requestedBy: string;
  sourcePlatform: 'ANDROID' | 'WEB_MOBILE' | 'WEB_PC' | string;
  createdAt: number;
  printedAt: number;
  errorMessage?: string;
}

export type TvCardScale = 'LARGE' | 'NORMAL' | 'COMPACT';

export type TvBgMusicTrack =
  | 'NONE'
  | 'BOSSANOVA_BRASA'
  | 'LOFI_PARRILLA'
  | 'ACUSTICA_SUAVE'
  | 'CUSTOM_FILE';

export interface FcmTokenDoc {
  id: string;
  token: string;
  platform: 'WEB' | 'ANDROID' | string;
  username: string;
  displayName: string;
  role: string;
  enabled: boolean;
  updatedAt: number;
}

export interface BusinessConfigDoc {
  id: string;
  businessName: string;
  rif: string;
  phone: string;
  address: string;
  ticketHeader: string;
  ticketFooter: string;
  printerWidthMm: number;
  exchangeRateUsdToBs: number;
}

export interface RestockItem {
  supply: SupplyDoc;
  shortageAmount: number;
  toBuyAmount: number;
  estimatedCostUsd: number;
  estimatedCostBs: number;
}

export const DEFAULT_CONFIG: BusinessConfigDoc = {
  id: 'config',
  businessName: 'LA PARRILLA 200',
  rif: 'J-40982314-0',
  phone: '+58 412-5552000',
  address: 'Sector Parrillera 200',
  ticketHeader: '¡Los mejores cortes y sabor a la brasa!',
  ticketFooter: '¡Gracias por su compra! Vuelva pronto.\nTicket de control para despacho.',
  printerWidthMm: 48,
  exchangeRateUsdToBs: 65.0
};

export function parseIngredients(json?: string | null): IngredientRequirement[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function parseFlavorOptions(json?: string | null): MenuItemFlavorOption[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((x) => x && typeof x.name === 'string' && x.name.trim().length > 0)
      .map((x) => ({
        name: String(x.name || '').trim(),
        supplyId: String(x.supplyId || ''),
        supplyName: String(x.supplyName || ''),
        quantityRequired: Math.max(0.0001, Number(x.quantityRequired ?? 1) || 1),
        unit: String(x.unit || 'ud')
      }));
  } catch {
    return [];
  }
}

export function getFlavorAvailabilityList(
  dish: MenuItemDoc,
  supplies: SupplyDoc[]
): FlavorOptionAvailability[] {
  const options = parseFlavorOptions(dish.flavorOptionsJson);
  if (options.length === 0) return [];
  const byId = new Map<string, SupplyDoc>();
  const byName = new Map<string, SupplyDoc>();
  for (const s of supplies || []) {
    if (s.id) byId.set(s.id, s);
    if (s.name) byName.set(s.name.trim().toLowerCase(), s);
  }
  return options.map((opt) => {
    const sup =
      (opt.supplyId ? byId.get(opt.supplyId) : undefined) ||
      (opt.supplyName ? byName.get(opt.supplyName.trim().toLowerCase()) : undefined);
    if (!sup) {
      // Si aún no cargan insumos o no hay insumo asociado, permitir selección sin tope
      return {
        option: opt,
        supply: undefined,
        isAvailable: true,
        maxUnits: Number.MAX_SAFE_INTEGER
      };
    }
    const stock = Number(sup.currentStock ?? 0);
    const req = Math.max(0, Number(opt.quantityRequired ?? 1));
    if (sup.outOfStock === true || stock <= 0 || (req > 0 && stock + 0.0001 < req)) {
      return {
        option: opt,
        supply: sup,
        isAvailable: false,
        maxUnits: 0
      };
    }
    const maxUnits = req > 0 ? Math.floor((stock + 0.0001) / req) : Number.MAX_SAFE_INTEGER;
    return {
      option: opt,
      supply: sup,
      isAvailable: maxUnits >= 1,
      maxUnits
    };
  });
}

export function formatSelectedFlavorsLines(
  selectedFlavors?: SelectedFlavorOption[]
): string[] {
  if (!selectedFlavors || selectedFlavors.length === 0) return [];
  return selectedFlavors
    .filter((f) => Number(f.count || 0) > 0 && (f.name || '').trim().length > 0)
    .map((f) => `• ${f.count} ${f.name.trim()}`);
}

export function isDishAvailableWithSupplies(dish: MenuItemDoc, supplies: SupplyDoc[]): boolean {
  if (!dish.isAvailable) return false;
  if (!supplies || supplies.length === 0) return true;

  const byId = new Map<string, SupplyDoc>();
  const byName = new Map<string, SupplyDoc>();
  for (const s of supplies) {
    if (s.id) byId.set(s.id, s);
    if (s.name) byName.set(s.name.trim().toLowerCase(), s);
  }

  const ingredients = parseIngredients(dish.ingredientsJson);
  for (const ing of ingredients) {
    const sup =
      (ing.supplyId ? byId.get(ing.supplyId) : undefined) ||
      (ing.supplyName ? byName.get(ing.supplyName.trim().toLowerCase()) : undefined);
    if (!sup) continue;
    const stock = Number(sup.currentStock ?? 0);
    if (sup.outOfStock === true || stock <= 0) return false;
    const req = Number(ing.quantityRequired ?? 0);
    if (req > 0 && stock + 0.0001 < req) return false;
  }

  if (dish.isConfigurableOptions) {
    const availList = getFlavorAvailabilityList(dish, supplies);
    if (availList.length > 0) {
      const availableOnes = availList.filter((a) => a.isAvailable);
      if (availableOnes.length === 0) return false;
      const needed = Math.max(1, Number(dish.requiredOptionUnits || 1));
      const hasUnlimited = availableOnes.some((a) => a.maxUnits >= Number.MAX_SAFE_INTEGER);
      if (!hasUnlimited) {
        const totalCap = availableOnes.reduce((sum, a) => sum + a.maxUnits, 0);
        if (totalCap < needed) return false;
      }
    }
  }

  return true;
}

export function parseExtras(json?: string | null): MenuItemExtra[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function parseCartItems(json?: string | null): CartOrderItem[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function parsePaymentSplits(json?: string | null): PaymentSplit[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function parseClosureTableBreakdown(json?: string | null): ClosureTableEntry[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function parseInternalConsumptionItems(json?: string | null): InternalConsumptionItem[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function parseInternalConsumptionPayments(json?: string | null): InternalConsumptionPayment[] {
  if (!json) return [];
  try {
    const parsed = JSON.parse(json);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function getInternalConsumptionRemainingUsd(entry: InternalConsumptionDoc): number {
  const total = Math.max(0, Number(entry.totalValueUsd || 0));
  const paid = Math.max(0, Number(entry.paidUsd || 0));
  return Math.max(0, Number((total - paid).toFixed(2)));
}

export function getEffectiveCustomerVisits(c: CustomerDoc): number {
  return Math.max(Number(c.visitCount || 0), Number(c.totalOrders || 0));
}

export function formatPaymentMethodLabel(method?: string, currency?: string): string {
  const labels: Record<string, string> = {
    USD_EFECTIVO: 'Efectivo',
    PAGO_MOVIL: 'Pago Móvil',
    PUNTO_VENTA: 'Punto de Venta',
    TRANSFERENCIA: 'Transferencia',
    ZELLE: 'Zelle / Digital',
    MIXTO: 'Pago Mixto',
    PENDIENTE: 'Pendiente'
  };
  const m = labels[method || ''] || (method || 'Pendiente').replace(/_/g, ' ');
  const curLabel = currency === 'VES' ? 'Bs' : currency;
  return curLabel && curLabel !== 'MIXTO' && !m.includes(curLabel) ? `${m} (${curLabel})` : m;
}

export function isUserAdmin(user: SystemUserDoc | null): boolean {
  return Boolean(user && user.role?.toUpperCase() === 'ADMIN');
}

export function canUserAccessWebScreen(
  user: SystemUserDoc | null,
  screen: AppScreen,
  simulateStaff: boolean
): boolean {
  if (!user) return false;
  if (isUserAdmin(user) && !simulateStaff) return true;
  if (isUserAdmin(user) && simulateStaff) {
    return screen === 'POS' || screen === 'KITCHEN' || screen === 'AI_ASSISTANT';
  }
  if (user.canAccessPc === false) return false;
  switch (screen) {
    case 'POS':
      return user.canUsePosPc ?? true;
    case 'KITCHEN':
      return user.canUseKitchenPc ?? true;
    case 'INVENTORY':
      return user.canUseInventoryPc ?? false;
    case 'HOUSE_CONSUMPTION':
      return Boolean(user.canUseInventoryPc || user.canUsePosPc);
    case 'CLOSURES':
      return user.canUseReportsPc ?? false;
    case 'MENU_ADMIN':
      return user.canUseMenuApp ?? false;
    case 'SETTINGS':
      return user.canUseSettingsApp ?? false;
    case 'AI_ASSISTANT':
      return true;
    default:
      return false;
  }
}
