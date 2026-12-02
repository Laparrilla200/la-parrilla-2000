import {
  collection,
  onSnapshot,
  query,
  where,
  type Unsubscribe
} from 'firebase/firestore';
import {
  getDatabase,
  onValue,
  ref,
  remove,
  set,
  update,
  type Database
} from 'firebase/database';
import { db, firebaseApp } from '../firebase';
import type { OrderDoc } from '../types/models';
import type { SyncMeta } from './firestoreService';

export interface KitchenSyncMeta extends SyncMeta {
  rtdbActive: boolean;
  rtdbSyncedAt?: number;
}

const ACTIVE_KITCHEN_STATUSES = ['EN_COCINA', 'LISTO'];

/**
 * URL opcional de Firebase Realtime Database (VITE_FIREBASE_DATABASE_URL).
 * Si no está configurada, el sistema opera 100% con el listener Firestore filtrado
 * (`status in ['EN_COCINA', 'LISTO']`) sin lanzar errores de inicialización.
 */
function getConfiguredRtdbUrl(): string {
  const envUrl = (import.meta.env.VITE_FIREBASE_DATABASE_URL as string | undefined)?.trim();
  if (envUrl) return envUrl;
  const appOpts = firebaseApp.options as { databaseURL?: string };
  return (appOpts.databaseURL || '').trim();
}

let cachedRtdb: Database | null | undefined;

export function getOptionalRtdb(): Database | null {
  if (cachedRtdb !== undefined) return cachedRtdb;
  const url = getConfiguredRtdbUrl();
  if (!url) {
    cachedRtdb = null;
    return null;
  }
  try {
    cachedRtdb = getDatabase(firebaseApp, url);
    return cachedRtdb;
  } catch (err) {
    console.warn('RTDB opcional no disponible, usando Firestore KDS filtrado:', err);
    cachedRtdb = null;
    return null;
  }
}

export function isRtdbLiveChannelEnabled(): boolean {
  return Boolean(getOptionalRtdb());
}

/**
 * Suscripción en tiempo real optimizada exclusivamente para Cocina (KDS):
 * - Usa filtro de campo único `where('status', 'in', ['EN_COCINA', 'LISTO'])`
 *   para no descargar históricos antiguos ni requerir índices compuestos.
 * - Si Realtime Database está configurado (`orders_live/{orderId}`), escucha también
 *   cambios de baja latencia y fusiona el estado más reciente al instante.
 */
export function subscribeActiveKitchenOrders(
  cb: (orders: OrderDoc[]) => void,
  onMeta?: (meta: KitchenSyncMeta) => void
): Unsubscribe {
  let active = true;
  let firestoreUnsub: Unsubscribe | null = null;
  let rtdbUnsub: (() => void) | null = null;
  let retryTimer: ReturnType<typeof setTimeout> | null = null;
  let attempt = 0;

  let latestFirestoreOrders: OrderDoc[] = [];
  let latestRtdbMap: Record<string, Partial<OrderDoc>> = {};
  let lastMeta: KitchenSyncMeta = {
    fromCache: false,
    hasPendingWrites: false,
    error: false,
    rtdbActive: isRtdbLiveChannelEnabled()
  };

  const emitMerged = () => {
    if (!active) return;
    const rtdbIds = Object.keys(latestRtdbMap);
    const mergedMap = new Map<string, OrderDoc>();

    for (const ord of latestFirestoreOrders) {
      const rtdbOverride = latestRtdbMap[ord.id];
      const next = rtdbOverride ? { ...ord, ...rtdbOverride } : ord;
      if (ACTIVE_KITCHEN_STATUSES.includes(next.status)) {
        mergedMap.set(ord.id, next);
      }
    }

    for (const id of rtdbIds) {
      if (!mergedMap.has(id)) {
        const candidate = latestRtdbMap[id];
        if (
          candidate &&
          candidate.id &&
          candidate.status &&
          ACTIVE_KITCHEN_STATUSES.includes(candidate.status) &&
          candidate.itemsJson
        ) {
          mergedMap.set(id, candidate as OrderDoc);
        }
      }
    }

    // Orden FIFO en cocina (comandas más antiguas primero para preparación)
    const sorted = Array.from(mergedMap.values()).sort(
      (a, b) => (a.timestamp || 0) - (b.timestamp || 0)
    );
    cb(sorted);
  };

  const startFirestore = () => {
    if (!active) return;
    firestoreUnsub?.();

    const activeQuery = query(
      collection(db, 'orders'),
      where('status', 'in', ACTIVE_KITCHEN_STATUSES)
    );

    firestoreUnsub = onSnapshot(
      activeQuery,
      { includeMetadataChanges: true },
      (snap) => {
        attempt = 0;
        latestFirestoreOrders = snap.docs.map((d) => ({
          ...(d.data() as OrderDoc),
          id: d.id
        }));
        lastMeta = {
          ...lastMeta,
          fromCache: snap.metadata.fromCache,
          hasPendingWrites: snap.metadata.hasPendingWrites,
          error: false
        };
        onMeta?.(lastMeta);
        emitMerged();
      },
      (err) => {
        console.warn('Error en canal rápido KDS Firestore, reintentando:', err);
        lastMeta = { ...lastMeta, fromCache: true, hasPendingWrites: false, error: true };
        onMeta?.(lastMeta);
        if (!active) return;
        const delay = Math.min(15000, 1200 * Math.pow(2, Math.min(attempt, 4)));
        attempt += 1;
        retryTimer = setTimeout(startFirestore, delay);
      }
    );
  };

  startFirestore();

  const rtdb = getOptionalRtdb();
  if (rtdb) {
    try {
      const liveRef = ref(rtdb, 'orders_live');
      rtdbUnsub = onValue(
        liveRef,
        (snap) => {
          const val = snap.val() as Record<string, Partial<OrderDoc>> | null;
          latestRtdbMap = val || {};
          lastMeta = { ...lastMeta, rtdbActive: true, rtdbSyncedAt: Date.now() };
          onMeta?.(lastMeta);
          emitMerged();
        },
        (err) => {
          console.warn('Aviso RTDB orders_live (continuando con Firestore):', err);
          lastMeta = { ...lastMeta, rtdbActive: false };
          onMeta?.(lastMeta);
        }
      );
    } catch {
      lastMeta = { ...lastMeta, rtdbActive: false };
      onMeta?.(lastMeta);
    }
  }

  return () => {
    active = false;
    if (retryTimer) clearTimeout(retryTimer);
    firestoreUnsub?.();
    rtdbUnsub?.();
  };
}

/**
 * Refleja cambios en `orders_live/{orderId}` solo cuando RTDB está habilitado.
 * Si el pedido pasa a ENTREGADO o CANCELADO, se limpia del nodo vivo.
 */
export function mirrorOrderToRtdbLive(order: OrderDoc): void {
  const rtdb = getOptionalRtdb();
  if (!rtdb || !order.id) return;
  const orderLiveRef = ref(rtdb, `orders_live/${order.id}`);
  if (ACTIVE_KITCHEN_STATUSES.includes(order.status)) {
    void set(orderLiveRef, {
      id: order.id,
      orderNumber: order.orderNumber,
      customerName: order.customerName,
      customerPhone: order.customerPhone || '',
      tableOrDestination: order.tableOrDestination,
      timestamp: order.timestamp,
      status: order.status,
      notes: order.notes || '',
      isPaid: Boolean(order.isPaid),
      paymentMethod: order.paymentMethod || '',
      referenceCode: order.referenceCode || '',
      itemsJson: order.itemsJson,
      updatedAt: Date.now()
    }).catch(() => {});
  } else {
    void remove(orderLiveRef).catch(() => {});
  }
}

export function mirrorOrderStatusToRtdbLive(orderId: string, status: string): void {
  const rtdb = getOptionalRtdb();
  if (!rtdb || !orderId) return;
  const orderLiveRef = ref(rtdb, `orders_live/${orderId}`);
  if (ACTIVE_KITCHEN_STATUSES.includes(status)) {
    void update(orderLiveRef, { status, updatedAt: Date.now() }).catch(() => {});
  } else {
    void remove(orderLiveRef).catch(() => {});
  }
}

export function mirrorOrderPaymentToRtdbLive(
  orderId: string,
  isPaid: boolean,
  paymentMethod?: string,
  referenceCode?: string
): void {
  const rtdb = getOptionalRtdb();
  if (!rtdb || !orderId) return;
  const orderLiveRef = ref(rtdb, `orders_live/${orderId}`);
  const payload: Record<string, unknown> = { isPaid, updatedAt: Date.now() };
  if (paymentMethod !== undefined) payload.paymentMethod = paymentMethod;
  if (referenceCode !== undefined) payload.referenceCode = referenceCode;
  void update(orderLiveRef, payload).catch(() => {});
}

export function removeOrderFromRtdbLive(orderId: string): void {
  const rtdb = getOptionalRtdb();
  if (!rtdb || !orderId) return;
  void remove(ref(rtdb, `orders_live/${orderId}`)).catch(() => {});
}
