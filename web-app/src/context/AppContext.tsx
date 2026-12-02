import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { getToken, onMessage } from 'firebase/messaging';
import { getWebMessaging } from '../firebase';
import {
  adjustSupplyStock as fsAdjustSupplyStock,
  authenticateSystemUser,
  cancelOrder as fsCancelOrder,
  clearTestOrdersAndClosures as fsClearTestOrdersAndClosures,
  createOrderAndDeductStock,
  deleteCustomer as fsDeleteCustomer,
  deleteMenuItem as fsDeleteMenuItem,
  deleteOrder as fsDeleteOrder,
  deleteSupply as fsDeleteSupply,
  deleteSystemUser as fsDeleteSystemUser,
  deleteTipPayout as fsDeleteTipPayout,
  deleteInternalConsumption as fsDeleteInternalConsumption,
  deletePrintJob as fsDeletePrintJob,
  enqueuePrintJob as fsEnqueuePrintJob,
  markMultipleOrdersAsPaid as fsMarkMultipleOrdersAsPaid,
  markOrderAsPaid as fsMarkOrderAsPaid,
  reconnectFirestoreNetwork,
  recordInternalConsumption as fsRecordInternalConsumption,
  recordInternalConsumptionPayment as fsRecordInternalConsumptionPayment,
  respondToUrgentAlert as fsRespondToUrgentAlert,
  restockSupply as fsRestockSupply,
  saveBusinessConfig as fsSaveBusinessConfig,
  saveCashClosure as fsSaveCashClosure,
  saveCashClosureAndTagOrders as fsSaveCashClosureAndTagOrders,
  saveCustomer as fsSaveCustomer,
  saveFcmToken,
  saveMenuItem as fsSaveMenuItem,
  saveSupply as fsSaveSupply,
  saveSystemUser as fsSaveSystemUser,
  saveTipPayout as fsSaveTipPayout,
  seedInitialDataIfEmpty,
  sendUrgentAlert as fsSendUrgentAlert,
  setSupplyOutOfStock as fsSetSupplyOutOfStock,
  setSupplyStock as fsSetSupplyStock,
  settleEmployeeConsumptions as fsSettleEmployeeConsumptions,
  subscribeClosures,
  subscribeConfig,
  subscribeCustomers,
  subscribeInternalConsumptions,
  subscribeMenu,
  subscribeOrders,
  subscribePrintJobs,
  subscribeSupplies,
  subscribeSystemUsers,
  subscribeTipPayouts,
  subscribeUrgentAlerts,
  updateOpenOrder as fsUpdateOpenOrder,
  updateOrderStatus as fsUpdateOrderStatus,
  updatePrintJobStatus as fsUpdatePrintJobStatus,
  updateUserAlarmSound as fsUpdateUserAlarmSound,
  type MarkOrderPaidPayload,
  type SyncMeta
} from '../services/firestoreService';
import {
  getSavedKitchenAlertTone,
  playKitchenNewOrderSong,
  setSavedKitchenAlertTone,
  setTvBackgroundMusicVolume,
  stopKitchenNewOrderSong,
  stopTvBackgroundMusic,
  unlockKitchenAudio,
  type KitchenAlertTone,
  type KitchenAudioProfile
} from '../utils/kitchenTvAudio';
import {
  isRtdbLiveChannelEnabled,
  subscribeActiveKitchenOrders,
  type KitchenSyncMeta
} from '../services/kitchenLiveSync';
import {
  DEFAULT_CONFIG,
  isUserAdmin,
  parseCartItems,
  type AppScreen,
  type BusinessConfigDoc,
  type CartOrderItem,
  type ClosureDoc,
  type ClosureTableEntry,
  type CustomerDebtGroup,
  type CustomerDoc,
  type InternalConsumptionDoc,
  type InternalConsumptionGroup,
  type InternalConsumptionItem,
  type MenuItemDoc,
  type OrderDoc,
  type PaperWidth,
  type PaymentCurrency,
  type PrintJobDoc,
  type PrintJobType,
  type RestockItem,
  type SupplyDoc,
  type SystemUserDoc,
  type TipPayoutDoc,
  type TvBgMusicTrack,
  type TvCardScale,
  type UrgentAlertDoc
} from '../types/models';
import {
  generateClosureReceiptHtml,
  generateInternalConsumptionHtml,
  generateKitchenTicketHtml,
  generateOrderReceiptHtml,
  printThermalHtml
} from '../utils/thermalPrinter';

const SESSION_KEY = 'parrilla200_web_session_v1';
const PAPER_WIDTH_KEY = 'parrilla200_paper_width';
const CLEAN_VIEW_KEY = 'parrilla200_clean_view_v1';

function playAlertChime() {
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(880, ctx.currentTime);
    osc.frequency.setValueAtTime(1174.66, ctx.currentTime + 0.12);
    gain.gain.setValueAtTime(0.12, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.35);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.35);
  } catch {
    // Ignore autoplay blocks
  }
}

function showBrowserNotification(title: string, body: string) {
  if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
    try {
      new Notification(title, { body });
    } catch {
      // Ignore if blocked by browser context
    }
  }
}

interface TipStats {
  accumulatedUsd: number;
  paidUsd: number;
  remainingUsd: number;
}

interface AppContextValue {
  loggedUser: SystemUserDoc | null;
  simulateStaff: boolean;
  setSimulateStaff: (v: boolean) => void;
  currentScreen: AppScreen;
  setCurrentScreen: (s: AppScreen) => void;
  isCleanViewMode: boolean;
  setCleanViewMode: (v: boolean) => void;
  toggleCleanViewMode: () => void;
  isHeaderCollapsed: boolean;
  setHeaderCollapsed: (v: boolean) => void;
  appTheme: 'DARK' | 'LIGHT';
  setAppTheme: (t: 'DARK' | 'LIGHT') => void;
  toggleAppTheme: () => void;
  isTvDisplayMode: boolean;
  setIsTvDisplayMode: (v: boolean) => void;
  tvCardScale: TvCardScale;
  setTvCardScale: (scale: TvCardScale) => void;
  hideKitchenSoundBar: boolean;
  setHideKitchenSoundBar: (v: boolean) => void;
  tvBgMusicEnabled: boolean;
  setTvBgMusicEnabled: (v: boolean) => void;
  tvBgMusicTrack: TvBgMusicTrack;
  setTvBgMusicTrack: (track: TvBgMusicTrack) => void;
  tvBgMusicVolume: number;
  setTvBgMusicVolume: (vol: number) => void;
  tvCustomMusicName: string;
  tvCustomMusicUrl: string;
  setTvCustomMusicFile: (file: File | null) => Promise<void>;
  printJobs: PrintJobDoc[];
  isPcPrintBridgeEnabled: boolean;
  setPcPrintBridgeEnabled: (v: boolean) => void;
  sendPrintJobToPc: (params: {
    jobType: PrintJobType;
    order?: OrderDoc;
    title: string;
    html: string;
    paperWidth?: PaperWidth;
    itemsSummary?: string;
    totalUsd?: number;
    tableOrDestination?: string;
    customerName?: string;
  }) => Promise<PrintJobDoc>;
  reprintPrintJob: (job: PrintJobDoc) => Promise<void>;
  deletePrintJob: (jobId: string) => Promise<void>;
  pushStatus: string;
  enablePushNotifications: () => Promise<void>;
  refreshPushStatus: () => void;
  sendTestNotification: () => Promise<void>;
  paperWidth: PaperWidth;
  setPaperWidth: (w: PaperWidth) => void;
  isOnline: boolean;
  hasPendingSync: boolean;
  kitchenSyncMeta: KitchenSyncMeta;
  reconnectCloud: () => Promise<void>;
  kitchenAlertTone: KitchenAlertTone;
  setKitchenAlertTone: (tone: KitchenAlertTone) => void;
  previewKitchenAlertTone: (tone?: KitchenAlertTone, profile?: KitchenAudioProfile) => Promise<boolean>;
  stopKitchenAlertPreview: () => void;
  supplies: SupplyDoc[];
  menuItems: MenuItemDoc[];
  orders: OrderDoc[];
  kitchenOrders: OrderDoc[];
  unpaidOrders: OrderDoc[];
  todayUnpaidOrders: OrderDoc[];
  previousDaysDebtGroups: CustomerDebtGroup[];
  paidOrders: OrderDoc[];
  activeShiftOrders: OrderDoc[];
  lastShiftClosureTimestamp: number;
  nextOrderNumber: number;
  closures: ClosureDoc[];
  tipPayouts: TipPayoutDoc[];
  tipStats: TipStats;
  internalConsumptions: InternalConsumptionDoc[];
  customers: CustomerDoc[];
  urgentAlerts: UrgentAlertDoc[];
  activeAlarmForMe: UrgentAlertDoc | null;
  config: BusinessConfigDoc;
  systemUsers: SystemUserDoc[];
  criticalSupplies: SupplyDoc[];
  restockRecommendations: RestockItem[];
  cart: CartOrderItem[];
  customerName: string;
  setCustomerName: (v: string) => void;
  customerPhone: string;
  setCustomerPhone: (v: string) => void;
  tableOrDestination: string;
  setTableOrDestination: (v: string) => void;
  selectRegisteredCustomer: (customer: CustomerDoc) => void;
  saveCustomer: (customer: CustomerDoc) => Promise<void>;
  deleteCustomer: (customerId: string) => Promise<void>;
  toast: string | null;
  showToast: (msg: string) => void;
  ticketModal: { title: string; html: string } | null;
  closeTicketModal: () => void;
  openTicketModal: (title: string, html: string) => void;
  login: (username: string, password: string) => Promise<{ ok: boolean; error?: string }>;
  logout: () => void;
  addToCart: (item: CartOrderItem) => void;
  updateCartQuantity: (index: number, qty: number) => void;
  updateCartItem: (index: number, updated: CartOrderItem) => void;
  clearCart: () => void;
  submitFastOrderToKitchen: (notes?: string) => Promise<void>;
  submitOrderAndCheckout: (params: {
    paymentMethod: string;
    paymentCurrency?: PaymentCurrency | string;
    amountUsdPaid: number;
    amountPagoMovilBs: number;
    amountPuntoVentaBs: number;
    amountTransferBs?: number;
    amountOtherCurrency?: number;
    otherCurrencyCode?: string;
    otherCurrencyRate?: number;
    paymentSplitsJson?: string;
    tipUsd?: number;
    tipPercent?: number;
    noTip?: boolean;
    referenceCode: string;
    isPaid: boolean;
    notes?: string;
    customerName?: string;
    customerPhone?: string;
    tableOrDestination?: string;
  }) => Promise<void>;
  markOrderPaid: (order: OrderDoc, payload: MarkOrderPaidPayload) => Promise<void>;
  quickPayOrderCash: (
    order: OrderDoc,
    tipOptions?: {
      tipUsd?: number;
      tipPercent?: number;
      noTip?: boolean;
      paymentMethod?: string;
      paymentCurrency?: string;
      referenceCode?: string;
    }
  ) => Promise<void>;
  editOpenOrder: (
    orderId: string,
    updatedItems: CartOrderItem[],
    newlyAddedItems: CartOrderItem[],
    notes?: string,
    orderMeta?: {
      customerName?: string;
      customerPhone?: string;
      tableOrDestination?: string;
    },
    removedItems?: CartOrderItem[]
  ) => Promise<void>;
  updateOrderStatus: (orderId: string, status: string) => Promise<void>;
  cancelOrder: (orderId: string, restoreStock?: boolean) => Promise<void>;
  deleteOrder: (orderId: string) => Promise<void>;
  reprintOrderReceipt: (order: OrderDoc) => void;
  printKitchenComanda: (order: OrderDoc) => void;
  restockSupply: (supplyId: string, amount: number) => Promise<void>;
  adjustSupplyStock: (supplyId: string, delta: number, currentStock: number) => Promise<void>;
  setSupplyStock: (supplyId: string, newStock: number) => Promise<void>;
  setSupplyOutOfStock: (supplyId: string, outOfStock: boolean) => Promise<void>;
  saveSupply: (supply: SupplyDoc) => Promise<void>;
  deleteSupply: (supplyId: string) => Promise<void>;
  saveMenuItem: (item: MenuItemDoc) => Promise<void>;
  deleteMenuItem: (itemId: string) => Promise<void>;
  generateClosure: (closureType: 'DIARIO' | 'SEMANAL' | 'MENSUAL', notes?: string) => Promise<void>;
  reprintClosure: (closure: ClosureDoc) => void;
  recordTipPayout: (params: { amountUsd: number; paidTo: string; notes?: string; isFullSettlement?: boolean }) => Promise<void>;
  settleAllTips: (paidTo?: string, notes?: string) => Promise<void>;
  deleteTipPayout: (payoutId: string) => Promise<void>;
  recordInternalConsumption: (params: {
    consumerGroup: InternalConsumptionGroup;
    consumerName: string;
    items: InternalConsumptionItem[];
    totalValueUsd: number;
    notes?: string;
  }) => Promise<InternalConsumptionDoc>;
  deleteInternalConsumption: (entry: InternalConsumptionDoc, restoreStock?: boolean) => Promise<void>;
  recordInternalConsumptionPayment: (
    entry: InternalConsumptionDoc,
    amountUsd: number,
    method?: string,
    note?: string
  ) => Promise<InternalConsumptionDoc>;
  settleEmployeeConsumptions: (
    entries: InternalConsumptionDoc[],
    method?: string,
    note?: string
  ) => Promise<InternalConsumptionDoc[]>;
  printInternalConsumptionVoucher: (entry: InternalConsumptionDoc) => void;
  saveConfig: (cfg: BusinessConfigDoc) => Promise<void>;
  saveUser: (user: SystemUserDoc, previousUsername?: string | null) => Promise<void>;
  deleteUser: (username: string) => Promise<void>;
  settleCustomerDebtGroup: (
    group: CustomerDebtGroup,
    paymentMethod: string,
    paymentCurrency?: string
  ) => Promise<void>;
  sendUrgentAlert: (params: {
    targetUsername: string;
    targetDisplayName: string;
    title: string;
    message: string;
    isHighVolumeAlarm: boolean;
  }) => Promise<void>;
  respondToUrgentAlert: (alertId: string, responseText: string) => Promise<void>;
  toggleUserAlarmSound: (username: string, enabled: boolean) => Promise<void>;
  clearTestOrdersAndClosures: () => Promise<{ deletedOrders: number; deletedClosures: number }>;
}

const AppContext = createContext<AppContextValue | null>(null);

export const AppProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [loggedUser, setLoggedUser] = useState<SystemUserDoc | null>(() => {
    try {
      const raw = localStorage.getItem(SESSION_KEY);
      return raw ? (JSON.parse(raw) as SystemUserDoc) : null;
    } catch {
      return null;
    }
  });
  const [simulateStaff, setSimulateStaff] = useState(false);
  const [currentScreen, setCurrentScreen] = useState<AppScreen>('POS');
  const [isCleanViewMode, setIsCleanViewModeState] = useState<boolean>(() => {
    try {
      const params = new URLSearchParams(window.location.search);
      if (params.get('view') === 'clean') return true;
      return localStorage.getItem(CLEAN_VIEW_KEY) === 'true';
    } catch {
      return false;
    }
  });
  const [pushStatus, setPushStatus] = useState<string>(() => {
    if (typeof Notification === 'undefined') return 'No compatible';
    if (Notification.permission === 'granted') return 'Activadas';
    if (Notification.permission === 'denied') return 'Bloqueadas en navegador';
    return 'Pendiente de activar';
  });

  const refreshPushStatus = useCallback(() => {
    if (typeof Notification === 'undefined') {
      setPushStatus('No compatible');
      return;
    }
    if (Notification.permission === 'granted') {
      setPushStatus((prev) => (prev.startsWith('FCM Activo') ? prev : 'Activadas'));
    } else if (Notification.permission === 'denied') {
      setPushStatus('Bloqueadas en navegador');
    } else {
      setPushStatus('Pendiente de activar');
    }
  }, []);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    const onFocus = () => refreshPushStatus();
    window.addEventListener('focus', onFocus);

    let permStatus: PermissionStatus | null = null;
    if (navigator.permissions?.query) {
      navigator.permissions
        .query({ name: 'notifications' as PermissionName })
        .then((status) => {
          permStatus = status;
          status.onchange = () => refreshPushStatus();
        })
        .catch(() => {});
    }

    return () => {
      window.removeEventListener('focus', onFocus);
      if (permStatus) permStatus.onchange = null;
    };
  }, [refreshPushStatus]);
  const [paperWidth, setPaperWidthState] = useState<PaperWidth>(() => {
    const saved = localStorage.getItem(PAPER_WIDTH_KEY);
    return saved === '80' ? 80 : 58;
  });
  const [kitchenAlertTone, setKitchenAlertToneState] = useState<KitchenAlertTone>(() =>
    getSavedKitchenAlertTone()
  );
  const setKitchenAlertTone = useCallback((tone: KitchenAlertTone) => {
    const normalized = setSavedKitchenAlertTone(tone);
    setKitchenAlertToneState(normalized);
  }, []);
  const previewKitchenAlertTone = useCallback(
    async (tone?: KitchenAlertTone, profile: KitchenAudioProfile = 'KDS') => {
      await unlockKitchenAudio();
      return playKitchenNewOrderSong(profile, tone || kitchenAlertTone);
    },
    [kitchenAlertTone]
  );
  const stopKitchenAlertPreview = useCallback(() => {
    stopKitchenNewOrderSong();
  }, []);

  const [isHeaderCollapsed, setHeaderCollapsed] = useState(false);
  const [isTvDisplayMode, setIsTvDisplayMode] = useState(false);

  const [tvCardScale, setTvCardScaleState] = useState<TvCardScale>(() => {
    try {
      const saved = localStorage.getItem('parrilla_tv_card_scale');
      if (saved === 'LARGE' || saved === 'NORMAL' || saved === 'COMPACT') return saved;
    } catch {
      // ignore
    }
    return 'NORMAL';
  });
  const setTvCardScale = useCallback((scale: TvCardScale) => {
    setTvCardScaleState(scale);
    try {
      localStorage.setItem('parrilla_tv_card_scale', scale);
    } catch {
      // ignore
    }
  }, []);

  const [hideKitchenSoundBar, setHideKitchenSoundBarState] = useState<boolean>(() => {
    try {
      return localStorage.getItem('parrilla_hide_kitchen_sound_bar') === 'true';
    } catch {
      return false;
    }
  });
  const setHideKitchenSoundBar = useCallback((v: boolean) => {
    setHideKitchenSoundBarState(v);
    try {
      localStorage.setItem('parrilla_hide_kitchen_sound_bar', String(v));
    } catch {
      // ignore
    }
  }, []);

  const [tvBgMusicEnabled, setTvBgMusicEnabledState] = useState<boolean>(() => {
    try {
      return localStorage.getItem('parrilla_tv_bg_music_enabled') === 'true';
    } catch {
      return false;
    }
  });
  const setTvBgMusicEnabled = useCallback((v: boolean) => {
    setTvBgMusicEnabledState(v);
    if (!v) stopTvBackgroundMusic();
    try {
      localStorage.setItem('parrilla_tv_bg_music_enabled', String(v));
    } catch {
      // ignore
    }
  }, []);

  const [tvBgMusicTrack, setTvBgMusicTrackState] = useState<TvBgMusicTrack>(() => {
    try {
      const saved = localStorage.getItem('parrilla_tv_bg_music_track');
      if (
        saved === 'NONE' ||
        saved === 'BOSSANOVA_BRASA' ||
        saved === 'LOFI_PARRILLA' ||
        saved === 'ACUSTICA_SUAVE' ||
        saved === 'CUSTOM_FILE'
      ) {
        return saved;
      }
    } catch {
      // ignore
    }
    return 'BOSSANOVA_BRASA';
  });
  const setTvBgMusicTrack = useCallback((track: TvBgMusicTrack) => {
    setTvBgMusicTrackState(track);
    if (track === 'NONE') stopTvBackgroundMusic();
    try {
      localStorage.setItem('parrilla_tv_bg_music_track', track);
    } catch {
      // ignore
    }
  }, []);

  const [tvBgMusicVolume, setTvBgMusicVolumeState] = useState<number>(() => {
    try {
      const raw = parseFloat(localStorage.getItem('parrilla_tv_bg_music_vol') || '0.25');
      return Number.isFinite(raw) ? Math.max(0.05, Math.min(1, raw)) : 0.25;
    } catch {
      return 0.25;
    }
  });
  const setTvBgMusicVolume = useCallback((vol: number) => {
    const clamped = Math.max(0.05, Math.min(1, vol));
    setTvBgMusicVolumeState(clamped);
    setTvBackgroundMusicVolume(clamped);
    try {
      localStorage.setItem('parrilla_tv_bg_music_vol', String(clamped));
    } catch {
      // ignore
    }
  }, []);

  const [tvCustomMusicName, setTvCustomMusicName] = useState<string>(() => {
    try {
      return localStorage.getItem('parrilla_tv_custom_music_name') || '';
    } catch {
      return '';
    }
  });
  const [tvCustomMusicUrl, setTvCustomMusicUrl] = useState<string>(() => {
    try {
      return localStorage.getItem('parrilla_tv_custom_music_data') || '';
    } catch {
      return '';
    }
  });
  const customObjectUrlRef = useRef<string | null>(null);

  const [printJobs, setPrintJobs] = useState<PrintJobDoc[]>([]);
  const [isPcPrintBridgeEnabled, setIsPcPrintBridgeEnabledState] = useState<boolean>(() => {
    if (typeof window === 'undefined') return false;
    try {
      const saved = localStorage.getItem('parrilla_pc_print_bridge_enabled');
      if (saved === 'true') return true;
      if (saved === 'false') return false;
    } catch {
      // ignore
    }
    return window.innerWidth >= 900;
  });
  const setPcPrintBridgeEnabled = useCallback((v: boolean) => {
    setIsPcPrintBridgeEnabledState(v);
    try {
      localStorage.setItem('parrilla_pc_print_bridge_enabled', String(v));
    } catch {
      // ignore
    }
  }, []);

  const [appTheme, setAppThemeState] = useState<'DARK' | 'LIGHT'>(() => {
    try {
      return localStorage.getItem('parrilla_app_theme') === 'LIGHT' ? 'LIGHT' : 'DARK';
    } catch {
      return 'DARK';
    }
  });
  const setAppTheme = useCallback((next: 'DARK' | 'LIGHT') => {
    setAppThemeState(next);
    try {
      localStorage.setItem('parrilla_app_theme', next);
    } catch {
      // ignore
    }
  }, []);
  const toggleAppTheme = useCallback(() => {
    setAppTheme(appTheme === 'DARK' ? 'LIGHT' : 'DARK');
  }, [appTheme, setAppTheme]);

  useEffect(() => {
    if (typeof document !== 'undefined') {
      document.documentElement.setAttribute('data-theme', appTheme === 'LIGHT' ? 'light' : 'dark');
    }
  }, [appTheme]);

  const [browserOnline, setBrowserOnline] = useState<boolean>(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );
  const [firestoreError, setFirestoreError] = useState(false);
  const [hasPendingSync, setHasPendingSync] = useState(false);
  const [kitchenSyncMeta, setKitchenSyncMeta] = useState<KitchenSyncMeta>({
    fromCache: false,
    hasPendingWrites: false,
    error: false,
    rtdbActive: isRtdbLiveChannelEnabled()
  });

  const [supplies, setSupplies] = useState<SupplyDoc[]>([]);
  const [menuItems, setMenuItems] = useState<MenuItemDoc[]>([]);
  const [orders, setOrders] = useState<OrderDoc[]>([]);
  const [kitchenOrders, setKitchenOrders] = useState<OrderDoc[]>([]);
  const [closures, setClosures] = useState<ClosureDoc[]>([]);
  const [tipPayouts, setTipPayouts] = useState<TipPayoutDoc[]>([]);
  const [internalConsumptions, setInternalConsumptions] = useState<InternalConsumptionDoc[]>([]);
  const [customers, setCustomers] = useState<CustomerDoc[]>([]);
  const [urgentAlerts, setUrgentAlerts] = useState<UrgentAlertDoc[]>([]);
  const [config, setConfig] = useState<BusinessConfigDoc>(DEFAULT_CONFIG);
  const [systemUsers, setSystemUsers] = useState<SystemUserDoc[]>([]);

  const [cart, setCart] = useState<CartOrderItem[]>([]);
  const [customerName, setCustomerName] = useState('Cliente');
  const [customerPhone, setCustomerPhone] = useState('');
  const [tableOrDestination, setTableOrDestination] = useState('Mesa 1');
  const [toast, setToast] = useState<string | null>(null);
  const [ticketModal, setTicketModal] = useState<{ title: string; html: string } | null>(null);

  const prevOrderStatusesRef = useRef<Record<string, string>>({});
  const notifiedCriticalIdsRef = useRef<Set<string>>(new Set());
  const pendingOrderPatchesRef = useRef<Map<string, OrderDoc>>(new Map());
  const pendingDeletedIdsRef = useRef<Set<string>>(new Set());
  const processingPrintIdsRef = useRef<Set<string>>(new Set());

  const showToast = useCallback((msg: string) => {
    setToast(msg);
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 4000);
    return () => clearTimeout(t);
  }, [toast]);

  const setPaperWidth = useCallback((w: PaperWidth) => {
    setPaperWidthState(w);
    localStorage.setItem(PAPER_WIDTH_KEY, String(w));
  }, []);

  const setCleanViewMode = useCallback((enabled: boolean) => {
    setIsCleanViewModeState(enabled);
    try {
      localStorage.setItem(CLEAN_VIEW_KEY, enabled ? 'true' : 'false');
    } catch {
      // Ignore storage error
    }
  }, []);

  const toggleCleanViewMode = useCallback(() => {
    setIsCleanViewModeState((prev) => {
      const next = !prev;
      try {
        localStorage.setItem(CLEAN_VIEW_KEY, next ? 'true' : 'false');
      } catch {
        // Ignore storage error
      }
      return next;
    });
  }, []);

  // Network online/offline listeners + auto reconnect
  useEffect(() => {
    const handleOnline = () => {
      setBrowserOnline(true);
      reconnectFirestoreNetwork().catch(() => {});
    };
    const handleOffline = () => {
      setBrowserOnline(false);
    };
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  const isOnline = browserOnline && !firestoreError;

  const reconnectCloud = useCallback(async () => {
    showToast('🔄 Reconectando con la nube...');
    await reconnectFirestoreNetwork();
    setFirestoreError(false);
    setBrowserOnline(typeof navigator !== 'undefined' ? navigator.onLine : true);
    showToast('✅ Sincronización en la nube activada');
  }, [showToast]);

  const enablePushNotifications = useCallback(async () => {
    try {
      if (typeof Notification === 'undefined') {
        setPushStatus('No compatible');
        showToast('Este navegador no soporta notificaciones push');
        return;
      }
      const permission = await Notification.requestPermission();
      if (permission === 'denied') {
        setPushStatus('Bloqueadas en navegador');
        showToast('Permiso bloqueado en el navegador. Sigue la guía para habilitarlo.');
        return;
      }
      if (permission !== 'granted') {
        setPushStatus('Pendiente de activar');
        showToast('Debes pulsar "Permitir" en el aviso del navegador');
        return;
      }
      setPushStatus('Activadas (Local + Push)');
      const messaging = await getWebMessaging();
      if (messaging && 'serviceWorker' in navigator) {
        const reg = await navigator.serviceWorker.register('/firebase-messaging-sw.js');
        const vapidKey = import.meta.env.VITE_FIREBASE_VAPID_KEY as string | undefined;
        try {
          const token = await getToken(messaging, {
            ...(vapidKey ? { vapidKey } : {}),
            serviceWorkerRegistration: reg
          });
          if (token) {
            setPushStatus('FCM Activo (2do plano)');
            await saveFcmToken({
              id: `web_${token.slice(0, 24)}`,
              token,
              platform: 'WEB',
              username: loggedUser?.username || 'web_user',
              displayName: loggedUser?.displayName || 'Navegador Web',
              role: loggedUser?.role || 'STAFF',
              enabled: true,
              updatedAt: Date.now()
            });
            showToast('🔔 Push en segundo plano (FCM) activado');
            return;
          }
        } catch (tokenErr) {
          console.warn('FCM token pendiente de VAPID key:', tokenErr);
        }
      }
      showToast('🔔 Notificaciones del navegador activadas');
    } catch (err) {
      console.warn('Error activando push FCM:', err);
      refreshPushStatus();
      showToast('Aviso: Notificaciones locales listas (FCM requiere VAPID key)');
    }
  }, [loggedUser, refreshPushStatus, showToast]);

  const sendTestNotification = useCallback(async () => {
    playAlertChime();
    if (typeof Notification === 'undefined' || Notification.permission !== 'granted') {
      showToast('Primero activa el permiso de notificaciones en el navegador');
      return;
    }
    const title = '🔥 Prueba de Notificación — La Parrilla 200';
    const body = '¡Listo! Recibirás alertas de pedidos listos, inventario y mensajes urgentes.';
    try {
      if ('serviceWorker' in navigator) {
        const reg = await navigator.serviceWorker.getRegistration();
        if (reg?.showNotification) {
          await reg.showNotification(title, {
            body,
            tag: 'parrilla-test-push'
          });
          showToast('🔔 Notificación de prueba enviada');
          return;
        }
      }
      showBrowserNotification(title, body);
      showToast('🔔 Notificación de prueba enviada');
    } catch {
      showBrowserNotification(title, body);
      showToast('🔔 Notificación de prueba enviada');
    }
  }, [showToast]);

  // Foreground FCM messages listener
  useEffect(() => {
    let unsub: (() => void) | undefined;
    getWebMessaging()
      .then((messaging) => {
        if (!messaging) return;
        unsub = onMessage(messaging, (payload) => {
          const title = payload.notification?.title || payload.data?.title || 'La Parrilla 200';
          const body = payload.notification?.body || payload.data?.body || '';
          if (body) {
            playAlertChime();
            showToast(`🔔 ${title}: ${body}`);
            showBrowserNotification(title, body);
          }
        });
      })
      .catch(() => {});
    return () => {
      unsub?.();
    };
  }, [showToast]);

  // Firestore real-time subscriptions with resilient metadata, auto-retry & optimistic patch overlay
  useEffect(() => {
    const pendingMap: Record<string, boolean> = {};
    const handleMeta = (key: string) => (meta: SyncMeta) => {
      setFirestoreError(Boolean(meta.error));
      pendingMap[key] = meta.hasPendingWrites;
      setHasPendingSync(Object.values(pendingMap).some(Boolean));
    };

    const mergeOrdersWithPatches = (serverList: OrderDoc[]): OrderDoc[] => {
      const patches = pendingOrderPatchesRef.current;
      const deleted = pendingDeletedIdsRef.current;
      const serverIds = new Set(serverList.map((o) => o.id));
      for (const delId of Array.from(deleted)) {
        if (!serverIds.has(delId)) deleted.delete(delId);
      }
      const merged = serverList
        .filter((o) => !deleted.has(o.id))
        .map((serverOrder) => {
          const patch = patches.get(serverOrder.id);
          if (!patch) return serverOrder;
          const synced =
            serverOrder.isPaid === patch.isPaid &&
            serverOrder.status === patch.status &&
            serverOrder.paymentMethod === patch.paymentMethod &&
            (serverOrder.referenceCode || '') === (patch.referenceCode || '') &&
            (serverOrder.paidAt || 0) === (patch.paidAt || 0) &&
            (serverOrder.closureId || '') === (patch.closureId || '') &&
            serverOrder.itemsJson === patch.itemsJson &&
            Math.abs((serverOrder.totalUsd || 0) - (patch.totalUsd || 0)) < 0.01 &&
            Math.abs((serverOrder.tipUsd || 0) - (patch.tipUsd || 0)) < 0.001;
          if (synced) {
            patches.delete(serverOrder.id);
            return serverOrder;
          }
          return patch;
        });
      const extraLocal: OrderDoc[] = [];
      patches.forEach((patch, id) => {
        if (id && !serverIds.has(id) && !deleted.has(id)) {
          extraLocal.push(patch);
        }
      });
      return [...extraLocal, ...merged];
    };

    seedInitialDataIfEmpty().catch((err) => console.warn('Aviso seed inicial:', err));
    const unsubs = [
      subscribeSupplies(setSupplies, handleMeta('supplies')),
      subscribeMenu(setMenuItems, handleMeta('menu')),
      subscribeOrders((serverList) => {
        setOrders(mergeOrdersWithPatches(serverList).sort((a, b) => (b.timestamp || 0) - (a.timestamp || 0)));
      }, handleMeta('orders')),
      subscribeActiveKitchenOrders(
        (activeServerList) => {
          const combined = mergeOrdersWithPatches(activeServerList).filter(
            (o) => o.status === 'EN_COCINA' || o.status === 'LISTO'
          );
          setKitchenOrders(combined.sort((a, b) => (a.timestamp || 0) - (b.timestamp || 0)));
        },
        (meta) => {
          setKitchenSyncMeta(meta);
          handleMeta('kitchen_live')(meta);
        }
      ),
      subscribeClosures(setClosures, handleMeta('closures')),
      subscribeTipPayouts(setTipPayouts, handleMeta('tip_payouts')),
      subscribeInternalConsumptions(setInternalConsumptions, handleMeta('internal_consumptions')),
      subscribeCustomers(setCustomers, handleMeta('customers')),
      subscribeUrgentAlerts(setUrgentAlerts, handleMeta('urgent_alerts')),
      subscribePrintJobs(setPrintJobs, handleMeta('print_jobs')),
      subscribeConfig(setConfig, handleMeta('config')),
      subscribeSystemUsers(setSystemUsers, handleMeta('users'))
    ];
    return () => unsubs.forEach((u) => u());
  }, []);

  // Re-sync FCM token silently when loggedUser logs in and Notification permission is already granted
  useEffect(() => {
    if (!loggedUser || typeof Notification === 'undefined' || Notification.permission !== 'granted') return;
    let cancelled = false;
    (async () => {
      try {
        const messaging = await getWebMessaging();
        if (!messaging || !('serviceWorker' in navigator) || cancelled) return;
        const reg = await navigator.serviceWorker.register('/firebase-messaging-sw.js');
        const vapidKey = import.meta.env.VITE_FIREBASE_VAPID_KEY as string | undefined;
        const token = await getToken(messaging, {
          ...(vapidKey ? { vapidKey } : {}),
          serviceWorkerRegistration: reg
        }).catch(() => null);
        if (token && !cancelled) {
          await saveFcmToken({
            id: `web_${token.slice(0, 24)}`,
            token,
            platform: 'WEB',
            username: loggedUser.username,
            displayName: loggedUser.displayName,
            role: loggedUser.role,
            enabled: true,
            updatedAt: Date.now()
          });
        }
      } catch {
        // Ignore silent sync error
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [loggedUser?.username, loggedUser?.displayName, loggedUser?.role]);

  // Keep logged user synced with live systemUsers updates (permissions/role)
  useEffect(() => {
    if (!loggedUser || systemUsers.length === 0) return;
    const latest = systemUsers.find(
      (u) => u.username.toLowerCase() === loggedUser.username.toLowerCase()
    );
    if (latest && JSON.stringify(latest) !== JSON.stringify(loggedUser)) {
      setLoggedUser(latest);
      localStorage.setItem(SESSION_KEY, JSON.stringify(latest));
    }
  }, [systemUsers, loggedUser]);

  const criticalSupplies = useMemo(
    () => supplies.filter((s) => s.currentStock <= s.minStockThreshold),
    [supplies]
  );

  const restockRecommendations = useMemo<RestockItem[]>(
    () =>
      criticalSupplies.map((supply) => {
        const shortageAmount = Math.max(0, supply.minStockThreshold - supply.currentStock);
        const toBuyAmount =
          supply.recommendedRestock > 0 ? supply.recommendedRestock : shortageAmount + 5;
        const estimatedCostUsd = toBuyAmount * supply.costUsd;
        const estimatedCostBs = estimatedCostUsd * config.exchangeRateUsdToBs;
        return { supply, shortageAmount, toBuyAmount, estimatedCostUsd, estimatedCostBs };
      }),
    [criticalSupplies, config.exchangeRateUsdToBs]
  );

  // Admin-only low stock notifications
  useEffect(() => {
    if (!loggedUser || !isUserAdmin(loggedUser)) return;
    for (const sup of criticalSupplies) {
      if (!notifiedCriticalIdsRef.current.has(sup.id)) {
        notifiedCriticalIdsRef.current.add(sup.id);
        showBrowserNotification(
          '⚠️ Stock Crítico — La Parrilla 200',
          `${sup.name}: queda ${sup.currentStock.toFixed(1)} ${sup.unit} (mín. ${sup.minStockThreshold})`
        );
      }
    }
  }, [criticalSupplies, loggedUser]);

  // Kitchen READY -> Notification for Cashier / Waiters / Admin
  useEffect(() => {
    const prevMap = prevOrderStatusesRef.current;
    const nextMap: Record<string, string> = {};
    const hasPrev = Object.keys(prevMap).length > 0;

    for (const order of orders) {
      nextMap[order.id] = order.status;
      if (hasPrev && order.status === 'LISTO' && prevMap[order.id] && prevMap[order.id] !== 'LISTO') {
        if (loggedUser) {
          playAlertChime();
          const msg = `🔔 ¡Pedido #${order.orderNumber} (${order.tableOrDestination}) LISTO para servir!`;
          showToast(msg);
          showBrowserNotification('¡Comanda Lista en Cocina!', msg);
        }
      }
    }
    prevOrderStatusesRef.current = nextMap;
  }, [orders, loggedUser, showToast]);

  const activeAlarmForMe = useMemo(() => {
    if (!loggedUser) return null;
    const myUsername = loggedUser.username.toLowerCase();
    return (
      urgentAlerts.find(
        (a) =>
          a.status === 'ACTIVE' &&
          a.senderUsername.toLowerCase() !== myUsername &&
          (a.targetUsername.toUpperCase() === 'ALL' || a.targetUsername.toLowerCase() === myUsername)
      ) || null
    );
  }, [urgentAlerts, loggedUser]);

  // Continuous looping siren via WebAudio while activeAlarmForMe is active and user's alarmSoundEnabled !== false
  const audioCtxRef = useRef<AudioContext | null>(null);
  useEffect(() => {
    const unlock = () => {
      try {
        const AudioCtx =
          window.AudioContext ||
          (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
        if (!AudioCtx) return;
        if (!audioCtxRef.current) {
          audioCtxRef.current = new AudioCtx();
        }
        if (audioCtxRef.current.state === 'suspended') {
          void audioCtxRef.current.resume();
        }
        void unlockKitchenAudio();
      } catch {
        // ignore
      }
    };
    window.addEventListener('pointerdown', unlock);
    window.addEventListener('keydown', unlock);
    return () => {
      window.removeEventListener('pointerdown', unlock);
      window.removeEventListener('keydown', unlock);
    };
  }, []);

  useEffect(() => {
    if (!activeAlarmForMe || !loggedUser) return;
    if (loggedUser.alarmSoundEnabled === false || !activeAlarmForMe.isHighVolumeAlarm) return;

    const triggerPulse = () => {
      try {
        const AudioCtx =
          window.AudioContext ||
          (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
        if (!AudioCtx) return;
        if (!audioCtxRef.current) audioCtxRef.current = new AudioCtx();
        const ctx = audioCtxRef.current;
        if (ctx.state === 'suspended') {
          void ctx.resume();
        }
        const now = ctx.currentTime;
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'sawtooth';
        osc.frequency.setValueAtTime(880, now);
        osc.frequency.setValueAtTime(1240, now + 0.18);
        osc.frequency.setValueAtTime(880, now + 0.36);
        osc.frequency.setValueAtTime(1240, now + 0.54);
        gain.gain.setValueAtTime(0.32, now);
        gain.gain.exponentialRampToValueAtTime(0.01, now + 0.72);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.74);
      } catch {
        // ignore
      }
    };

    triggerPulse();
    const interval = setInterval(triggerPulse, 1300);
    return () => clearInterval(interval);
  }, [activeAlarmForMe, loggedUser]);

  const unpaidOrders = useMemo(
    () => orders.filter((o) => !o.isPaid && o.status !== 'CANCELADO'),
    [orders]
  );

  const startOfTodayMs = useMemo(() => {
    const d = new Date();
    d.setHours(0, 0, 0, 0);
    return d.getTime();
  }, [orders]);

  const todayUnpaidOrders = useMemo(
    () => unpaidOrders.filter((o) => (o.timestamp || 0) >= startOfTodayMs),
    [unpaidOrders, startOfTodayMs]
  );

  const previousDaysDebtGroups = useMemo<CustomerDebtGroup[]>(() => {
    const prevOrders = unpaidOrders.filter((o) => (o.timestamp || 0) < startOfTodayMs);
    const map = new Map<string, OrderDoc[]>();
    for (const o of prevOrders) {
      const cleanPhone = (o.customerPhone || '').replace(/\D/g, '');
      const cleanName = (o.customerName || 'Cliente').trim().toLowerCase();
      const key = cleanPhone.length >= 6 ? `tel_${cleanPhone}` : `nom_${cleanName || o.id}`;
      const list = map.get(key) || [];
      list.push(o);
      map.set(key, list);
    }
    const groups: CustomerDebtGroup[] = [];
    map.forEach((list, groupKey) => {
      const sorted = [...list].sort((a, b) => (a.timestamp || 0) - (b.timestamp || 0));
      const first = sorted[0];
      const totalDebtUsd = sorted.reduce((s, o) => s + (o.totalUsd || 0), 0);
      groups.push({
        groupKey,
        customerName:
          sorted.map((x) => x.customerName).find((n) => n && n.toLowerCase() !== 'cliente') ||
          first.customerName ||
          'Cliente',
        customerPhone: sorted.map((x) => x.customerPhone).find((p) => Boolean(p)) || '',
        orders: sorted,
        totalDebtUsd,
        totalDebtBs: totalDebtUsd * (config.exchangeRateUsdToBs || 65),
        oldestTimestamp: first.timestamp || 0
      });
    });
    return groups.sort((a, b) => b.totalDebtUsd - a.totalDebtUsd);
  }, [unpaidOrders, startOfTodayMs, config.exchangeRateUsdToBs]);

  const paidOrders = useMemo(
    () =>
      orders
        .filter((o) => o.isPaid && o.status !== 'CANCELADO')
        .sort((a, b) => (b.paidAt || b.timestamp || 0) - (a.paidAt || a.timestamp || 0)),
    [orders]
  );

  const lastShiftClosureTimestamp = useMemo(() => {
    return closures
      .filter((c) => (c.closureType || '').toUpperCase() === 'DIARIO')
      .reduce((max, c) => Math.max(max, c.endDate || 0, c.timestamp || 0), 0);
  }, [closures]);

  const activeShiftOrders = useMemo(() => {
    return orders
      .filter(
        (o) =>
          o.status !== 'CANCELADO' &&
          !o.closureId &&
          (o.timestamp || 0) > lastShiftClosureTimestamp
      )
      .sort((a, b) => (a.orderNumber || 0) - (b.orderNumber || 0));
  }, [orders, lastShiftClosureTimestamp]);

  const nextOrderNumber = useMemo(
    () => activeShiftOrders.reduce((max, o) => Math.max(max, o.orderNumber || 0), 0) + 1,
    [activeShiftOrders]
  );

  const tipStats = useMemo<TipStats>(() => {
    const accumulatedUsd = paidOrders.reduce((s, o) => s + (o.tipUsd || 0), 0);
    const paidUsd = tipPayouts.reduce((s, p) => s + (p.amountUsd || 0), 0);
    return {
      accumulatedUsd,
      paidUsd,
      remainingUsd: Math.max(0, accumulatedUsd - paidUsd)
    };
  }, [paidOrders, tipPayouts]);

  const login = useCallback(async (username: string, password: string) => {
    const user = await authenticateSystemUser(username, password);
    if (!user) {
      return { ok: false, error: 'Usuario o contraseña incorrectos.' };
    }
    if (!isUserAdmin(user) && user.canAccessPc === false) {
      return { ok: false, error: 'Este usuario no tiene permiso para acceder desde Computadora / Web.' };
    }
    setLoggedUser(user);
    setSimulateStaff(false);
    localStorage.setItem(SESSION_KEY, JSON.stringify(user));
    if (typeof Notification !== 'undefined' && Notification.permission === 'default') {
      Notification.requestPermission().catch(() => {});
    }
    showToast(`Bienvenido, ${user.displayName}`);
    return { ok: true };
  }, [showToast]);

  const logout = useCallback(() => {
    localStorage.removeItem(SESSION_KEY);
    setLoggedUser(null);
    setSimulateStaff(false);
    setCart([]);
  }, []);

  const selectRegisteredCustomer = useCallback(
    (customer: CustomerDoc) => {
      setCustomerName(customer.name || 'Cliente');
      setCustomerPhone(customer.phone || '');
      if (customer.lastTableOrDestination) {
        setTableOrDestination(customer.lastTableOrDestination);
      }
      showToast(`Cliente cargado: ${customer.name}`);
    },
    [showToast]
  );

  const saveCustomer = useCallback(
    async (customer: CustomerDoc) => {
      const savedId = await fsSaveCustomer(customer);
      setCustomers((prev) => {
        const idx = prev.findIndex((c) => c.id === savedId);
        const updated = { ...customer, id: savedId };
        if (idx >= 0) {
          const copy = [...prev];
          copy[idx] = updated;
          return copy;
        }
        return [updated, ...prev];
      });
      showToast(`Cliente '${customer.name}' guardado`);
    },
    [showToast]
  );

  const deleteCustomer = useCallback(
    async (customerId: string) => {
      setCustomers((prev) => prev.filter((c) => c.id !== customerId));
      void fsDeleteCustomer(customerId);
      showToast('Cliente eliminado del directorio');
    },
    [showToast]
  );

  const addToCart = useCallback(
    (item: CartOrderItem) => {
      const normEx = (arr?: string[]) =>
        [...(arr || [])].map((s) => s.trim().toLowerCase()).sort().join('|');
      const normExtras = (arr?: CartOrderItem['selectedExtras']) =>
        [...(arr || [])]
          .map((e) => `${(e.supplyId || '').trim()}:${e.name.trim().toLowerCase()}:${Number(e.quantityRequired || 0)}:${Number(e.priceUsd || 0)}`)
          .sort()
          .join('|');
      const normFlavors = (arr?: CartOrderItem['selectedFlavors']) =>
        [...(arr || [])]
          .filter((f) => Number(f.count || 0) > 0)
          .map((f) => `${f.name.trim().toLowerCase()}:${Number(f.count)}:${(f.supplyId || '').trim()}`)
          .sort()
          .join('|');
      const normalizedItem: CartOrderItem = {
        ...item,
        excludedIngredientNames: item.excludedIngredientNames || [],
        selectedExtras: item.selectedExtras || [],
        selectedFlavors: (item.selectedFlavors || []).filter((f) => Number(f.count || 0) > 0),
        requiredFlavorUnits: Number(item.requiredFlavorUnits || 0),
        specialInstructions: item.specialInstructions || ''
      };
      setCart((prev) => {
        const idx = prev.findIndex(
          (c) =>
            c.menuItemId === normalizedItem.menuItemId &&
            c.dishName === normalizedItem.dishName &&
            Math.abs((c.priceUsd || 0) - (normalizedItem.priceUsd || 0)) < 0.001 &&
            normEx(c.excludedIngredientNames) === normEx(normalizedItem.excludedIngredientNames) &&
            normExtras(c.selectedExtras) === normExtras(normalizedItem.selectedExtras) &&
            normFlavors(c.selectedFlavors) === normFlavors(normalizedItem.selectedFlavors) &&
            (c.specialInstructions || '').trim().toLowerCase() ===
              normalizedItem.specialInstructions.trim().toLowerCase()
        );
        if (idx >= 0) {
          const copy = [...prev];
          copy[idx] = { ...copy[idx], quantity: copy[idx].quantity + normalizedItem.quantity };
          return copy;
        }
        return [...prev, normalizedItem];
      });
      showToast(`Agregado: ${normalizedItem.dishName}`);
    },
    [showToast]
  );

  const updateCartQuantity = useCallback((index: number, qty: number) => {
    setCart((prev) => {
      if (index < 0 || index >= prev.length) return prev;
      if (qty <= 0) return prev.filter((_, i) => i !== index);
      const copy = [...prev];
      copy[index] = { ...copy[index], quantity: qty };
      return copy;
    });
  }, []);

  const updateCartItem = useCallback(
    (index: number, updated: CartOrderItem) => {
      setCart((prev) => {
        if (index < 0 || index >= prev.length) return prev;
        const copy = [...prev];
        copy[index] = updated;
        return copy;
      });
      showToast(`Actualizado en comanda: ${updated.dishName}`);
    },
    [showToast]
  );

  const clearCart = useCallback(() => setCart([]), []);

  const submitFastOrderToKitchen = useCallback(
    async (notes = '') => {
      if (cart.length === 0) {
        showToast('Agrega al menos un plato a la comanda');
        return;
      }
      const computedNextOrderNumber =
        activeShiftOrders.reduce((max, o) => Math.max(max, o.orderNumber || 0), 0) + 1;
      const rate = config.exchangeRateUsdToBs || 65;
      const totalUsd = cart.reduce((s, i) => s + i.priceUsd * i.quantity, 0);
      const totalBs = totalUsd * rate;
      const itemsSnapshot = [...cart];

      // Limpiar carrito de inmediato para atención continua
      setCart([]);
      setCustomerName('Cliente');
      setCustomerPhone('');

      const saved = await createOrderAndDeductStock(
        {
          orderNumber: computedNextOrderNumber,
          customerName: customerName.trim() || 'Cliente',
          customerPhone: customerPhone.trim(),
          tableOrDestination: tableOrDestination.trim() || 'Mesa 1',
          timestamp: Date.now(),
          status: 'EN_COCINA',
          totalUsd,
          exchangeRate: rate,
          totalBs,
          tipUsd: 0,
          tipBs: 0,
          tipPercent: 0,
          noTip: false,
          paymentMethod: 'PENDIENTE',
          paymentCurrency: 'USD',
          amountUsdPaid: 0,
          amountPagoMovilBs: 0,
          amountPuntoVentaBs: 0,
          amountTransferBs: 0,
          amountOtherCurrency: 0,
          otherCurrencyCode: '',
          otherCurrencyRate: 1,
          paymentSplitsJson: '',
          referenceCode: '',
          notes,
          isPaid: false,
          paidAt: 0,
          createdBy: loggedUser?.displayName || 'Web POS'
        },
        itemsSnapshot,
        menuItems,
        supplies
      );
      pendingOrderPatchesRef.current.set(saved.id, saved);
      setOrders((prev) => [saved, ...prev.filter((o) => o.id !== saved.id)]);
      setKitchenOrders((prev) => [...prev.filter((o) => o.id !== saved.id), saved]);

      const html = generateKitchenTicketHtml(saved, itemsSnapshot, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Comanda Cocina #${saved.orderNumber}`, html });
      showToast(`⚡ ¡Comanda #${saved.orderNumber} enviada a cocina!`);
    },
    [cart, activeShiftOrders, config.exchangeRateUsdToBs, customerName, customerPhone, tableOrDestination, loggedUser, menuItems, supplies, paperWidth, showToast]
  );

  const submitOrderAndCheckout = useCallback(
    async (params: {
      paymentMethod: string;
      paymentCurrency?: PaymentCurrency | string;
      amountUsdPaid: number;
      amountPagoMovilBs: number;
      amountPuntoVentaBs: number;
      amountTransferBs?: number;
      amountOtherCurrency?: number;
      otherCurrencyCode?: string;
      otherCurrencyRate?: number;
      paymentSplitsJson?: string;
      tipUsd?: number;
      tipPercent?: number;
      noTip?: boolean;
      referenceCode: string;
      isPaid: boolean;
      notes?: string;
      customerName?: string;
      customerPhone?: string;
      tableOrDestination?: string;
    }) => {
      if (cart.length === 0) {
        showToast('El carrito está vacío');
        return;
      }
      const computedNextOrderNumber =
        activeShiftOrders.reduce((max, o) => Math.max(max, o.orderNumber || 0), 0) + 1;
      const rate = config.exchangeRateUsdToBs || 65;
      const totalUsd = cart.reduce((s, i) => s + i.priceUsd * i.quantity, 0);
      const totalBs = totalUsd * rate;
      const safeTipUsd = params.noTip ? 0 : Math.max(0, params.tipUsd || 0);
      const safeTipBs = safeTipUsd * rate;
      const itemsSnapshot = [...cart];
      const now = Date.now();
      const finalCustomerName = (params.customerName ?? customerName).trim() || 'Cliente';
      const finalCustomerPhone = (params.customerPhone ?? customerPhone).trim();
      const finalTable = (params.tableOrDestination ?? tableOrDestination).trim() || 'Mesa 1';

      setCart([]);
      setCustomerName('Cliente');
      setCustomerPhone('');

      const saved = await createOrderAndDeductStock(
        {
          orderNumber: computedNextOrderNumber,
          customerName: finalCustomerName,
          customerPhone: finalCustomerPhone,
          tableOrDestination: finalTable,
          timestamp: now,
          status: 'EN_COCINA',
          totalUsd,
          exchangeRate: rate,
          totalBs,
          tipUsd: safeTipUsd,
          tipBs: safeTipBs,
          tipPercent: params.noTip ? 0 : params.tipPercent || 0,
          noTip: Boolean(params.noTip),
          paymentMethod: params.paymentMethod,
          paymentCurrency: params.paymentCurrency || 'USD',
          amountUsdPaid: params.amountUsdPaid,
          amountPagoMovilBs: params.amountPagoMovilBs,
          amountPuntoVentaBs: params.amountPuntoVentaBs,
          amountTransferBs: params.amountTransferBs || 0,
          amountOtherCurrency: params.amountOtherCurrency || 0,
          otherCurrencyCode: params.otherCurrencyCode || '',
          otherCurrencyRate: params.otherCurrencyRate || 1,
          paymentSplitsJson: params.paymentSplitsJson || '',
          referenceCode: params.referenceCode,
          notes: params.notes || '',
          isPaid: params.isPaid,
          paidAt: params.isPaid ? now : 0,
          createdBy: loggedUser?.displayName || 'Web POS'
        },
        itemsSnapshot,
        menuItems,
        supplies
      );
      pendingOrderPatchesRef.current.set(saved.id, saved);
      setOrders((prev) => [saved, ...prev.filter((o) => o.id !== saved.id)]);
      setKitchenOrders((prev) => [...prev.filter((o) => o.id !== saved.id), saved]);

      const html = generateOrderReceiptHtml(saved, itemsSnapshot, config, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Factura #${saved.orderNumber}`, html });
      showToast(`✅ ¡Pedido #${saved.orderNumber} enviado a cocina y registrado!`);
    },
    [cart, activeShiftOrders, config, customerName, customerPhone, tableOrDestination, loggedUser, menuItems, supplies, paperWidth, showToast]
  );

  const markOrderPaid = useCallback(
    async (order: OrderDoc, payload: MarkOrderPaidPayload) => {
      if (order.isPaid) {
        showToast(`⚠️ La orden #${order.orderNumber} ya fue pagada.`);
        return;
      }
      const safeTipUsd = payload.noTip ? 0 : Math.max(0, payload.tipUsd || 0);
      const safeTipBs = safeTipUsd * (order.exchangeRate || config.exchangeRateUsdToBs || 65);
      const paidAt = payload.paidAt || Date.now();
      const updatedOrder: OrderDoc = {
        ...order,
        customerName: payload.customerName !== undefined ? payload.customerName.trim() || 'Cliente' : order.customerName,
        customerPhone: payload.customerPhone !== undefined ? payload.customerPhone.trim() : order.customerPhone,
        tableOrDestination:
          payload.tableOrDestination !== undefined
            ? payload.tableOrDestination.trim() || 'Mesa 1'
            : order.tableOrDestination,
        isPaid: true,
        paymentMethod: payload.paymentMethod,
        paymentCurrency: payload.paymentCurrency || 'USD',
        amountUsdPaid: payload.amountUsdPaid,
        amountPagoMovilBs: payload.amountPagoMovilBs,
        amountPuntoVentaBs: payload.amountPuntoVentaBs,
        amountTransferBs: payload.amountTransferBs || 0,
        amountOtherCurrency: payload.amountOtherCurrency || 0,
        otherCurrencyCode: payload.otherCurrencyCode || '',
        otherCurrencyRate: payload.otherCurrencyRate || 1,
        paymentSplitsJson: payload.paymentSplitsJson || '',
        tipUsd: safeTipUsd,
        tipBs: safeTipBs,
        tipPercent: payload.noTip ? 0 : payload.tipPercent || 0,
        noTip: Boolean(payload.noTip),
        referenceCode: payload.referenceCode,
        paidAt,
        notes: payload.notes !== undefined ? payload.notes : order.notes
      };

      // Actualización optimista inmediata con overlay para desaparecer de Por Cobrar al 1er toque
      pendingOrderPatchesRef.current.set(order.id, updatedOrder);
      setOrders((prev) => prev.map((o) => (o.id === order.id ? updatedOrder : o)));
      setKitchenOrders((prev) => prev.map((o) => (o.id === order.id ? updatedOrder : o)));

      const items = parseCartItems(order.itemsJson);
      const html = generateOrderReceiptHtml(updatedOrder, items, config, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Factura Cliente #${order.orderNumber}`, html });
      showToast(`💳 ¡Orden #${order.orderNumber} marcada como PAGADA!`);

      void fsMarkOrderAsPaid(order.id, {
        ...payload,
        customerName: updatedOrder.customerName,
        customerPhone: updatedOrder.customerPhone,
        tableOrDestination: updatedOrder.tableOrDestination,
        tipUsd: safeTipUsd,
        tipBs: safeTipBs,
        tipPercent: payload.noTip ? 0 : payload.tipPercent || 0,
        noTip: Boolean(payload.noTip),
        paidAt
      });
    },
    [config, paperWidth, showToast]
  );

  const quickPayOrderCash = useCallback(
    async (
      order: OrderDoc,
      tipOptions?: {
        tipUsd?: number;
        tipPercent?: number;
        noTip?: boolean;
        paymentMethod?: string;
        paymentCurrency?: string;
        referenceCode?: string;
      }
    ) => {
      const noTip = tipOptions?.noTip ?? true;
      const tipUsd = noTip ? 0 : Math.max(0, tipOptions?.tipUsd || 0);
      const method = tipOptions?.paymentMethod || 'USD_EFECTIVO';
      const currency = tipOptions?.paymentCurrency || 'USD';
      const totalWithTipUsd = order.totalUsd + tipUsd;
      const totalWithTipBs = totalWithTipUsd * (order.exchangeRate || config.exchangeRateUsdToBs || 65);
      const cleanRef = (tipOptions?.referenceCode || '').trim();

      await markOrderPaid(order, {
        paymentMethod: method,
        paymentCurrency: currency,
        amountUsdPaid: currency === 'USD' || currency === 'USDT' ? totalWithTipUsd : 0,
        amountPagoMovilBs: method === 'PAGO_MOVIL' ? totalWithTipBs : 0,
        amountPuntoVentaBs: method === 'PUNTO_VENTA' ? totalWithTipBs : 0,
        amountTransferBs: method === 'TRANSFERENCIA' ? totalWithTipBs : 0,
        tipUsd,
        tipPercent: noTip ? 0 : tipOptions?.tipPercent || 0,
        noTip,
        referenceCode: cleanRef || 'COBRO_RAPIDO',
        notes: cleanRef ? `Cobro Rápido • Ref: ${cleanRef}` : order.notes
      });
    },
    [config.exchangeRateUsdToBs, markOrderPaid]
  );

  const editOpenOrder = useCallback(
    async (
      orderId: string,
      updatedItems: CartOrderItem[],
      newlyAddedItems: CartOrderItem[],
      notes?: string,
      orderMeta?: {
        customerName?: string;
        customerPhone?: string;
        tableOrDestination?: string;
      },
      removedItems: CartOrderItem[] = []
    ) => {
      const rate = config.exchangeRateUsdToBs || 65;
      const newTotalUsd = updatedItems.reduce((s, i) => s + i.priceUsd * i.quantity, 0);
      const newTotalBs = newTotalUsd * rate;
      setOrders((prev) =>
        prev.map((o) => {
          if (o.id !== orderId) return o;
          const patched: OrderDoc = {
            ...o,
            itemsJson: JSON.stringify(updatedItems),
            totalUsd: newTotalUsd,
            totalBs: newTotalBs,
            status: 'EN_COCINA',
            notes: notes !== undefined ? notes : o.notes,
            customerName: orderMeta?.customerName !== undefined ? orderMeta.customerName.trim() || 'Cliente' : o.customerName,
            customerPhone: orderMeta?.customerPhone !== undefined ? orderMeta.customerPhone.trim() : o.customerPhone,
            tableOrDestination:
              orderMeta?.tableOrDestination !== undefined
                ? orderMeta.tableOrDestination.trim() || 'Mesa 1'
                : o.tableOrDestination
          };
          pendingOrderPatchesRef.current.set(orderId, patched);
          return patched;
        })
      );
      await fsUpdateOpenOrder(
        orderId,
        updatedItems,
        newTotalUsd,
        newTotalBs,
        newlyAddedItems,
        menuItems,
        notes,
        supplies,
        orderMeta,
        removedItems
      );
      showToast('¡Cuenta abierta actualizada y enviada a cocina!');
    },
    [config.exchangeRateUsdToBs, menuItems, supplies, showToast]
  );

  const updateOrderStatus = useCallback(
    async (orderId: string, status: string) => {
      const target =
        kitchenOrders.find((o) => o.id === orderId) ||
        orders.find((o) => o.id === orderId);
      if (target) {
        const patched = { ...target, status };
        pendingOrderPatchesRef.current.set(orderId, patched);
        setOrders((prev) => prev.map((o) => (o.id === orderId ? patched : o)));
        setKitchenOrders((prev) => {
          if (status !== 'EN_COCINA' && status !== 'LISTO') {
            return prev.filter((o) => o.id !== orderId);
          }
          const exists = prev.some((o) => o.id === orderId);
          if (exists) {
            return prev.map((o) => (o.id === orderId ? patched : o));
          }
          return [...prev, patched].sort((a, b) => (a.timestamp || 0) - (b.timestamp || 0));
        });
      }
      void fsUpdateOrderStatus(orderId, status);
      const statusTxt =
        status === 'LISTO'
          ? '¡LISTO para servir!'
          : status === 'EN_COCINA'
          ? 'Reabierto en Cocina'
          : status;
      showToast(`Estado actualizado: ${statusTxt}`);
    },
    [kitchenOrders, orders, showToast]
  );

  const cancelOrder = useCallback(
    async (orderId: string, restoreStock = true) => {
      const target =
        kitchenOrders.find((o) => o.id === orderId) ||
        orders.find((o) => o.id === orderId);
      if (target) {
        const patched = { ...target, status: 'CANCELADO' };
        pendingOrderPatchesRef.current.set(orderId, patched);
      }
      setOrders((prev) =>
        prev.map((o) => (o.id === orderId ? { ...o, status: 'CANCELADO' } : o))
      );
      setKitchenOrders((prev) => prev.filter((o) => o.id !== orderId));
      void fsCancelOrder(orderId, restoreStock, menuItems, supplies);
      showToast('Pedido cancelado e insumos restaurados al inventario');
    },
    [kitchenOrders, orders, menuItems, supplies, showToast]
  );

  const deleteOrder = useCallback(
    async (orderId: string) => {
      pendingDeletedIdsRef.current.add(orderId);
      pendingOrderPatchesRef.current.delete(orderId);
      setOrders((prev) => prev.filter((o) => o.id !== orderId));
      setKitchenOrders((prev) => prev.filter((o) => o.id !== orderId));
      void fsDeleteOrder(orderId);
      showToast('Cuenta eliminada definitivamente');
    },
    [showToast]
  );

  const reprintOrderReceipt = useCallback(
    (order: OrderDoc) => {
      const items = parseCartItems(order.itemsJson);
      const html = generateOrderReceiptHtml(order, items, config, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Copia Factura #${order.orderNumber}`, html });
    },
    [config, paperWidth]
  );

  const printKitchenComanda = useCallback(
    (order: OrderDoc) => {
      const items = parseCartItems(order.itemsJson);
      const html = generateKitchenTicketHtml(order, items, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Comanda Cocina #${order.orderNumber}`, html });
    },
    [paperWidth]
  );

  const restockSupply = useCallback(
    async (supplyId: string, amount: number) => {
      setSupplies((prev) =>
        prev.map((s) =>
          s.id === supplyId
            ? { ...s, currentStock: Math.max(0, s.currentStock + amount), outOfStock: amount > 0 ? false : s.outOfStock }
            : s
        )
      );
      void fsRestockSupply(supplyId, amount);
      showToast('Stock actualizado');
    },
    [showToast]
  );

  const adjustSupplyStock = useCallback(
    async (supplyId: string, delta: number, currentStock: number) => {
      setSupplies((prev) =>
        prev.map((s) => {
          if (s.id !== supplyId) return s;
          const next = Math.max(0, s.currentStock + delta);
          return { ...s, currentStock: next, outOfStock: next > 0 ? false : s.outOfStock };
        })
      );
      void fsAdjustSupplyStock(supplyId, delta, currentStock);
      showToast(`Stock ajustado (${delta > 0 ? `+${delta}` : delta})`);
    },
    [showToast]
  );

  const setSupplyStock = useCallback(
    async (supplyId: string, newStock: number) => {
      const safe = Math.max(0, newStock);
      setSupplies((prev) =>
        prev.map((s) =>
          s.id === supplyId
            ? { ...s, currentStock: safe, outOfStock: safe > 0 ? false : s.outOfStock }
            : s
        )
      );
      void fsSetSupplyStock(supplyId, newStock);
      showToast('Cantidad de inventario actualizada');
    },
    [showToast]
  );

  const setSupplyOutOfStock = useCallback(
    async (supplyId: string, outOfStock: boolean) => {
      setSupplies((prev) =>
        prev.map((s) => (s.id === supplyId ? { ...s, outOfStock } : s))
      );
      void fsSetSupplyOutOfStock(supplyId, outOfStock);
      showToast(
        outOfStock
          ? '⛔ Insumo marcado SIN EXISTENCIA (platos ocultos del menú)'
          : '✅ Insumo habilitado como DISPONIBLE'
      );
    },
    [showToast]
  );

  const saveSupply = useCallback(
    async (supply: SupplyDoc) => {
      const savedId = await fsSaveSupply(supply);
      setSupplies((prev) => {
        const next = { ...supply, id: savedId };
        const idx = prev.findIndex((s) => s.id === savedId);
        if (idx >= 0) {
          const copy = [...prev];
          copy[idx] = next;
          return copy;
        }
        return [...prev, next];
      });
      showToast('Insumo guardado');
    },
    [showToast]
  );

  const deleteSupply = useCallback(
    async (supplyId: string) => {
      setSupplies((prev) => prev.filter((s) => s.id !== supplyId));
      void fsDeleteSupply(supplyId);
      showToast('Insumo eliminado');
    },
    [showToast]
  );

  const saveMenuItem = useCallback(
    async (item: MenuItemDoc) => {
      const savedId = await fsSaveMenuItem(item);
      setMenuItems((prev) => {
        const next = { ...item, id: savedId };
        const idx = prev.findIndex((m) => m.id === savedId);
        if (idx >= 0) {
          const copy = [...prev];
          copy[idx] = next;
          return copy;
        }
        return [...prev, next];
      });
      showToast('Plato guardado en el menú');
    },
    [showToast]
  );

  const deleteMenuItem = useCallback(
    async (itemId: string) => {
      setMenuItems((prev) => prev.filter((m) => m.id !== itemId));
      void fsDeleteMenuItem(itemId);
      showToast('Plato eliminado del menú');
    },
    [showToast]
  );

  const generateClosure = useCallback(
    async (closureType: 'DIARIO' | 'SEMANAL' | 'MENSUAL', notes = '') => {
      const now = Date.now();
      const isDailyShift = closureType === 'DIARIO';
      let startDate: number;
      let relevant: OrderDoc[];

      if (isDailyShift) {
        const shiftStartFallback = new Date(now);
        shiftStartFallback.setHours(0, 0, 0, 0);
        relevant = activeShiftOrders;
        if (lastShiftClosureTimestamp > 0) {
          startDate = lastShiftClosureTimestamp;
        } else if (relevant.length > 0) {
          startDate = Math.min(...relevant.map((o) => o.timestamp || now));
        } else {
          startDate = shiftStartFallback.getTime();
        }
      } else {
        const start = new Date(now);
        if (closureType === 'SEMANAL') {
          start.setDate(start.getDate() - 7);
        } else {
          start.setDate(start.getDate() - 30);
        }
        startDate = start.getTime();
        relevant = orders.filter(
          (o) => o.timestamp >= startDate && o.timestamp <= now && o.status !== 'CANCELADO'
        );
      }

      const netSalesUsd = relevant.reduce((s, o) => s + (o.totalUsd || 0), 0);
      const netSalesBs = relevant.reduce((s, o) => s + (o.totalBs || 0), 0);
      const totalTipsUsd = relevant.reduce((s, o) => s + (o.tipUsd || 0), 0);
      const totalTipsBs = relevant.reduce((s, o) => s + (o.tipBs || 0), 0);

      const otherTotals: Record<string, number> = {};
      for (const o of relevant) {
        if ((o.amountOtherCurrency || 0) > 0 && o.otherCurrencyCode) {
          otherTotals[o.otherCurrencyCode] =
            (otherTotals[o.otherCurrencyCode] || 0) + (o.amountOtherCurrency || 0);
        }
      }
      const totalOtherCurrencySummary = Object.entries(otherTotals)
        .map(([code, amt]) => `${amt.toFixed(2)} ${code}`)
        .join(' • ');

      const sortedRelevant = [...relevant].sort((a, b) => (a.orderNumber || 0) - (b.orderNumber || 0));
      const firstOrderNumber = sortedRelevant.length > 0 ? sortedRelevant[0].orderNumber || 0 : 0;
      const lastOrderNumber =
        sortedRelevant.length > 0 ? sortedRelevant[sortedRelevant.length - 1].orderNumber || 0 : 0;

      const tableBreakdown: ClosureTableEntry[] = sortedRelevant.map((o) => ({
        orderNumber: o.orderNumber,
        tableOrDestination: o.tableOrDestination || 'Mesa',
        customerName: o.customerName || 'Cliente',
        netUsd: o.totalUsd || 0,
        tipUsd: o.tipUsd || 0,
        totalPaidUsd: (o.totalUsd || 0) + (o.tipUsd || 0),
        totalPaidBs: (o.totalBs || 0) + (o.tipBs || 0),
        paymentMethod: o.paymentMethod || 'PENDIENTE',
        paymentCurrency: o.paymentCurrency || 'USD',
        isPaid: Boolean(o.isPaid),
        timestamp: o.timestamp || 0
      }));

      const nextNum = closures.reduce((m, c) => Math.max(m, c.closureNumber || 0), 0) + 1;
      const payload = {
        closureType,
        closureNumber: nextNum,
        timestamp: now,
        startDate,
        endDate: now,
        totalSalesUsd: netSalesUsd + totalTipsUsd,
        totalSalesBs: netSalesBs + totalTipsBs,
        netSalesUsd,
        netSalesBs,
        totalTipsUsd,
        totalTipsBs,
        totalUsdCash: relevant.reduce((s, o) => s + (o.amountUsdPaid || 0), 0),
        totalPagoMovilBs: relevant.reduce((s, o) => s + (o.amountPagoMovilBs || 0), 0),
        totalPuntoVentaBs: relevant.reduce((s, o) => s + (o.amountPuntoVentaBs || 0), 0),
        totalTransferBs: relevant.reduce((s, o) => s + (o.amountTransferBs || 0), 0),
        totalOtherCurrencySummary,
        orderCount: relevant.length,
        firstOrderNumber,
        lastOrderNumber,
        closedBy: loggedUser?.displayName || 'Administrador',
        notes,
        tableBreakdownJson: JSON.stringify(tableBreakdown)
      };

      const saved = isDailyShift
        ? await fsSaveCashClosureAndTagOrders(
            payload,
            relevant.map((o) => o.id)
          )
        : await fsSaveCashClosure(payload);

      if (isDailyShift && relevant.length > 0) {
        const closedIds = new Set(relevant.map((o) => o.id));
        setOrders((prev) =>
          prev.map((ord) => {
            if (!closedIds.has(ord.id)) return ord;
            const tagged = { ...ord, closureId: saved.id };
            pendingOrderPatchesRef.current.set(ord.id, tagged);
            return tagged;
          })
        );
      }

      const html = generateClosureReceiptHtml(saved, config, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Cierre ${closureType} #${saved.closureNumber}`, html });
      showToast(
        isDailyShift
          ? `¡Cierre de jornada #${saved.closureNumber} listo! La próxima factura inicia en #1.`
          : `¡Cierre ${closureType} #${saved.closureNumber} generado!`
      );
    },
    [orders, activeShiftOrders, lastShiftClosureTimestamp, closures, loggedUser, config, paperWidth, showToast]
  );

  const reprintClosure = useCallback(
    (closure: ClosureDoc) => {
      const html = generateClosureReceiptHtml(closure, config, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Cierre ${closure.closureType} #${closure.closureNumber}`, html });
    },
    [config, paperWidth]
  );

  const recordTipPayout = useCallback(
    async (params: { amountUsd: number; paidTo: string; notes?: string; isFullSettlement?: boolean }) => {
      if (params.amountUsd <= 0) {
        showToast('El monto de pago debe ser mayor a $0.00');
        return;
      }
      const rate = config.exchangeRateUsdToBs || 65;
      const saved = await fsSaveTipPayout({
        amountUsd: params.amountUsd,
        amountBs: params.amountUsd * rate,
        paidTo: params.paidTo.trim() || 'Personal de Turno',
        notes: params.notes || '',
        paidBy: loggedUser?.displayName || 'Administrador',
        timestamp: Date.now(),
        isFullSettlement: Boolean(params.isFullSettlement)
      });
      setTipPayouts((prev) => [saved, ...prev.filter((p) => p.id !== saved.id)]);
      showToast(`💵 Pago de propina registrado: $${params.amountUsd.toFixed(2)}`);
    },
    [config.exchangeRateUsdToBs, loggedUser, showToast]
  );

  const settleAllTips = useCallback(
    async (paidTo = 'Personal de Turno', notes = 'Liquidación total de propinas acumuladas') => {
      if (tipStats.remainingUsd <= 0.009) {
        showToast('No hay propinas pendientes por liquidar');
        return;
      }
      await recordTipPayout({
        amountUsd: tipStats.remainingUsd,
        paidTo,
        notes,
        isFullSettlement: true
      });
    },
    [tipStats.remainingUsd, recordTipPayout, showToast]
  );

  const deleteTipPayout = useCallback(
    async (payoutId: string) => {
      setTipPayouts((prev) => prev.filter((p) => p.id !== payoutId));
      await fsDeleteTipPayout(payoutId);
      showToast('Registro de pago de propina eliminado');
    },
    [showToast]
  );

  const recordInternalConsumption = useCallback(
    async (params: {
      consumerGroup: InternalConsumptionGroup;
      consumerName: string;
      items: InternalConsumptionItem[];
      totalValueUsd: number;
      notes?: string;
    }) => {
      const rate = config.exchangeRateUsdToBs || 65;
      const hasMenu = params.items.some((i) => i.kind === 'MENU');
      const hasSupply = params.items.some((i) => i.kind === 'SUPPLY');
      const itemSource = hasMenu && hasSupply ? 'MIXTO' : hasSupply ? 'SUPPLY' : 'MENU';
      const summary = params.items
        .map((it) => {
          const ex = it.excludedIngredientNames?.length
            ? ` (SIN ${it.excludedIngredientNames.join(', ')})`
            : '';
          return `${it.quantity}${it.unit && it.kind === 'SUPPLY' ? it.unit : 'x'} ${it.name}${ex}`;
        })
        .join(' • ');

      const saved = await fsRecordInternalConsumption(
        {
          timestamp: Date.now(),
          consumerGroup: params.consumerGroup,
          consumerName: params.consumerName.trim() || (params.consumerGroup === 'JEFES' ? 'Jefe / Dueño' : params.consumerGroup === 'FAMILIARES' ? 'Familiar' : 'Trabajador'),
          itemSource,
          itemsSummary: summary,
          deductedItemsJson: JSON.stringify(params.items),
          totalValueUsd: Math.max(0, params.totalValueUsd),
          exchangeRate: rate,
          totalValueBs: Math.max(0, params.totalValueUsd) * rate,
          notes: (params.notes || '').trim(),
          recordedBy: loggedUser?.displayName || 'Administrador'
        },
        params.items,
        menuItems,
        supplies
      );
      setInternalConsumptions((prev) => [saved, ...prev.filter((c) => c.id !== saved.id)]);
      showToast(`🏠 Consumo interno descontado del inventario ($${saved.totalValueUsd.toFixed(2)})`);
      return saved;
    },
    [config.exchangeRateUsdToBs, loggedUser, menuItems, supplies, showToast]
  );

  const deleteInternalConsumption = useCallback(
    async (entry: InternalConsumptionDoc, restoreStock = true) => {
      setInternalConsumptions((prev) => prev.filter((c) => c.id !== entry.id));
      await fsDeleteInternalConsumption(entry, restoreStock, menuItems, supplies);
      showToast(restoreStock ? 'Consumo eliminado y stock restaurado' : 'Registro de consumo eliminado');
    },
    [menuItems, supplies, showToast]
  );

  const recordInternalConsumptionPayment = useCallback(
    async (entry: InternalConsumptionDoc, amountUsd: number, method = 'DESCUENTO_NOMINA', note = '') => {
      const updated = await fsRecordInternalConsumptionPayment(
        entry,
        amountUsd,
        method,
        note,
        loggedUser?.displayName || 'Administrador',
        config.exchangeRateUsdToBs || 65
      );
      setInternalConsumptions((prev) => prev.map((c) => (c.id === updated.id ? updated : c)));
      showToast(`💳 Descuento/abono registrado para ${entry.consumerName}`);
      return updated;
    },
    [config.exchangeRateUsdToBs, loggedUser, showToast]
  );

  const settleEmployeeConsumptions = useCallback(
    async (entries: InternalConsumptionDoc[], method = 'DESCUENTO_NOMINA', note = 'Liquidación de consumos') => {
      const updatedList = await fsSettleEmployeeConsumptions(
        entries,
        method,
        note,
        loggedUser?.displayName || 'Administrador',
        config.exchangeRateUsdToBs || 65
      );
      if (updatedList.length > 0) {
        const byId = new Map(updatedList.map((u) => [u.id, u]));
        setInternalConsumptions((prev) => prev.map((c) => byId.get(c.id) || c));
        showToast(`✅ ${updatedList.length} factura(s) saldadas y descontadas`);
      }
      return updatedList;
    },
    [config.exchangeRateUsdToBs, loggedUser, showToast]
  );

  const printInternalConsumptionVoucher = useCallback(
    (entry: InternalConsumptionDoc) => {
      const html = generateInternalConsumptionHtml(entry, config, paperWidth);
      printThermalHtml(html);
      setTicketModal({ title: `Vale Consumo Interno — ${entry.consumerName}`, html });
    },
    [config, paperWidth]
  );

  const setTvCustomMusicFile = useCallback(
    async (file: File | null) => {
      if (!file) {
        if (customObjectUrlRef.current) {
          URL.revokeObjectURL(customObjectUrlRef.current);
          customObjectUrlRef.current = null;
        }
        setTvCustomMusicName('');
        setTvCustomMusicUrl('');
        try {
          localStorage.removeItem('parrilla_tv_custom_music_name');
          localStorage.removeItem('parrilla_tv_custom_music_data');
        } catch {
          // ignore
        }
        return;
      }

      if (customObjectUrlRef.current) {
        URL.revokeObjectURL(customObjectUrlRef.current);
        customObjectUrlRef.current = null;
      }

      const objectUrl = URL.createObjectURL(file);
      customObjectUrlRef.current = objectUrl;
      setTvCustomMusicName(file.name);
      setTvCustomMusicUrl(objectUrl);
      setTvBgMusicTrack('CUSTOM_FILE');
      setTvBgMusicEnabled(true);

      try {
        localStorage.setItem('parrilla_tv_custom_music_name', file.name);
        if (file.size <= 1_800_000) {
          const dataUrl = await new Promise<string>((resolve, reject) => {
            const reader = new FileReader();
            reader.onload = () => resolve(String(reader.result || ''));
            reader.onerror = () => reject(reader.error);
            reader.readAsDataURL(file);
          });
          if (dataUrl) {
            localStorage.setItem('parrilla_tv_custom_music_data', dataUrl);
          }
        }
      } catch {
        // QuotaExceeded or ignore: objectUrl works for this session
      }
      showToast(`🎵 Música TV cargada: ${file.name}`);
    },
    [setTvBgMusicEnabled, setTvBgMusicTrack, showToast]
  );

  // Puente Automático de Impresión PC (SAT 15T2U): escucha print_jobs en Firebase e imprime al instante sin pedir confirmación
  useEffect(() => {
    if (!loggedUser || !isPcPrintBridgeEnabled) return;
    const now = Date.now();
    const recentPending = printJobs.filter(
      (j) =>
        j.status === 'pendiente' &&
        !processingPrintIdsRef.current.has(j.id) &&
        now - (j.createdAt || now) < 20 * 60 * 1000
    );
    if (recentPending.length === 0) return;

    for (const job of recentPending) {
      processingPrintIdsRef.current.add(job.id);
      void (async () => {
        try {
          await fsUpdatePrintJobStatus(job.id, 'imprimiendo');
          printThermalHtml(job.html);
          await fsUpdatePrintJobStatus(job.id, 'impreso', { printedAt: Date.now(), errorMessage: '' });
          showToast(`🖨️ Imprimiendo vía puente 15T2U: ${job.title}`);
        } catch (err) {
          const errMsg = err instanceof Error ? err.message : 'Error enviando a impresora 15T2U';
          await fsUpdatePrintJobStatus(job.id, 'error', { errorMessage: errMsg }).catch(() => {});
        } finally {
          setTimeout(() => processingPrintIdsRef.current.delete(job.id), 8000);
        }
      })();
    }
  }, [loggedUser, isPcPrintBridgeEnabled, printJobs, showToast]);

  const sendPrintJobToPc = useCallback(
    async (params: {
      jobType: PrintJobType;
      order?: OrderDoc;
      title: string;
      html: string;
      paperWidth?: PaperWidth;
      itemsSummary?: string;
      totalUsd?: number;
      tableOrDestination?: string;
      customerName?: string;
    }) => {
      const rate = params.order?.exchangeRate || config.exchangeRateUsdToBs || 65;
      const totalUsd = params.totalUsd ?? params.order?.totalUsd ?? 0;
      const isMobileUa =
        typeof navigator !== 'undefined' && /Android|iPhone|iPad|iPod|Mobile/i.test(navigator.userAgent);
      const saved = await fsEnqueuePrintJob({
        jobType: params.jobType,
        orderId: params.order?.id || '',
        orderNumber: params.order?.orderNumber || 0,
        tableOrDestination: params.tableOrDestination || params.order?.tableOrDestination || 'General',
        customerName: params.customerName || params.order?.customerName || 'Cliente',
        itemsSummary:
          params.itemsSummary ||
          (params.order
            ? parseCartItems(params.order.itemsJson)
                .map((i) => `${i.quantity}x ${i.dishName}`)
                .join(', ')
            : params.title),
        totalUsd,
        totalBs: Number((totalUsd * rate).toFixed(2)),
        exchangeRate: rate,
        paperWidth: params.paperWidth || paperWidth,
        title: params.title,
        html: params.html,
        requestedBy: loggedUser?.displayName || 'Dispositivo',
        sourcePlatform: isMobileUa ? 'WEB_MOBILE' : 'WEB_PC'
      });
      setPrintJobs((prev) => [saved, ...prev.filter((p) => p.id !== saved.id)]);
      showToast(`🖨️ Enviado a impresora de PC (15T2U): ${params.title}`);
      return saved;
    },
    [config.exchangeRateUsdToBs, loggedUser, paperWidth, showToast]
  );

  const reprintPrintJob = useCallback(
    async (job: PrintJobDoc) => {
      try {
        printThermalHtml(job.html);
        await fsUpdatePrintJobStatus(job.id, 'impreso', { printedAt: Date.now(), errorMessage: '' });
        showToast(`🖨️ Reimpreso en SAT 15T2U: ${job.title}`);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Error reimprimiendo';
        await fsUpdatePrintJobStatus(job.id, 'error', { errorMessage: msg }).catch(() => {});
      }
    },
    [showToast]
  );

  const deletePrintJob = useCallback(async (jobId: string) => {
    setPrintJobs((prev) => prev.filter((j) => j.id !== jobId));
    await fsDeletePrintJob(jobId);
  }, []);

  const saveConfig = useCallback(
    async (cfg: BusinessConfigDoc) => {
      setConfig(cfg);
      void fsSaveBusinessConfig(cfg);
      showToast('Configuración guardada');
    },
    [showToast]
  );

  const saveUser = useCallback(
    async (user: SystemUserDoc, previousUsername?: string | null) => {
      const targetId = user.username.trim().toLowerCase();
      setSystemUsers((prev) => {
        const filtered = prev.filter(
          (u) =>
            u.username.toLowerCase() !== targetId &&
            (!previousUsername || u.username.toLowerCase() !== previousUsername.trim().toLowerCase())
        );
        return [...filtered, { ...user, id: targetId, username: targetId }].sort((a, b) =>
          a.username.localeCompare(b.username)
        );
      });
      await fsSaveSystemUser(user, previousUsername);
      showToast(`Usuario '${user.username}' guardado`);
    },
    [showToast]
  );

  const deleteUser = useCallback(
    async (username: string) => {
      await fsDeleteSystemUser(username);
      setSystemUsers((prev) => prev.filter((u) => u.username.toLowerCase() !== username.toLowerCase()));
      showToast(`Usuario '${username}' eliminado`);
    },
    [showToast]
  );

  const settleCustomerDebtGroup = useCallback(
    async (group: CustomerDebtGroup, paymentMethod: string, paymentCurrency = 'USD') => {
      const now = Date.now();
      for (const ord of group.orders) {
        const rate = ord.exchangeRate || config.exchangeRateUsdToBs || 65;
        const isVes = paymentCurrency === 'VES';
        const patched: OrderDoc = {
          ...ord,
          isPaid: true,
          paymentMethod,
          paymentCurrency,
          amountUsdPaid: isVes ? 0 : ord.totalUsd,
          amountPagoMovilBs: paymentMethod === 'PAGO_MOVIL' ? ord.totalUsd * rate : 0,
          amountPuntoVentaBs: paymentMethod === 'PUNTO_VENTA' ? ord.totalUsd * rate : 0,
          amountTransferBs: paymentMethod === 'TRANSFERENCIA' ? ord.totalUsd * rate : 0,
          tipUsd: 0,
          tipBs: 0,
          noTip: true,
          referenceCode: 'LIQUIDACION_ACUMULADA',
          paidAt: now
        };
        pendingOrderPatchesRef.current.set(ord.id, patched);
      }
      const ids = new Set(group.orders.map((o) => o.id));
      setOrders((prev) =>
        prev.map((o) => (ids.has(o.id) ? pendingOrderPatchesRef.current.get(o.id) || o : o))
      );
      setKitchenOrders((prev) =>
        prev.map((o) => (ids.has(o.id) ? pendingOrderPatchesRef.current.get(o.id) || o : o))
      );
      showToast(`✅ Deuda de ${group.customerName} ($${group.totalDebtUsd.toFixed(2)}) liquidada`);
      void fsMarkMultipleOrdersAsPaid(group.orders, {
        paymentMethod,
        paymentCurrency,
        amountUsdPaid: 0,
        amountPagoMovilBs: 0,
        amountPuntoVentaBs: 0,
        referenceCode: 'LIQUIDACION_ACUMULADA',
        paidAt: now
      });
    },
    [config.exchangeRateUsdToBs, showToast]
  );

  const sendUrgentAlert = useCallback(
    async (params: {
      targetUsername: string;
      targetDisplayName: string;
      title: string;
      message: string;
      isHighVolumeAlarm: boolean;
    }) => {
      if (!loggedUser) return;
      const created = await fsSendUrgentAlert({
        senderUsername: loggedUser.username,
        senderName: loggedUser.displayName,
        targetUsername: params.targetUsername,
        targetDisplayName: params.targetDisplayName,
        title: params.title.trim() || 'Mensaje Urgente',
        message: params.message.trim(),
        isHighVolumeAlarm: params.isHighVolumeAlarm,
        createdAt: Date.now(),
        status: 'ACTIVE',
        respondedAt: 0,
        respondedByUsername: '',
        respondedByName: '',
        responseText: ''
      });
      setUrgentAlerts((prev) => [created, ...prev.filter((a) => a.id !== created.id)]);
      showToast(`🚨 Mensaje enviado a ${params.targetDisplayName}`);
    },
    [loggedUser, showToast]
  );

  const respondToUrgentAlert = useCallback(
    async (alertId: string, responseText: string) => {
      if (!loggedUser || !responseText.trim()) return;
      const now = Date.now();
      setUrgentAlerts((prev) =>
        prev.map((a) =>
          a.id === alertId
            ? {
                ...a,
                status: 'RESPONDED',
                respondedAt: now,
                respondedByUsername: loggedUser.username,
                respondedByName: loggedUser.displayName,
                responseText: responseText.trim()
              }
            : a
        )
      );
      await fsRespondToUrgentAlert(alertId, loggedUser.username, loggedUser.displayName, responseText);
      showToast('✅ Respuesta enviada. Alarma detenida.');
    },
    [loggedUser, showToast]
  );

  const toggleUserAlarmSound = useCallback(
    async (username: string, enabled: boolean) => {
      setSystemUsers((prev) =>
        prev.map((u) => (u.username.toLowerCase() === username.toLowerCase() ? { ...u, alarmSoundEnabled: enabled } : u))
      );
      await fsUpdateUserAlarmSound(username, enabled);
      showToast(enabled ? `🔊 Alarma activada para @${username}` : `🔇 Alarma silenciada para @${username}`);
    },
    [showToast]
  );

  const clearTestOrdersAndClosures = useCallback(async () => {
    if (loggedUser?.username?.trim().toLowerCase() !== 'admin') {
      showToast('Esta función solo está habilitada para el administrador principal (admin)');
      return { deletedOrders: 0, deletedClosures: 0 };
    }
    const res = await fsClearTestOrdersAndClosures();
    pendingOrderPatchesRef.current.clear();
    pendingDeletedIdsRef.current.clear();
    setOrders([]);
    setKitchenOrders([]);
    setClosures([]);
    showToast(
      `🧹 Limpieza lista: ${res.deletedOrders} pedidos y ${res.deletedClosures} cierres eliminados (Menú, Inventario y Usuarios intactos)`
    );
    return res;
  }, [loggedUser, showToast]);

  return (
    <AppContext.Provider
      value={{
        loggedUser,
        simulateStaff,
        setSimulateStaff,
        currentScreen,
        setCurrentScreen,
        isCleanViewMode,
        setCleanViewMode,
        toggleCleanViewMode,
        isHeaderCollapsed,
        setHeaderCollapsed,
        appTheme,
        setAppTheme,
        toggleAppTheme,
        isTvDisplayMode,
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
        setTvCustomMusicFile,
        printJobs,
        isPcPrintBridgeEnabled,
        setPcPrintBridgeEnabled,
        sendPrintJobToPc,
        reprintPrintJob,
        deletePrintJob,
        pushStatus,
        enablePushNotifications,
        refreshPushStatus,
        sendTestNotification,
        paperWidth,
        setPaperWidth,
        isOnline,
        hasPendingSync,
        kitchenSyncMeta,
        reconnectCloud,
        kitchenAlertTone,
        setKitchenAlertTone,
        previewKitchenAlertTone,
        stopKitchenAlertPreview,
        supplies,
        menuItems,
        orders,
        kitchenOrders,
        unpaidOrders,
        todayUnpaidOrders,
        previousDaysDebtGroups,
        paidOrders,
        activeShiftOrders,
        lastShiftClosureTimestamp,
        nextOrderNumber,
        closures,
        tipPayouts,
        tipStats,
        internalConsumptions,
        customers,
        urgentAlerts,
        activeAlarmForMe,
        config,
        systemUsers,
        criticalSupplies,
        restockRecommendations,
        cart,
        customerName,
        setCustomerName,
        customerPhone,
        setCustomerPhone,
        tableOrDestination,
        setTableOrDestination,
        selectRegisteredCustomer,
        saveCustomer,
        deleteCustomer,
        toast,
        showToast,
        ticketModal,
        closeTicketModal: () => setTicketModal(null),
        openTicketModal: (title, html) => setTicketModal({ title, html }),
        login,
        logout,
        addToCart,
        updateCartQuantity,
        updateCartItem,
        clearCart,
        submitFastOrderToKitchen,
        submitOrderAndCheckout,
        markOrderPaid,
        quickPayOrderCash,
        editOpenOrder,
        updateOrderStatus,
        cancelOrder,
        deleteOrder,
        reprintOrderReceipt,
        printKitchenComanda,
        restockSupply,
        adjustSupplyStock,
        setSupplyStock,
        setSupplyOutOfStock,
        saveSupply,
        deleteSupply,
        saveMenuItem,
        deleteMenuItem,
        generateClosure,
        reprintClosure,
        recordTipPayout,
        settleAllTips,
        deleteTipPayout,
        recordInternalConsumption,
        deleteInternalConsumption,
        recordInternalConsumptionPayment,
        settleEmployeeConsumptions,
        printInternalConsumptionVoucher,
        saveConfig,
        saveUser,
        deleteUser,
        settleCustomerDebtGroup,
        sendUrgentAlert,
        respondToUrgentAlert,
        toggleUserAlarmSound,
        clearTestOrdersAndClosures
      }}
    >
      {children}
    </AppContext.Provider>
  );
};

export function useApp() {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
