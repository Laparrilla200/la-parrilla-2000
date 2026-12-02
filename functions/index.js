const { onDocumentWritten, onDocumentCreated, onDocumentUpdated } = require('firebase-functions/v2/firestore');
const admin = require('firebase-admin');

admin.initializeApp();

const DATABASE_ID = 'ai-studio-android-laparril-1b643e62-cfb5-4b1c-96c5-d20e626d77dd';

async function getTokens(filterAdminOnly = false) {
  const db = admin.firestore(DATABASE_ID);
  const snap = await db.collection('fcm_tokens').get();
  const tokens = [];
  snap.forEach((doc) => {
    const data = doc.data();
    if (!data || !data.token || data.enabled === false) return;
    if (filterAdminOnly && String(data.role || '').toUpperCase() !== 'ADMIN') return;
    tokens.push(data.token);
  });
  return [...new Set(tokens)];
}

exports.onNewOrderPush = onDocumentCreated(
  {
    document: 'orders/{orderId}',
    database: DATABASE_ID
  },
  async (event) => {
    const after = event.data?.data();
    if (!after || after.status !== 'EN_COCINA') return;

    const tokens = await getTokens(false);
    if (tokens.length === 0) return;

    const orderNum = String(after.orderNumber || 0).padStart(3, '0');
    const title = `🔥 Nuevo Pedido #${orderNum} en Cocina`;
    const body = `${after.tableOrDestination || 'Mesa'} • ${after.customerName || 'Cliente'} ($${Number(after.totalUsd || 0).toFixed(2)})`;

    await admin.messaging().sendEachForMulticast({
      tokens,
      notification: { title, body },
      data: {
        type: 'NEW_ORDER',
        orderId: event.params.orderId,
        orderNumber: String(after.orderNumber || ''),
        title,
        body,
        url: '/?tab=kitchen'
      },
      android: {
        priority: 'high',
        ttl: 60000,
        notification: {
          channelId: 'parrilla_new_order_alerts',
          priority: 'max',
          defaultSound: true
        }
      },
      webpush: {
        headers: { Urgency: 'high', TTL: '120' },
        notification: { requireInteraction: true }
      }
    });
  }
);

exports.onOrderCancelledPush = onDocumentUpdated(
  {
    document: 'orders/{orderId}',
    database: DATABASE_ID
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!after) return;
    if (after.status !== 'CANCELADO' || before?.status === 'CANCELADO') return;

    const tokens = await getTokens(false);
    if (tokens.length === 0) return;

    const orderNum = String(after.orderNumber || 0).padStart(3, '0');
    const title = `🚫 Pedido #${orderNum} CANCELADO`;
    const body = `${after.tableOrDestination || 'Mesa'} • ${after.customerName || 'Cliente'} fue cancelado en el sistema.`;

    await admin.messaging().sendEachForMulticast({
      tokens,
      notification: { title, body },
      data: {
        type: 'ORDER_CANCELLED',
        orderId: event.params.orderId,
        orderNumber: String(after.orderNumber || ''),
        title,
        body,
        url: '/?tab=kitchen'
      },
      android: {
        priority: 'high',
        ttl: 60000,
        notification: {
          channelId: 'parrilla_push_general',
          priority: 'high',
          defaultSound: true
        }
      },
      webpush: {
        headers: { Urgency: 'high', TTL: '120' },
        notification: { requireInteraction: true }
      }
    });
  }
);

exports.onOrderReadyPush = onDocumentWritten(
  {
    document: 'orders/{orderId}',
    database: DATABASE_ID
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!after) return;
    if (after.status !== 'LISTO' || before?.status === 'LISTO') return;

    const tokens = await getTokens(false);
    if (tokens.length === 0) return;

    const orderNum = String(after.orderNumber || 0).padStart(3, '0');
    const title = `🍽️ ¡Pedido #${orderNum} LISTO en Cocina!`;
    const body = `${after.tableOrDestination || 'Mesa'} • Cliente: ${after.customerName || 'General'}`;

    await admin.messaging().sendEachForMulticast({
      tokens,
      notification: { title, body },
      data: {
        type: 'ORDER_READY',
        orderId: event.params.orderId,
        orderNumber: String(after.orderNumber || ''),
        title,
        body
      },
      android: {
        priority: 'high',
        notification: { channelId: 'parrilla_order_ready_alerts', priority: 'high' }
      },
      webpush: {
        headers: { Urgency: 'high', TTL: '120' },
        notification: { requireInteraction: true }
      }
    });
  }
);

exports.onLowStockAdminPush = onDocumentWritten(
  {
    document: 'supplies/{supplyId}',
    database: DATABASE_ID
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!after) return;

    const currentStock = Number(after.currentStock || 0);
    const minThreshold = Number(after.minStockThreshold || 0);
    const prevStock = before ? Number(before.currentStock || 0) : currentStock + 1;
    const markedOutOfStockNow = after.outOfStock === true && before?.outOfStock !== true;
    const crossedLowThreshold = currentStock <= minThreshold && prevStock > minThreshold;

    if (!markedOutOfStockNow && !crossedLowThreshold) return;

    const adminTokens = await getTokens(true);
    if (adminTokens.length === 0) return;

    const isExhausted = after.outOfStock === true || currentStock <= 0;
    const title = isExhausted
      ? `⛔ Insumo AGOTADO: ${after.name}`
      : `⚠️ Insumo Crítico: ${after.name}`;
    const body = isExhausted
      ? `Sin existencia (${currentStock.toFixed(1)} ${after.unit || ''}). Platos dependientes ocultos en el menú.`
      : `Quedan ${currentStock.toFixed(1)} ${after.unit || ''} (mínimo ${minThreshold}). Reabastecer.`;

    await admin.messaging().sendEachForMulticast({
      tokens: adminTokens,
      notification: { title, body },
      data: {
        type: 'LOW_STOCK',
        supplyId: event.params.supplyId,
        title,
        body
      },
      android: {
        priority: 'high',
        notification: { channelId: 'parrilla_inventory_alerts', priority: 'high' }
      },
      webpush: {
        headers: { Urgency: 'high', TTL: '300' },
        notification: { requireInteraction: true }
      }
    });
  }
);

exports.onUrgentAlertCreated = onDocumentCreated(
  {
    document: 'urgent_alerts/{alertId}',
    database: DATABASE_ID
  },
  async (event) => {
    const alert = event.data?.data();
    if (!alert || alert.status !== 'ACTIVE') return;

    const db = admin.firestore(DATABASE_ID);
    const targetUsername = String(alert.targetUsername || '').trim().toLowerCase();
    const senderUsername = String(alert.senderUsername || '').trim().toLowerCase();

    const [tokensSnap, usersSnap] = await Promise.all([
      db.collection('fcm_tokens').get(),
      db.collection('system_users').get()
    ]);

    const userSoundMap = {};
    usersSnap.forEach((doc) => {
      const u = doc.data();
      if (!u) return;
      const uname = String(u.username || doc.id || '').trim().toLowerCase();
      userSoundMap[uname] = u.alarmSoundEnabled !== false;
    });

    const loudTokens = [];
    const silentTokens = [];

    tokensSnap.forEach((doc) => {
      const data = doc.data();
      if (!data || !data.token || data.enabled === false) return;
      const tokenUser = String(data.username || '').trim().toLowerCase();

      if (targetUsername && targetUsername !== 'all') {
        if (tokenUser !== targetUsername) return;
      } else if (senderUsername && tokenUser === senderUsername) {
        return;
      }

      const soundEnabled = tokenUser && Object.prototype.hasOwnProperty.call(userSoundMap, tokenUser)
        ? userSoundMap[tokenUser]
        : true;

      if (soundEnabled && alert.isHighVolumeAlarm !== false) {
        loudTokens.push(data.token);
      } else {
        silentTokens.push(data.token);
      }
    });

    const title = `🚨 ${alert.title || 'Mensaje Urgente'} (${alert.senderName || 'Admin'})`;
    const body = String(alert.message || 'Responde para detener la alarma.');

    const sendBatch = async (tokenList, soundFlag) => {
      const unique = [...new Set(tokenList)];
      if (unique.length === 0) return;
      await admin.messaging().sendEachForMulticast({
        tokens: unique,
        notification: { title, body },
        data: {
          type: 'URGENT_ALERT',
          alertId: event.params.alertId,
          targetUsername: targetUsername || 'all',
          senderUsername: senderUsername || '',
          senderName: String(alert.senderName || 'Administrador'),
          alarmSoundEnabled: soundFlag ? 'true' : 'false',
          title,
          body
        },
        android: {
          priority: 'high',
          ttl: 60000,
          notification: {
            channelId: soundFlag ? 'parrilla_urgent_alarms' : 'parrilla_push_general',
            priority: 'max',
            defaultSound: soundFlag
          }
        },
        webpush: {
          headers: { Urgency: 'high', TTL: '120' },
          notification: {
            requireInteraction: true,
            silent: !soundFlag
          }
        }
      });
    };

    await Promise.all([
      sendBatch(loudTokens, true),
      sendBatch(silentTokens, false)
    ]);
  }
);
