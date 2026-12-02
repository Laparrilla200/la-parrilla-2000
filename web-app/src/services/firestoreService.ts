import {
  collection,
  deleteDoc,
  doc,
  enableNetwork,
  getDoc,
  getDocs,
  increment,
  limit,
  onSnapshot,
  orderBy,
  query,
  setDoc,
  updateDoc,
  where,
  writeBatch,
  type Query,
  type Unsubscribe
} from 'firebase/firestore';
import { db } from '../firebase';
import {
  DEFAULT_CONFIG,
  parseCartItems,
  parseExtras,
  parseFlavorOptions,
  parseIngredients,
  parseInternalConsumptionItems,
  parseInternalConsumptionPayments,
  type BusinessConfigDoc,
  type CartOrderItem,
  type ClosureDoc,
  type CustomerDoc,
  type FcmTokenDoc,
  type IngredientRequirement,
  type InternalConsumptionDoc,
  type InternalConsumptionItem,
  type InternalConsumptionPayment,
  type MenuItemDoc,
  type OrderDoc,
  type PrintJobDoc,
  type PrintJobStatus,
  type SupplyDoc,
  type SystemUserDoc,
  type TipPayoutDoc,
  type UrgentAlertDoc
} from '../types/models';

import {
  mirrorOrderPaymentToRtdbLive,
  mirrorOrderStatusToRtdbLive,
  mirrorOrderToRtdbLive,
  removeOrderFromRtdbLive
} from './kitchenLiveSync';

export interface SyncMeta {
  fromCache: boolean;
  hasPendingWrites: boolean;
  error?: boolean;
}

/**
 * Ejecuta escrituras sin bloquear la UI si el servidor tarda en responder.
 * Firestore con persistentLocalCache persiste localmente en IndexedDB al instante.
 */
export async function offlineSafeWrite<T>(promise: Promise<T>, timeoutMs = 250): Promise<T | undefined> {
  return Promise.race([
    promise.catch((err) => {
      console.warn('Aviso escritura Firestore (reintentará en segundo plano):', err);
      return undefined;
    }),
    new Promise<undefined>((resolve) => setTimeout(() => resolve(undefined), timeoutMs))
  ]);
}

export async function reconnectFirestoreNetwork(): Promise<void> {
  try {
    await Promise.race([
      enableNetwork(db),
      new Promise<void>((resolve) => setTimeout(resolve, 3000))
    ]);
  } catch (err) {
    console.warn('No se pudo reactivar red Firestore:', err);
  }
}

function createResilientCollectionSub<T>(
  collectionName: string,
  mapDoc: (id: string, data: Record<string, unknown>) => T,
  sortFn: (a: T, b: T) => number,
  cb: (items: T[]) => void,
  onMeta?: (meta: SyncMeta) => void,
  buildQuery?: () => Query
): Unsubscribe {
  let active = true;
  let innerUnsub: Unsubscribe | null = null;
  let retryTimer: ReturnType<typeof setTimeout> | null = null;
  let attempt = 0;

  const start = () => {
    if (!active) return;
    innerUnsub?.();
    const targetQuery = buildQuery ? buildQuery() : collection(db, collectionName);
    innerUnsub = onSnapshot(
      targetQuery,
      { includeMetadataChanges: true },
      (snap) => {
        attempt = 0;
        const list = snap.docs
          .map((d) => mapDoc(d.id, d.data() as Record<string, unknown>))
          .sort(sortFn);
        cb(list);
        onMeta?.({
          fromCache: snap.metadata.fromCache,
          hasPendingWrites: snap.metadata.hasPendingWrites,
          error: false
        });
      },
      (err) => {
        console.warn(`Error en listener '${collectionName}', reintentando:`, err);
        onMeta?.({ fromCache: true, hasPendingWrites: false, error: true });
        if (!active) return;
        const delay = Math.min(20000, 1500 * Math.pow(2, Math.min(attempt, 4)));
        attempt += 1;
        retryTimer = setTimeout(start, delay);
      }
    );
  };

  start();
  return () => {
    active = false;
    if (retryTimer) clearTimeout(retryTimer);
    innerUnsub?.();
  };
}

export function subscribeSupplies(
  cb: (items: SupplyDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<SupplyDoc>(
    'supplies',
    (id, data) => ({ ...(data as unknown as SupplyDoc), id }),
    (a, b) => (a.name || '').localeCompare(b.name || ''),
    cb,
    onMeta
  );
}

export function subscribeMenu(
  cb: (items: MenuItemDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<MenuItemDoc>(
    'menu',
    (id, data) => ({ ...(data as unknown as MenuItemDoc), id }),
    (a, b) => (a.name || '').localeCompare(b.name || ''),
    cb,
    onMeta
  );
}

function mapOrderDoc(id: string, data: Record<string, unknown>): OrderDoc {
  const raw = data as unknown as OrderDoc & { paid?: boolean };
  return {
    ...raw,
    id,
    isPaid: Boolean(raw.isPaid ?? raw.paid),
    paidAt: Number(raw.paidAt || 0)
  };
}

export function subscribeOrders(
  cb: (items: OrderDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void,
  maxRecent = 120
): Unsubscribe {
  let active = true;
  const buckets: {
    recent: Map<string, OrderDoc>;
    unpaid: Map<string, OrderDoc>;
    recentPaid: Map<string, OrderDoc>;
  } = {
    recent: new Map(),
    unpaid: new Map(),
    recentPaid: new Map()
  };

  const emit = (fromCache: boolean, hasPendingWrites: boolean, error = false) => {
    if (!active) return;
    const merged = new Map<string, OrderDoc>();
    // Primero recientes, luego pagadas recientes, luego impagas (último orden gana en frescura)
    for (const [id, ord] of buckets.recent) merged.set(id, ord);
    for (const [id, ord] of buckets.recentPaid) {
      const prev = merged.get(id);
      if (!prev || Number(ord.paidAt || 0) >= Number(prev.paidAt || 0)) {
        merged.set(id, ord);
      }
    }
    for (const [id, ord] of buckets.unpaid) {
      const prev = merged.get(id);
      // Si otra consulta ya refleja isPaid = true más reciente, respetar el pagado
      if (!prev || (!prev.isPaid && !ord.isPaid)) {
        merged.set(id, ord);
      }
    }
    const list = Array.from(merged.values()).sort(
      (a, b) => (b.timestamp || 0) - (a.timestamp || 0)
    );
    cb(list);
    onMeta?.({ fromCache, hasPendingWrites, error });
  };

  const listenBucket = (
    bucketKey: keyof typeof buckets,
    buildQuery: () => Query
  ): Unsubscribe => {
    let innerUnsub: Unsubscribe | null = null;
    let retryTimer: ReturnType<typeof setTimeout> | null = null;
    let attempt = 0;

    const start = () => {
      if (!active) return;
      innerUnsub?.();
      innerUnsub = onSnapshot(
        buildQuery(),
        { includeMetadataChanges: true },
        (snap) => {
          attempt = 0;
          const nextMap = new Map<string, OrderDoc>();
          for (const d of snap.docs) {
            nextMap.set(d.id, mapOrderDoc(d.id, d.data() as Record<string, unknown>));
          }
          buckets[bucketKey] = nextMap;
          emit(snap.metadata.fromCache, snap.metadata.hasPendingWrites, false);
        },
        (err) => {
          console.warn(`Error en listener 'orders/${bucketKey}', reintentando:`, err);
          onMeta?.({ fromCache: true, hasPendingWrites: false, error: true });
          if (!active) return;
          const delay = Math.min(20000, 1500 * Math.pow(2, Math.min(attempt, 4)));
          attempt += 1;
          retryTimer = setTimeout(start, delay);
        }
      );
    };

    start();
    return () => {
      if (retryTimer) clearTimeout(retryTimer);
      innerUnsub?.();
    };
  };

  const unsubs = [
    listenBucket('recent', () =>
      query(collection(db, 'orders'), orderBy('timestamp', 'desc'), limit(maxRecent))
    ),
    listenBucket('unpaid', () =>
      query(collection(db, 'orders'), where('isPaid', '==', false))
    ),
    listenBucket('recentPaid', () =>
      query(collection(db, 'orders'), orderBy('paidAt', 'desc'), limit(80))
    )
  ];

  return () => {
    active = false;
    unsubs.forEach((u) => u());
  };
}

export function subscribeClosures(
  cb: (items: ClosureDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<ClosureDoc>(
    'closures',
    (id, data) => ({ ...(data as unknown as ClosureDoc), id }),
    (a, b) => (b.timestamp || 0) - (a.timestamp || 0),
    cb,
    onMeta
  );
}

export function subscribeSystemUsers(
  cb: (users: SystemUserDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<SystemUserDoc>(
    'system_users',
    (id, data) => ({ ...(data as unknown as SystemUserDoc), id }),
    (a, b) => (a.username || '').localeCompare(b.username || ''),
    cb,
    onMeta
  );
}

export function subscribeCustomers(
  cb: (customers: CustomerDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<CustomerDoc>(
    'customers',
    (id, data) => ({ ...(data as unknown as CustomerDoc), id }),
    (a, b) => (b.lastVisitAt || 0) - (a.lastVisitAt || 0),
    cb,
    onMeta
  );
}

export function subscribeTipPayouts(
  cb: (payouts: TipPayoutDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<TipPayoutDoc>(
    'tip_payouts',
    (id, data) => ({ ...(data as unknown as TipPayoutDoc), id }),
    (a, b) => (b.timestamp || 0) - (a.timestamp || 0),
    cb,
    onMeta
  );
}

export function subscribeUrgentAlerts(
  cb: (alerts: UrgentAlertDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<UrgentAlertDoc>(
    'urgent_alerts',
    (id, data) => ({ ...(data as unknown as UrgentAlertDoc), id }),
    (a, b) => (b.createdAt || 0) - (a.createdAt || 0),
    cb,
    onMeta
  );
}

export function subscribeInternalConsumptions(
  cb: (items: InternalConsumptionDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<InternalConsumptionDoc>(
    'internal_consumptions',
    (id, data) => ({ ...(data as unknown as InternalConsumptionDoc), id }),
    (a, b) => (b.timestamp || 0) - (a.timestamp || 0),
    cb,
    onMeta
  );
}

export function subscribeConfig(
  cb: (config: BusinessConfigDoc) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  let active = true;
  let innerUnsub: Unsubscribe | null = null;
  let retryTimer: ReturnType<typeof setTimeout> | null = null;
  let attempt = 0;

  const start = () => {
    if (!active) return;
    innerUnsub?.();
    innerUnsub = onSnapshot(
      doc(db, 'business', 'config'),
      { includeMetadataChanges: true },
      (snap) => {
        attempt = 0;
        if (snap.exists()) {
          cb({ ...DEFAULT_CONFIG, ...(snap.data() as Partial<BusinessConfigDoc>), id: snap.id });
        } else {
          cb(DEFAULT_CONFIG);
        }
        onMeta?.({
          fromCache: snap.metadata.fromCache,
          hasPendingWrites: snap.metadata.hasPendingWrites,
          error: false
        });
      },
      (err) => {
        console.warn('Error en listener config, reintentando:', err);
        onMeta?.({ fromCache: true, hasPendingWrites: false, error: true });
        if (!active) return;
        const delay = Math.min(20000, 1500 * Math.pow(2, Math.min(attempt, 4)));
        attempt += 1;
        retryTimer = setTimeout(start, delay);
      }
    );
  };

  start();
  return () => {
    active = false;
    if (retryTimer) clearTimeout(retryTimer);
    innerUnsub?.();
  };
}

export async function authenticateSystemUser(
  username: string,
  password: string
): Promise<SystemUserDoc | null> {
  const cleanUser = username.trim().toLowerCase();
  const cleanPass = password.trim();
  if (!cleanUser || !cleanPass) return null;

  try {
    const snap = await getDoc(doc(db, 'system_users', cleanUser));
    if (snap.exists()) {
      const user = { ...(snap.data() as SystemUserDoc), id: snap.id };
      if (user.isActive !== false && user.password === cleanPass) {
        return user;
      }
      return null;
    }
  } catch (err) {
    console.warn('Error autenticando en Firestore:', err);
  }

  if (cleanUser === 'admin' && (cleanPass === 'admin200' || cleanPass === 'admin')) {
    await seedDefaultSystemUsersIfEmpty();
    return {
      id: 'admin',
      username: 'admin',
      password: cleanPass,
      displayName: 'Administrador Principal',
      role: 'ADMIN',
      createdAt: Date.now(),
      isActive: true,
      canUsePosApp: true,
      canUseKitchenApp: true,
      canUseBillingApp: true,
      canUseInventoryApp: true,
      canUseClosuresApp: true,
      canUseMenuApp: true,
      canUseSettingsApp: true,
      canAccessPc: true,
      canUsePosPc: true,
      canUseKitchenPc: true,
      canUseBillingPc: true,
      canUseInventoryPc: true,
      canUseReportsPc: true
    };
  }
  return null;
}

export async function seedDefaultSystemUsersIfEmpty(): Promise<void> {
  const snap = await getDocs(query(collection(db, 'system_users'), limit(1)));
  if (!snap.empty) return;

  const now = Date.now();
  const defaults: SystemUserDoc[] = [
    {
      id: 'admin',
      username: 'admin',
      password: 'admin200',
      displayName: 'Administrador Principal',
      role: 'ADMIN',
      createdAt: now,
      isActive: true,
      canUsePosApp: true,
      canUseKitchenApp: true,
      canUseBillingApp: true,
      canUseInventoryApp: true,
      canUseClosuresApp: true,
      canUseMenuApp: true,
      canUseSettingsApp: true,
      canAccessPc: true,
      canUsePosPc: true,
      canUseKitchenPc: true,
      canUseBillingPc: true,
      canUseInventoryPc: true,
      canUseReportsPc: true
    },
    {
      id: 'cajero',
      username: 'cajero',
      password: '1234',
      displayName: 'Cajero 1',
      role: 'STAFF',
      createdAt: now,
      isActive: true,
      canUsePosApp: true,
      canUseKitchenApp: true,
      canUseBillingApp: true,
      canUseInventoryApp: false,
      canUseClosuresApp: false,
      canUseMenuApp: false,
      canUseSettingsApp: false,
      canAccessPc: true,
      canUsePosPc: true,
      canUseKitchenPc: false,
      canUseBillingPc: true,
      canUseInventoryPc: false,
      canUseReportsPc: false
    },
    {
      id: 'cocina',
      username: 'cocina',
      password: '1234',
      displayName: 'Personal de Cocina',
      role: 'STAFF',
      createdAt: now,
      isActive: true,
      canUsePosApp: false,
      canUseKitchenApp: true,
      canUseBillingApp: false,
      canUseInventoryApp: true,
      canUseClosuresApp: false,
      canUseMenuApp: false,
      canUseSettingsApp: false,
      canAccessPc: true,
      canUsePosPc: false,
      canUseKitchenPc: true,
      canUseBillingPc: false,
      canUseInventoryPc: true,
      canUseReportsPc: false
    }
  ];

  await Promise.all(defaults.map((u) => setDoc(doc(db, 'system_users', u.id), u)));
}

export async function seedInitialDataIfEmpty(): Promise<void> {
  await seedDefaultSystemUsersIfEmpty();
  const suppliesSnap = await getDocs(query(collection(db, 'supplies'), limit(1)));
  if (!suppliesSnap.empty) return;

  const defaultSupplies: SupplyDoc[] = [
    { id: 'sup_carne_solomo', name: 'Carne Solomo de Cuerito', currentStock: 18.5, minStockThreshold: 5.0, unit: 'kg', costUsd: 6.5, recommendedRestock: 15.0 },
    { id: 'sup_punta_trasera', name: 'Punta Trasera Angus', currentStock: 12.0, minStockThreshold: 4.0, unit: 'kg', costUsd: 8.5, recommendedRestock: 10.0 },
    { id: 'sup_pollo_pechuga', name: 'Pechuga de Pollo', currentStock: 15.0, minStockThreshold: 5.0, unit: 'kg', costUsd: 4.2, recommendedRestock: 12.0 },
    { id: 'sup_chorizo', name: 'Chorizo Ahumado Parrillero', currentStock: 35.0, minStockThreshold: 10.0, unit: 'ud', costUsd: 1.0, recommendedRestock: 30.0 },
    { id: 'sup_morcilla', name: 'Morcilla Artesanal', currentStock: 20.0, minStockThreshold: 8.0, unit: 'ud', costUsd: 0.9, recommendedRestock: 20.0 },
    { id: 'sup_queso_llanero', name: 'Queso Llanero para Asar', currentStock: 8.0, minStockThreshold: 3.0, unit: 'kg', costUsd: 4.5, recommendedRestock: 8.0 },
    { id: 'sup_yuca', name: 'Yuca Lista para Freír/Hervir', currentStock: 25.0, minStockThreshold: 6.0, unit: 'kg', costUsd: 1.2, recommendedRestock: 20.0 },
    { id: 'sup_papas', name: 'Papas para Bastones Fritos', currentStock: 20.0, minStockThreshold: 6.0, unit: 'kg', costUsd: 1.5, recommendedRestock: 15.0 },
    { id: 'sup_pan_hamburguesa', name: 'Pan Artesanal Parrillero', currentStock: 30.0, minStockThreshold: 10.0, unit: 'ud', costUsd: 0.5, recommendedRestock: 30.0 },
    { id: 'sup_pan_pepito', name: 'Pan Baguette Pepito 30cm', currentStock: 18.0, minStockThreshold: 6.0, unit: 'ud', costUsd: 0.7, recommendedRestock: 20.0 },
    { id: 'sup_guasacaca', name: 'Guasacaca Especial de la Casa', currentStock: 6.5, minStockThreshold: 2.0, unit: 'lt', costUsd: 3.0, recommendedRestock: 5.0 },
    { id: 'sup_salsa_bbq', name: 'Salsa BBQ Ahumada 200', currentStock: 5.0, minStockThreshold: 1.5, unit: 'lt', costUsd: 3.5, recommendedRestock: 4.0 },
    { id: 'sup_salsa_ajo', name: 'Salsa de Ajo Criolla', currentStock: 4.0, minStockThreshold: 1.5, unit: 'lt', costUsd: 2.8, recommendedRestock: 4.0 },
    { id: 'sup_cebolla_asada', name: 'Cebolla & Pimentón Asados', currentStock: 7.0, minStockThreshold: 2.5, unit: 'kg', costUsd: 1.8, recommendedRestock: 6.0 },
    { id: 'sup_refresco', name: 'Refresco 1.5L Variados', currentStock: 24.0, minStockThreshold: 6.0, unit: 'ud', costUsd: 1.4, recommendedRestock: 24.0 },
    { id: 'sup_cerveza', name: 'Cerveza Polar Fría / Malta', currentStock: 48.0, minStockThreshold: 12.0, unit: 'ud', costUsd: 0.85, recommendedRestock: 48.0 }
  ];
  await Promise.all(defaultSupplies.map((s) => setDoc(doc(db, 'supplies', s.id), s)));

  const ing = (list: IngredientRequirement[]) => JSON.stringify(list);
  const defaultMenu: MenuItemDoc[] = [
    {
      id: 'dish_parrilla_familiar',
      name: 'Parrilla 200 Mixta Familiar (4 personas)',
      description: '400g Solomo, 300g Pollo, 2 Chorizos, 1 Morcilla, Yuca con Queso a la Plancha y Guasacaca.',
      category: 'Parrillas',
      priceUsd: 22.0,
      isAvailable: true,
      ingredientsJson: ing([
        { supplyId: 'sup_carne_solomo', supplyName: 'Carne Solomo de Cuerito', quantityRequired: 0.4, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_pollo_pechuga', supplyName: 'Pechuga de Pollo', quantityRequired: 0.3, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_chorizo', supplyName: 'Chorizo Ahumado Parrillero', quantityRequired: 2, unit: 'ud', isRemovable: true },
        { supplyId: 'sup_morcilla', supplyName: 'Morcilla Artesanal', quantityRequired: 1, unit: 'ud', isRemovable: true },
        { supplyId: 'sup_yuca', supplyName: 'Yuca Lista para Freír/Hervir', quantityRequired: 0.35, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_queso_llanero', supplyName: 'Queso Llanero para Asar', quantityRequired: 0.2, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_guasacaca', supplyName: 'Guasacaca Especial de la Casa', quantityRequired: 0.1, unit: 'lt', isRemovable: true }
      ]),
      extrasJson: JSON.stringify([{ name: 'Chorizo Extra', priceUsd: 2.0 }, { name: 'Ración Queso Asado', priceUsd: 2.5 }])
    },
    {
      id: 'dish_parrilla_solomo',
      name: 'Parrilla Solomo de Cuerito Especial',
      description: '350g de jugoso Solomo a la brasa, acompañado de Yuca frita, Queso frito y Guasacaca.',
      category: 'Parrillas',
      priceUsd: 13.5,
      isAvailable: true,
      ingredientsJson: ing([
        { supplyId: 'sup_carne_solomo', supplyName: 'Carne Solomo de Cuerito', quantityRequired: 0.35, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_yuca', supplyName: 'Yuca Lista para Freír/Hervir', quantityRequired: 0.25, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_queso_llanero', supplyName: 'Queso Llanero para Asar', quantityRequired: 0.15, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_guasacaca', supplyName: 'Guasacaca Especial de la Casa', quantityRequired: 0.08, unit: 'lt', isRemovable: true }
      ]),
      extrasJson: JSON.stringify([{ name: 'Extra Queso Llanero', priceUsd: 1.8 }])
    },
    {
      id: 'dish_hamburguesa_200',
      name: 'Hamburguesa Parrillera La 200',
      description: '200g carne a la parrilla, Queso a la plancha, Cebolla y Pimentón asados, salsa BBQ.',
      category: 'Hamburguesas & Pepitos',
      priceUsd: 8.5,
      isAvailable: true,
      ingredientsJson: ing([
        { supplyId: 'sup_pan_hamburguesa', supplyName: 'Pan Artesanal Parrillero', quantityRequired: 1, unit: 'ud', isRemovable: false },
        { supplyId: 'sup_carne_solomo', supplyName: 'Carne Solomo de Cuerito', quantityRequired: 0.2, unit: 'kg', isRemovable: false },
        { supplyId: 'sup_queso_llanero', supplyName: 'Queso Llanero para Asar', quantityRequired: 0.08, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_cebolla_asada', supplyName: 'Cebolla & Pimentón Asados', quantityRequired: 0.06, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_salsa_bbq', supplyName: 'Salsa BBQ Ahumada 200', quantityRequired: 0.04, unit: 'lt', isRemovable: true }
      ]),
      extrasJson: JSON.stringify([{ name: 'Doble Carne 200g', priceUsd: 3.5 }, { name: 'Papas Fritas', priceUsd: 2.0 }])
    },
    {
      id: 'dish_pepito_mixto',
      name: 'Pepito Mixto Gratinado 30cm',
      description: 'Carne y pollo salteados a la brasa, queso llanero gratinado y salsa de ajo.',
      category: 'Hamburguesas & Pepitos',
      priceUsd: 9.5,
      isAvailable: true,
      ingredientsJson: ing([
        { supplyId: 'sup_pan_pepito', supplyName: 'Pan Baguette Pepito 30cm', quantityRequired: 1, unit: 'ud', isRemovable: false },
        { supplyId: 'sup_carne_solomo', supplyName: 'Carne Solomo de Cuerito', quantityRequired: 0.15, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_pollo_pechuga', supplyName: 'Pechuga de Pollo', quantityRequired: 0.15, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_queso_llanero', supplyName: 'Queso Llanero para Asar', quantityRequired: 0.1, unit: 'kg', isRemovable: true },
        { supplyId: 'sup_salsa_ajo', supplyName: 'Salsa de Ajo Criolla', quantityRequired: 0.05, unit: 'lt', isRemovable: true }
      ]),
      extrasJson: JSON.stringify([{ name: 'Extra Queso Gratinado', priceUsd: 1.5 }])
    },
    {
      id: 'dish_choripan',
      name: 'Choripán Artesanal con Guasacaca',
      description: 'Chorizo parrillero ahumado en pan tostado con guasacaca y salsa de ajo.',
      category: 'Entradas & Guarniciones',
      priceUsd: 4.5,
      isAvailable: true,
      ingredientsJson: ing([
        { supplyId: 'sup_pan_hamburguesa', supplyName: 'Pan Artesanal Parrillero', quantityRequired: 1, unit: 'ud', isRemovable: false },
        { supplyId: 'sup_chorizo', supplyName: 'Chorizo Ahumado Parrillero', quantityRequired: 1, unit: 'ud', isRemovable: false },
        { supplyId: 'sup_guasacaca', supplyName: 'Guasacaca Especial de la Casa', quantityRequired: 0.05, unit: 'lt', isRemovable: true }
      ]),
      extrasJson: '[]'
    },
    {
      id: 'dish_refresco_15l',
      name: 'Refresco Frío 1.5 Litros',
      description: 'Coca-Cola, Pepsi o Chinotto bien frío.',
      category: 'Bebidas',
      priceUsd: 2.5,
      isAvailable: true,
      ingredientsJson: ing([
        { supplyId: 'sup_refresco', supplyName: 'Refresco 1.5L Variados', quantityRequired: 1, unit: 'ud', isRemovable: false }
      ]),
      extrasJson: '[]'
    }
  ];
  await Promise.all(defaultMenu.map((m) => setDoc(doc(db, 'menu', m.id), m)));

  const cfgSnap = await getDoc(doc(db, 'business', 'config'));
  if (!cfgSnap.exists()) {
    await setDoc(doc(db, 'business', 'config'), DEFAULT_CONFIG);
  }
}

async function applyInventoryDeltaForItems(
  cartItems: CartOrderItem[],
  menuList: MenuItemDoc[],
  suppliesList: SupplyDoc[],
  direction: -1 | 1
): Promise<void> {
  if (cartItems.length === 0) return;

  const menuMap = new Map(menuList.map((m) => [m.id, m]));
  let suppliesSource = suppliesList;
  if (suppliesSource.length === 0) {
    const suppliesSnap = await getDocs(collection(db, 'supplies'));
    suppliesSource = suppliesSnap.docs.map((d) => ({ ...(d.data() as SupplyDoc), id: d.id }));
  }

  const supplyById = new Map(suppliesSource.map((s) => [s.id, s]));
  const supplyByName = new Map(suppliesSource.map((s) => [s.name.trim().toLowerCase(), s]));
  const deltas = new Map<string, number>();

  const accumulateDelta = (supplyId: string | undefined, supplyName: string | undefined, amount: number) => {
    if (amount <= 0) return;
    const target =
      (supplyId ? supplyById.get(supplyId) : undefined) ||
      (supplyName ? supplyByName.get(supplyName.trim().toLowerCase()) : undefined);
    if (!target) return;
    deltas.set(target.id, (deltas.get(target.id) || 0) + amount * direction);
  };

  for (const cartItem of cartItems) {
    const qty = Math.max(1, Number(cartItem.quantity) || 1);
    const dish = menuMap.get(cartItem.menuItemId);

    // 1. Insumos de la receta base (respetando ingredientes excluidos)
    if (dish) {
      const recipe = parseIngredients(dish.ingredientsJson);
      for (const ingredient of recipe) {
        const ingNameKey = (ingredient.supplyName || '').trim().toLowerCase();
        const excluded = cartItem.excludedIngredientNames?.some((ex) => {
          const exKey = ex.trim().toLowerCase();
          return exKey === ingNameKey || (ingredient.supplyId && ex.trim() === ingredient.supplyId);
        });
        if (excluded) continue;
        const reqQty = Number(ingredient.quantityRequired) || 0;
        if (reqQty > 0) {
          accumulateDelta(ingredient.supplyId, ingredient.supplyName, reqQty * qty);
        }
      }
    }

    // 2. Insumos vinculados a cada Extra seleccionado
    const chosenExtras = cartItem.selectedExtras || [];
    if (chosenExtras.length > 0) {
      const menuExtras = dish ? parseExtras(dish.extrasJson) : [];
      for (const extra of chosenExtras) {
        const extraNameKey = (extra.name || '').trim().toLowerCase();
        const linked =
          extra.supplyId || extra.supplyName
            ? extra
            : menuExtras.find((m) => (m.name || '').trim().toLowerCase() === extraNameKey);
        const reqQty = Number(linked?.quantityRequired ?? extra.quantityRequired ?? 0) || 0;
        const supId = linked?.supplyId || extra.supplyId;
        const supName = linked?.supplyName || extra.supplyName;
        if ((supId || supName) && reqQty > 0) {
          accumulateDelta(supId, supName, reqQty * qty);
        }
      }
    }

    // 3. Sabores / opciones configurables elegidos (descuento exacto por unidad)
    const chosenFlavors = cartItem.selectedFlavors || [];
    if (chosenFlavors.length > 0) {
      const menuFlavors = dish ? parseFlavorOptions(dish.flavorOptionsJson) : [];
      for (const fl of chosenFlavors) {
        const count = Math.max(0, Math.round(Number(fl.count) || 0));
        if (count <= 0) continue;
        const flNameKey = (fl.name || '').trim().toLowerCase();
        const fallback = menuFlavors.find((m) => m.name.trim().toLowerCase() === flNameKey);
        const supId = fl.supplyId || fallback?.supplyId;
        const supName = fl.supplyName || fallback?.supplyName;
        const qtyPerUnit = Number(fl.quantityRequired ?? fallback?.quantityRequired ?? 1) || 1;
        if ((supId || supName) && qtyPerUnit > 0) {
          accumulateDelta(supId, supName, qtyPerUnit * count * qty);
        }
      }
    }
  }

  if (deltas.size === 0) return;

  const batch = writeBatch(db);
  for (const [supplyId, delta] of deltas.entries()) {
    if (delta === 0) continue;
    const sup = supplyById.get(supplyId);
    if (!sup) continue;
    // Evitar bajar de 0 localmente mientras se mantiene incremento atómico cuando aplica
    if (delta < 0 && sup.currentStock + delta < 0) {
      batch.update(doc(db, 'supplies', supplyId), { currentStock: 0 });
    } else if (delta > 0) {
      batch.update(doc(db, 'supplies', supplyId), { currentStock: increment(delta), outOfStock: false });
    } else {
      batch.update(doc(db, 'supplies', supplyId), { currentStock: increment(delta) });
    }
  }
  await offlineSafeWrite(batch.commit());
}

export async function createOrderAndDeductStock(
  order: Omit<OrderDoc, 'id' | 'itemsJson'>,
  cartItems: CartOrderItem[],
  menuList: MenuItemDoc[],
  suppliesList: SupplyDoc[] = []
): Promise<OrderDoc> {
  const ref = doc(collection(db, 'orders'));
  const toSave: OrderDoc = {
    ...order,
    id: ref.id,
    itemsJson: JSON.stringify(cartItems)
  };
  await offlineSafeWrite(setDoc(ref, toSave));
  mirrorOrderToRtdbLive(toSave);
  // Descuento de inventario y registro de cliente en paralelo sin congelar la respuesta UI
  void applyInventoryDeltaForItems(cartItems, menuList, suppliesList, -1).catch((err) =>
    console.warn('Aviso deduciendo stock:', err)
  );
  void upsertCustomerFromOrder(
    toSave.customerName,
    toSave.customerPhone || '',
    toSave.tableOrDestination,
    toSave.totalUsd
  ).catch(() => {});
  return toSave;
}

export async function updateOpenOrder(
  orderId: string,
  updatedItems: CartOrderItem[],
  newTotalUsd: number,
  newTotalBs: number,
  newlyAddedItems: CartOrderItem[],
  menuList: MenuItemDoc[],
  notes?: string,
  suppliesList: SupplyDoc[] = [],
  orderMeta?: {
    customerName?: string;
    customerPhone?: string;
    tableOrDestination?: string;
  },
  removedItems: CartOrderItem[] = []
): Promise<void> {
  const payload: Record<string, unknown> = {
    itemsJson: JSON.stringify(updatedItems),
    totalUsd: newTotalUsd,
    totalBs: newTotalBs,
    status: 'EN_COCINA'
  };
  if (notes !== undefined) {
    payload.notes = notes;
  }
  if (orderMeta?.customerName !== undefined) {
    payload.customerName = orderMeta.customerName.trim() || 'Cliente';
  }
  if (orderMeta?.customerPhone !== undefined) {
    payload.customerPhone = orderMeta.customerPhone.trim();
  }
  if (orderMeta?.tableOrDestination !== undefined) {
    payload.tableOrDestination = orderMeta.tableOrDestination.trim() || 'Mesa 1';
  }
  await offlineSafeWrite(setDoc(doc(db, 'orders', orderId), payload, { merge: true }));
  mirrorOrderStatusToRtdbLive(orderId, 'EN_COCINA');
  if (newlyAddedItems.length > 0) {
    void applyInventoryDeltaForItems(newlyAddedItems, menuList, suppliesList, -1).catch(() => {});
  }
  if (removedItems.length > 0) {
    void applyInventoryDeltaForItems(removedItems, menuList, suppliesList, 1).catch(() => {});
  }
  if (orderMeta && (orderMeta.customerPhone?.trim() || (orderMeta.customerName && orderMeta.customerName.trim().toLowerCase() !== 'cliente'))) {
    void syncCustomerContactInfo(
      orderMeta.customerName || 'Cliente',
      orderMeta.customerPhone || '',
      orderMeta.tableOrDestination || 'Mesa 1'
    ).catch(() => {});
  }
}

export async function updateOrderStatus(orderId: string, newStatus: string): Promise<void> {
  await offlineSafeWrite(updateDoc(doc(db, 'orders', orderId), { status: newStatus }));
  mirrorOrderStatusToRtdbLive(orderId, newStatus);
}

export interface MarkOrderPaidPayload {
  paymentMethod: string;
  paymentCurrency?: string;
  amountUsdPaid: number;
  amountPagoMovilBs: number;
  amountPuntoVentaBs: number;
  amountTransferBs?: number;
  amountOtherCurrency?: number;
  otherCurrencyCode?: string;
  otherCurrencyRate?: number;
  paymentSplitsJson?: string;
  tipUsd?: number;
  tipBs?: number;
  tipPercent?: number;
  noTip?: boolean;
  referenceCode: string;
  paidAt?: number;
  notes?: string;
  customerName?: string;
  customerPhone?: string;
  tableOrDestination?: string;
}

export async function markOrderAsPaid(
  orderId: string,
  payload: MarkOrderPaidPayload
): Promise<void> {
  const dataToSave: Record<string, unknown> = {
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
    tipUsd: payload.tipUsd || 0,
    tipBs: payload.tipBs || 0,
    tipPercent: payload.tipPercent || 0,
    noTip: Boolean(payload.noTip),
    referenceCode: payload.referenceCode,
    paidAt: payload.paidAt || Date.now()
  };
  if (payload.notes !== undefined) {
    dataToSave.notes = payload.notes;
  }
  if (payload.customerName !== undefined) {
    dataToSave.customerName = payload.customerName.trim() || 'Cliente';
  }
  if (payload.customerPhone !== undefined) {
    dataToSave.customerPhone = payload.customerPhone.trim();
  }
  if (payload.tableOrDestination !== undefined) {
    dataToSave.tableOrDestination = payload.tableOrDestination.trim() || 'Mesa 1';
  }
  await offlineSafeWrite(setDoc(doc(db, 'orders', orderId), dataToSave, { merge: true }), 3500);
  mirrorOrderPaymentToRtdbLive(
    orderId,
    true,
    payload.paymentMethod,
    payload.referenceCode
  );
  if (payload.customerPhone?.trim() || (payload.customerName && payload.customerName.trim().toLowerCase() !== 'cliente')) {
    void syncCustomerContactInfo(
      payload.customerName || 'Cliente',
      payload.customerPhone || '',
      payload.tableOrDestination || 'Mesa 1'
    ).catch(() => {});
  }
}

export async function markMultipleOrdersAsPaid(
  ordersList: OrderDoc[],
  payload: MarkOrderPaidPayload
): Promise<void> {
  if (ordersList.length === 0) return;
  const batch = writeBatch(db);
  const now = payload.paidAt || Date.now();
  for (const ord of ordersList) {
    const rate = ord.exchangeRate || 65;
    const isVes = payload.paymentCurrency === 'VES';
    const orderRef = doc(db, 'orders', ord.id);
    batch.set(
      orderRef,
      {
        isPaid: true,
        paymentMethod: payload.paymentMethod,
        paymentCurrency: payload.paymentCurrency || 'USD',
        amountUsdPaid: isVes ? 0 : ord.totalUsd,
        amountPagoMovilBs: payload.paymentMethod === 'PAGO_MOVIL' ? ord.totalUsd * rate : 0,
        amountPuntoVentaBs: payload.paymentMethod === 'PUNTO_VENTA' ? ord.totalUsd * rate : 0,
        amountTransferBs: payload.paymentMethod === 'TRANSFERENCIA' ? ord.totalUsd * rate : 0,
        tipUsd: 0,
        tipBs: 0,
        tipPercent: 0,
        noTip: true,
        referenceCode: payload.referenceCode || 'LIQUIDACION_ACUMULADA',
        paidAt: now
      },
      { merge: true }
    );
  }
  await offlineSafeWrite(batch.commit(), 3500);
  ordersList.forEach((ord) =>
    mirrorOrderPaymentToRtdbLive(
      ord.id,
      true,
      payload.paymentMethod,
      payload.referenceCode || 'LIQUIDACION_ACUMULADA'
    )
  );
}

export async function cancelOrder(
  orderId: string,
  restoreStock = true,
  menuList: MenuItemDoc[] = [],
  suppliesList: SupplyDoc[] = []
): Promise<void> {
  const orderRef = doc(db, 'orders', orderId);
  if (restoreStock) {
    try {
      const orderSnap = await getDoc(orderRef);
      if (orderSnap.exists()) {
        const orderData = orderSnap.data() as OrderDoc;
        const items = parseCartItems(orderData.itemsJson);
        let menuSource = menuList;
        if (menuSource.length === 0) {
          const menuSnap = await getDocs(collection(db, 'menu'));
          menuSource = menuSnap.docs.map((d) => ({ ...(d.data() as MenuItemDoc), id: d.id }));
        }
        await applyInventoryDeltaForItems(items, menuSource, suppliesList, +1);
      }
    } catch (err) {
      console.warn('Aviso restaurando insumos:', err);
    }
  }
  await offlineSafeWrite(setDoc(orderRef, { status: 'CANCELADO' }, { merge: true }));
  removeOrderFromRtdbLive(orderId);
}

export async function deleteOrder(orderId: string): Promise<void> {
  await offlineSafeWrite(deleteDoc(doc(db, 'orders', orderId)));
  removeOrderFromRtdbLive(orderId);
}

/**
 * Elimina únicamente pedidos (`orders`) y cierres (`closures`) de prueba.
 * NUNCA toca `menu`, `supplies`, `system_users`, `customers`, `business`, `internal_consumptions` ni `tip_payouts`.
 */
export async function clearTestOrdersAndClosures(): Promise<{ deletedOrders: number; deletedClosures: number }> {
  const [ordersSnap, closuresSnap] = await Promise.all([
    getDocs(collection(db, 'orders')),
    getDocs(collection(db, 'closures'))
  ]);

  const deleteRefs = [...ordersSnap.docs.map((d) => d.ref), ...closuresSnap.docs.map((d) => d.ref)];
  const CHUNK_SIZE = 420;
  for (let i = 0; i < deleteRefs.length; i += CHUNK_SIZE) {
    const chunk = deleteRefs.slice(i, i + CHUNK_SIZE);
    const batch = writeBatch(db);
    chunk.forEach((ref) => batch.delete(ref));
    await batch.commit();
  }

  for (const d of ordersSnap.docs) {
    removeOrderFromRtdbLive(d.id);
  }

  return {
    deletedOrders: ordersSnap.size,
    deletedClosures: closuresSnap.size
  };
}

export async function restockSupply(supplyId: string, addedAmount: number): Promise<void> {
  await offlineSafeWrite(
    updateDoc(doc(db, 'supplies', supplyId), {
      currentStock: increment(addedAmount),
      ...(addedAmount > 0 ? { outOfStock: false } : {})
    })
  );
}

export async function adjustSupplyStock(supplyId: string, delta: number, currentStock: number): Promise<void> {
  const next = Math.max(0, currentStock + delta);
  if (delta < 0 && currentStock + delta < 0) {
    await offlineSafeWrite(updateDoc(doc(db, 'supplies', supplyId), { currentStock: 0 }));
  } else {
    await offlineSafeWrite(
      updateDoc(doc(db, 'supplies', supplyId), {
        currentStock: next === 0 && delta < 0 ? 0 : increment(delta),
        ...(next > 0 ? { outOfStock: false } : {})
      })
    );
  }
}

export async function setSupplyStock(supplyId: string, newStock: number): Promise<void> {
  const safeStock = Math.max(0, newStock);
  await offlineSafeWrite(
    updateDoc(doc(db, 'supplies', supplyId), {
      currentStock: safeStock,
      ...(safeStock > 0 ? { outOfStock: false } : {})
    })
  );
}

export async function setSupplyOutOfStock(supplyId: string, outOfStock: boolean): Promise<void> {
  await offlineSafeWrite(updateDoc(doc(db, 'supplies', supplyId), { outOfStock }));
}

export async function saveSupply(supply: SupplyDoc): Promise<string> {
  const ref = supply.id ? doc(db, 'supplies', supply.id) : doc(collection(db, 'supplies'));
  await offlineSafeWrite(setDoc(ref, { ...supply, id: ref.id }));
  return ref.id;
}

export async function deleteSupply(supplyId: string): Promise<void> {
  await offlineSafeWrite(deleteDoc(doc(db, 'supplies', supplyId)));
}

export async function saveMenuItem(item: MenuItemDoc): Promise<string> {
  const ref = item.id ? doc(db, 'menu', item.id) : doc(collection(db, 'menu'));
  await offlineSafeWrite(setDoc(ref, { ...item, id: ref.id }));
  return ref.id;
}

export async function deleteMenuItem(itemId: string): Promise<void> {
  await offlineSafeWrite(deleteDoc(doc(db, 'menu', itemId)));
}

function buildCustomerId(name: string, phone: string): string {
  const digits = phone.replace(/\D/g, '');
  if (digits.length >= 7) return `phone_${digits}`;
  const slug = name
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]/g, '_')
    .replace(/_+/g, '_')
    .replace(/^_|_$/g, '');
  return `name_${slug || Date.now()}`;
}

export async function upsertCustomerFromOrder(
  customerName: string,
  customerPhone: string,
  tableOrDestination: string,
  orderTotalUsd: number
): Promise<void> {
  const cleanName = customerName.trim();
  const cleanPhone = customerPhone.trim();
  const hasRealName = Boolean(cleanName) && cleanName.toLowerCase() !== 'cliente';
  if (!hasRealName && !cleanPhone) return;

  const docId = buildCustomerId(cleanName, cleanPhone);
  const ref = doc(db, 'customers', docId);
  const now = Date.now();
  try {
    const snap = await Promise.race([
      getDoc(ref),
      new Promise<null>((resolve) => setTimeout(() => resolve(null), 1500))
    ]);
    if (snap && snap.exists()) {
      const existing = snap.data() as CustomerDoc;
      await offlineSafeWrite(
        setDoc(
          ref,
          {
            ...existing,
            id: docId,
            name: hasRealName ? cleanName : existing.name,
            phone: cleanPhone || existing.phone,
            lastTableOrDestination: tableOrDestination || existing.lastTableOrDestination,
            totalOrders: (existing.totalOrders || 0) + 1,
            visitCount: Math.max(existing.visitCount || 0, existing.totalOrders || 0) + 1,
            totalSpentUsd: (existing.totalSpentUsd || 0) + orderTotalUsd,
            lastVisitAt: now
          },
          { merge: true }
        )
      );
      return;
    }
  } catch {
    // Fallback to direct merge
  }

  await offlineSafeWrite(
    setDoc(
      ref,
      {
        id: docId,
        name: hasRealName ? cleanName : `Cliente ${cleanPhone}`,
        phone: cleanPhone,
        lastTableOrDestination: tableOrDestination || 'Mesa 1',
        notes: '',
        totalOrders: 1,
        visitCount: 1,
        totalSpentUsd: orderTotalUsd,
        lastVisitAt: now,
        createdAt: now
      } satisfies CustomerDoc,
      { merge: true }
    )
  );
}

export async function syncCustomerContactInfo(
  customerName: string,
  customerPhone: string,
  tableOrDestination: string
): Promise<void> {
  const cleanName = customerName.trim();
  const cleanPhone = customerPhone.trim();
  const hasRealName = Boolean(cleanName) && cleanName.toLowerCase() !== 'cliente';
  if (!hasRealName && !cleanPhone) return;

  const docId = buildCustomerId(cleanName, cleanPhone);
  const ref = doc(db, 'customers', docId);
  const now = Date.now();
  try {
    const snap = await Promise.race([
      getDoc(ref),
      new Promise<null>((resolve) => setTimeout(() => resolve(null), 1500))
    ]);
    if (snap && snap.exists()) {
      const existing = snap.data() as CustomerDoc;
      await offlineSafeWrite(
        setDoc(
          ref,
          {
            ...existing,
            id: docId,
            name: hasRealName ? cleanName : existing.name,
            phone: cleanPhone || existing.phone,
            lastTableOrDestination: tableOrDestination || existing.lastTableOrDestination,
            lastVisitAt: now
          },
          { merge: true }
        )
      );
      return;
    }
  } catch {
    // Fallback below
  }

  await offlineSafeWrite(
    setDoc(
      ref,
      {
        id: docId,
        name: hasRealName ? cleanName : `Cliente ${cleanPhone}`,
        phone: cleanPhone,
        lastTableOrDestination: tableOrDestination || 'Mesa 1',
        notes: '',
        totalOrders: 1,
        visitCount: 1,
        totalSpentUsd: 0,
        lastVisitAt: now,
        createdAt: now
      } satisfies CustomerDoc,
      { merge: true }
    )
  );
}

export async function saveCustomer(customer: CustomerDoc): Promise<string> {
  const docId = customer.id || buildCustomerId(customer.name, customer.phone);
  const ref = doc(db, 'customers', docId);
  const now = Date.now();
  await offlineSafeWrite(
    setDoc(
      ref,
      {
        ...customer,
        id: docId,
        createdAt: customer.createdAt || now,
        lastVisitAt: customer.lastVisitAt || now
      },
      { merge: true }
    )
  );
  return docId;
}

export async function deleteCustomer(customerId: string): Promise<void> {
  await offlineSafeWrite(deleteDoc(doc(db, 'customers', customerId)));
}

export async function saveCashClosure(closure: Omit<ClosureDoc, 'id'>): Promise<ClosureDoc> {
  const ref = doc(collection(db, 'closures'));
  const toSave: ClosureDoc = { ...closure, id: ref.id };
  await offlineSafeWrite(setDoc(ref, toSave));
  return toSave;
}

export async function saveCashClosureAndTagOrders(
  closure: Omit<ClosureDoc, 'id'>,
  orderIdsToTag: string[]
): Promise<ClosureDoc> {
  const closureRef = doc(collection(db, 'closures'));
  const toSave: ClosureDoc = { ...closure, id: closureRef.id };
  const cleanIds = Array.from(new Set(orderIdsToTag.filter((id) => Boolean(id))));
  if (cleanIds.length === 0) {
    await offlineSafeWrite(setDoc(closureRef, toSave));
    return toSave;
  }

  const CHUNK_SIZE = 400;
  for (let i = 0; i < cleanIds.length; i += CHUNK_SIZE) {
    const chunk = cleanIds.slice(i, i + CHUNK_SIZE);
    const batch = writeBatch(db);
    if (i === 0) {
      batch.set(closureRef, toSave);
    }
    for (const oid of chunk) {
      batch.set(doc(db, 'orders', oid), { closureId: closureRef.id }, { merge: true });
    }
    await offlineSafeWrite(batch.commit());
  }
  return toSave;
}

export async function saveTipPayout(payout: Omit<TipPayoutDoc, 'id'> & { id?: string }): Promise<TipPayoutDoc> {
  const ref = payout.id ? doc(db, 'tip_payouts', payout.id) : doc(collection(db, 'tip_payouts'));
  const toSave: TipPayoutDoc = { ...payout, id: ref.id };
  await offlineSafeWrite(setDoc(ref, toSave));
  return toSave;
}

export async function deleteTipPayout(payoutId: string): Promise<void> {
  await offlineSafeWrite(deleteDoc(doc(db, 'tip_payouts', payoutId)));
}

export async function saveFcmToken(tokenDoc: Omit<FcmTokenDoc, 'id'> & { id?: string }): Promise<void> {
  if (!tokenDoc.token) return;
  const docId = tokenDoc.id || `web_${tokenDoc.token.slice(0, 24)}`;
  await offlineSafeWrite(
    setDoc(
      doc(db, 'fcm_tokens', docId),
      { ...tokenDoc, id: docId, updatedAt: Date.now() },
      { merge: true }
    )
  );
}

export async function saveBusinessConfig(config: BusinessConfigDoc): Promise<void> {
  await offlineSafeWrite(setDoc(doc(db, 'business', 'config'), { ...config, id: 'config' }));
}

export async function saveSystemUser(
  user: SystemUserDoc,
  previousUsername?: string | null
): Promise<void> {
  const targetId = user.username.trim().toLowerCase();
  if (!targetId) throw new Error('El nombre de usuario no puede estar vacío.');
  if (!user.password.trim()) throw new Error('La contraseña no puede estar vacía.');

  if (previousUsername) {
    const oldId = previousUsername.trim().toLowerCase();
    if (oldId && oldId !== targetId) {
      await offlineSafeWrite(deleteDoc(doc(db, 'system_users', oldId)).catch(() => {}));
    }
  }
  await offlineSafeWrite(
    setDoc(doc(db, 'system_users', targetId), {
      ...user,
      id: targetId,
      username: targetId
    })
  );
}

export async function deleteSystemUser(username: string): Promise<void> {
  const targetId = username.trim().toLowerCase();
  const snap = await getDocs(collection(db, 'system_users'));
  const users = snap.docs.map((d) => d.data() as SystemUserDoc);
  const target = users.find((u) => u.username.toLowerCase() === targetId);
  if (target?.role?.toUpperCase() === 'ADMIN') {
    const adminCount = users.filter((u) => u.role?.toUpperCase() === 'ADMIN').length;
    if (adminCount <= 1) {
      throw new Error('No puedes eliminar al único Administrador del sistema.');
    }
  }
  await offlineSafeWrite(deleteDoc(doc(db, 'system_users', targetId)));
}

export async function sendUrgentAlert(alert: Omit<UrgentAlertDoc, 'id'>): Promise<UrgentAlertDoc> {
  const ref = doc(collection(db, 'urgent_alerts'));
  const toSave: UrgentAlertDoc = { ...alert, id: ref.id };
  await offlineSafeWrite(setDoc(ref, toSave));
  return toSave;
}

export async function respondToUrgentAlert(
  alertId: string,
  respondedByUsername: string,
  respondedByName: string,
  responseText: string
): Promise<void> {
  await offlineSafeWrite(
    setDoc(
      doc(db, 'urgent_alerts', alertId),
      {
        status: 'RESPONDED',
        respondedAt: Date.now(),
        respondedByUsername,
        respondedByName,
        responseText: responseText.trim()
      },
      { merge: true }
    )
  );
}

export async function updateUserAlarmSound(username: string, enabled: boolean): Promise<void> {
  const targetId = username.trim().toLowerCase();
  if (!targetId) return;
  await offlineSafeWrite(
    setDoc(
      doc(db, 'system_users', targetId),
      { alarmSoundEnabled: enabled },
      { merge: true }
    )
  );
}

async function applyInventoryDeltaForInternalConsumption(
  items: InternalConsumptionItem[],
  menuList: MenuItemDoc[],
  suppliesList: SupplyDoc[],
  direction: -1 | 1
): Promise<void> {
  if (items.length === 0) return;

  const menuItemsAsCart: CartOrderItem[] = items
    .filter((it) => it.kind === 'MENU')
    .map((it) => ({
      menuItemId: it.id,
      dishName: it.name,
      quantity: Math.max(1, Math.round(it.quantity || 1)),
      priceUsd: it.unitValueUsd,
      excludedIngredientNames: it.excludedIngredientNames || [],
      specialInstructions: '',
      selectedExtras: it.selectedExtras || [],
      selectedFlavors: it.selectedFlavors || [],
      requiredFlavorUnits: it.requiredFlavorUnits || 0
    }));

  if (menuItemsAsCart.length > 0) {
    await applyInventoryDeltaForItems(menuItemsAsCart, menuList, suppliesList, direction);
  }

  const supplyItems = items.filter((it) => it.kind === 'SUPPLY' && it.quantity > 0);
  if (supplyItems.length === 0) return;

  let suppliesSource = suppliesList;
  if (suppliesSource.length === 0) {
    const suppliesSnap = await getDocs(collection(db, 'supplies'));
    suppliesSource = suppliesSnap.docs.map((d) => ({ ...(d.data() as SupplyDoc), id: d.id }));
  }
  const supplyById = new Map(suppliesSource.map((s) => [s.id, s]));
  const supplyByName = new Map(suppliesSource.map((s) => [s.name.trim().toLowerCase(), s]));

  const deltas = new Map<string, number>();
  for (const item of supplyItems) {
    const target = supplyById.get(item.id) || supplyByName.get(item.name.trim().toLowerCase());
    if (!target) continue;
    deltas.set(target.id, (deltas.get(target.id) || 0) + item.quantity * direction);
  }

  if (deltas.size === 0) return;
  const batch = writeBatch(db);
  for (const [supplyId, delta] of deltas.entries()) {
    const sup = supplyById.get(supplyId);
    if (!sup) continue;
    if (delta < 0 && sup.currentStock + delta < 0) {
      batch.update(doc(db, 'supplies', supplyId), { currentStock: 0 });
    } else {
      batch.update(doc(db, 'supplies', supplyId), { currentStock: increment(delta) });
    }
  }
  await offlineSafeWrite(batch.commit());
}

export async function recordInternalConsumption(
  docData: Omit<InternalConsumptionDoc, 'id'>,
  items: InternalConsumptionItem[],
  menuList: MenuItemDoc[],
  suppliesList: SupplyDoc[]
): Promise<InternalConsumptionDoc> {
  const ref = doc(collection(db, 'internal_consumptions'));
  const toSave: InternalConsumptionDoc = {
    ...docData,
    id: ref.id,
    deductedItemsJson: JSON.stringify(items)
  };
  await offlineSafeWrite(setDoc(ref, toSave));
  void applyInventoryDeltaForInternalConsumption(items, menuList, suppliesList, -1).catch((err) =>
    console.warn('Aviso descontando stock de consumo interno:', err)
  );
  return toSave;
}

export async function deleteInternalConsumption(
  entry: InternalConsumptionDoc,
  restoreStock: boolean,
  menuList: MenuItemDoc[],
  suppliesList: SupplyDoc[]
): Promise<void> {
  await offlineSafeWrite(deleteDoc(doc(db, 'internal_consumptions', entry.id)), 3500);
  if (restoreStock) {
    const items = parseInternalConsumptionItems(entry.deductedItemsJson);
    if (items.length > 0) {
      void applyInventoryDeltaForInternalConsumption(items, menuList, suppliesList, 1).catch(() => {});
    }
  }
}

export async function recordInternalConsumptionPayment(
  entry: InternalConsumptionDoc,
  amountUsd: number,
  method: string,
  note: string,
  recordedBy: string,
  exchangeRate: number
): Promise<InternalConsumptionDoc> {
  const safeTotal = Math.max(0, Number(entry.totalValueUsd || 0));
  const currentPaid = Math.max(0, Number(entry.paidUsd || 0));
  const remaining = Math.max(0, Number((safeTotal - currentPaid).toFixed(2)));
  const clampedUsd = Math.min(remaining, Math.max(0, Number(amountUsd.toFixed(2))));
  const now = Date.now();
  const rate = exchangeRate > 0 ? exchangeRate : entry.exchangeRate || 65;

  const existingPayments = parseInternalConsumptionPayments(entry.paymentsJson);
  const paymentRecord: InternalConsumptionPayment = {
    id: `pay_${now}_${Math.random().toString(36).slice(2, 6)}`,
    amountUsd: clampedUsd,
    amountBs: Number((clampedUsd * rate).toFixed(2)),
    method: method || 'DESCUENTO_NOMINA',
    currency: 'USD',
    note: note.trim(),
    recordedBy: recordedBy || 'Administrador',
    timestamp: now
  };
  const nextPayments = [...existingPayments, paymentRecord];
  const nextPaidUsd = Math.min(safeTotal, Number((currentPaid + clampedUsd).toFixed(2)));
  const nextPaidBs = Number((nextPaidUsd * rate).toFixed(2));
  const patch = {
    paidUsd: nextPaidUsd,
    paidBs: nextPaidBs,
    lastPaymentAt: now,
    lastPaymentMethod: paymentRecord.method,
    paymentsJson: JSON.stringify(nextPayments)
  };
  await offlineSafeWrite(
    setDoc(doc(db, 'internal_consumptions', entry.id), patch, { merge: true }),
    3500
  );
  return { ...entry, ...patch };
}

export async function settleEmployeeConsumptions(
  entries: InternalConsumptionDoc[],
  method: string,
  note: string,
  recordedBy: string,
  exchangeRate: number
): Promise<InternalConsumptionDoc[]> {
  const now = Date.now();
  const batch = writeBatch(db);
  const updated: InternalConsumptionDoc[] = [];

  for (const entry of entries) {
    const safeTotal = Math.max(0, Number(entry.totalValueUsd || 0));
    const currentPaid = Math.max(0, Number(entry.paidUsd || 0));
    const remaining = Math.max(0, Number((safeTotal - currentPaid).toFixed(2)));
    if (remaining <= 0.009) continue;

    const rate = exchangeRate > 0 ? exchangeRate : entry.exchangeRate || 65;
    const existingPayments = parseInternalConsumptionPayments(entry.paymentsJson);
    const paymentRecord: InternalConsumptionPayment = {
      id: `pay_${now}_${Math.random().toString(36).slice(2, 6)}`,
      amountUsd: remaining,
      amountBs: Number((remaining * rate).toFixed(2)),
      method: method || 'DESCUENTO_NOMINA',
      currency: 'USD',
      note: note.trim() || 'Liquidación total de consumos',
      recordedBy: recordedBy || 'Administrador',
      timestamp: now
    };
    const nextPayments = [...existingPayments, paymentRecord];
    const nextPaidUsd = safeTotal;
    const nextPaidBs = Number((safeTotal * rate).toFixed(2));
    const patch = {
      paidUsd: nextPaidUsd,
      paidBs: nextPaidBs,
      lastPaymentAt: now,
      lastPaymentMethod: paymentRecord.method,
      paymentsJson: JSON.stringify(nextPayments)
    };
    batch.set(doc(db, 'internal_consumptions', entry.id), patch, { merge: true });
    updated.push({ ...entry, ...patch });
  }

  if (updated.length > 0) {
    await offlineSafeWrite(batch.commit(), 3500);
  }
  return updated;
}

export function subscribePrintJobs(
  cb: (jobs: PrintJobDoc[]) => void,
  onMeta?: (meta: SyncMeta) => void
): Unsubscribe {
  return createResilientCollectionSub<PrintJobDoc>(
    'print_jobs',
    (id, data) => ({ ...(data as unknown as PrintJobDoc), id }),
    (a, b) => (b.createdAt || 0) - (a.createdAt || 0),
    cb,
    onMeta,
    () => query(collection(db, 'print_jobs'), orderBy('createdAt', 'desc'), limit(60))
  );
}

export async function enqueuePrintJob(
  job: Omit<PrintJobDoc, 'id' | 'createdAt' | 'printedAt' | 'status'>
): Promise<PrintJobDoc> {
  const ref = doc(collection(db, 'print_jobs'));
  const toSave: PrintJobDoc = {
    ...job,
    id: ref.id,
    status: 'pendiente',
    createdAt: Date.now(),
    printedAt: 0,
    errorMessage: ''
  };
  await offlineSafeWrite(setDoc(ref, toSave), 3500);
  return toSave;
}

export async function updatePrintJobStatus(
  jobId: string,
  status: PrintJobStatus,
  extra?: { printedAt?: number; errorMessage?: string }
): Promise<void> {
  const payload: Record<string, unknown> = { status };
  if (extra?.printedAt !== undefined) payload.printedAt = extra.printedAt;
  if (extra?.errorMessage !== undefined) payload.errorMessage = extra.errorMessage;
  await offlineSafeWrite(setDoc(doc(db, 'print_jobs', jobId), payload, { merge: true }), 3500);
}

export async function deletePrintJob(jobId: string): Promise<void> {
  await offlineSafeWrite(deleteDoc(doc(db, 'print_jobs', jobId)), 2000);
}

