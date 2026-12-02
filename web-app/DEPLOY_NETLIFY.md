# Despliegue en Netlify — La Parrilla 200 Web (React + Vite + Firebase)

El archivo **`index.html`** y la configuración de Vite/Netlify se encuentran en la **raíz principal del proyecto**, manteniendo el código fuente web en `web-app/src/` y los archivos públicos (incluido el Service Worker FCM `firebase-messaging-sw.js`) en `web-app/public/`.

## 1. Compilar desde la raíz principal

```bash
npm install
npm run build
```

Esto genera la carpeta lista para producción en `dist/` en la raíz del proyecto.

---

## 2. Subir a Netlify

### Opción A: Conectar repositorio GitHub en Netlify
1. En Netlify → **Add new site** → **Import an existing project**.
2. Configura:
   - **Base directory**: *(dejar vacío — raíz del repositorio)*
   - **Build command**: `npm run build`
   - **Publish directory**: `dist`
3. El archivo raíz `netlify.toml` y `web-app/public/_redirects` ya están configurados para enrutamiento SPA (`/* -> /index.html 200`).

### Opción B: Drag & Drop o Netlify CLI
```bash
npm install
npm run build
npx netlify-cli deploy --prod --dir=dist
```

---

## 3. Notificaciones Push en Segundo Plano (FCM) y Gemini AI

- El Service Worker **`/firebase-messaging-sw.js`** se copia automáticamente a `dist/firebase-messaging-sw.js`.
- Para habilitar notificaciones Push en segundo plano en Web/PC:
  1. En **Firebase Console** (`gen-lang-client-0261940484`) → **Configuración del proyecto → Cloud Messaging → Certificados push web**, genera un par de claves (VAPID Key).
  2. Agrega `VITE_FIREBASE_VAPID_KEY` en las variables de entorno de Netlify (ver `web-app/.env.example`).
  3. Despliega los triggers en `/functions/index.js` con `firebase deploy --only functions` para enviar notificaciones automáticas cuando una comanda pase a `LISTO` o un insumo alcance stock crítico.
