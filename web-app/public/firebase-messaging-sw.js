/* eslint-disable no-undef */
importScripts('https://www.gstatic.com/firebasejs/11.10.0/firebase-app-compat.js');
importScripts('https://www.gstatic.com/firebasejs/11.10.0/firebase-messaging-compat.js');

firebase.initializeApp({
  apiKey: 'AIzaSyBEKzZaJfQrnqr7UbT5M1JU11GGmNJKoiE',
  authDomain: 'gen-lang-client-0261940484.firebaseapp.com',
  projectId: 'gen-lang-client-0261940484',
  storageBucket: 'gen-lang-client-0261940484.firebasestorage.app',
  messagingSenderId: '602253194395',
  appId: '1:602253194395:android:0065a3d0573a85e6c6c23e'
});

const messaging = firebase.messaging();

messaging.onBackgroundMessage((payload) => {
  const data = payload.data || {};
  const notif = payload.notification || {};
  const type = String(data.type || '').toUpperCase();
  const isUrgent = type === 'URGENT_ALERT';
  const isNewOrder = type === 'NEW_ORDER';
  const isCancelled = type === 'ORDER_CANCELLED';
  const silent = data.alarmSoundEnabled === 'false';

  const defaultTitle = isUrgent
    ? '🚨 Alarma La Parrilla 200'
    : isNewOrder
    ? '🔥 Nuevo Pedido en Cocina'
    : isCancelled
    ? '🚫 Pedido Cancelado'
    : 'La Parrilla 200';

  const title = notif.title || data.title || defaultTitle;
  const body = notif.body || data.body || 'Tienes una nueva actualización en tiempo real.';
  const tag = isUrgent && data.alertId
    ? `urgent-${data.alertId}`
    : data.orderId
    ? `${type || 'order'}-${data.orderId}`
    : (data.tag || type || 'parrilla200-push');

  const vibrate = isUrgent
    ? [600, 200, 600, 200, 600, 200, 600]
    : isNewOrder
    ? [450, 150, 450, 150, 600]
    : [250, 100, 250];

  self.registration.showNotification(title, {
    body,
    tag,
    renotify: true,
    silent,
    vibrate,
    requireInteraction: isUrgent || isNewOrder || isCancelled || type === 'ORDER_READY' || type === 'LOW_STOCK',
    data: { url: data.url || (isNewOrder || isCancelled ? '/?tab=kitchen' : '/') }
  });
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const targetUrl = (event.notification.data && event.notification.data.url) || '/';
  event.waitUntil(
    clients.matchAll({ type: 'window', includeUncontrolled: true }).then((windowClients) => {
      for (const client of windowClients) {
        if ('focus' in client) {
          return client.focus();
        }
      }
      if (clients.openWindow) {
        return clients.openWindow(targetUrl);
      }
      return undefined;
    })
  );
});
