import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  AlertTriangle,
  BarChart3,
  Bell,
  BellOff,
  BellRing,
  BookOpen,
  CheckCircle2,
  ChefHat,
  ChevronDown,
  ChevronUp,
  Download,
  Eye,
  EyeOff,
  Home,
  Lock,
  LogOut,
  Monitor,
  Moon,
  Package,
  Printer,
  RefreshCw,
  Settings,
  ShieldCheck,
  ShoppingCart,
  SlidersHorizontal,
  Smartphone,
  Sparkles,
  Sun,
  User,
  UserCheck,
  Volume2,
  VolumeX,
  Wifi,
  WifiOff,
  X
} from 'lucide-react';
import { AuthScreen } from './components/AuthScreen';
import { ThermalTicketModal } from './components/ThermalTicketModal';
import { UrgentAlarmBlockerModal, UrgentMessagesModal } from './components/UrgentAlertModals';
import { useApp } from './context/AppContext';
import { AiAssistantPage } from './pages/AiAssistantPage';
import { ClosuresPage } from './pages/ClosuresPage';
import { InventoryPage } from './pages/InventoryPage';
import { HouseConsumptionPage } from './pages/HouseConsumptionPage';
import { KitchenPage } from './pages/KitchenPage';
import { MenuAdminPage } from './pages/MenuAdminPage';
import { PosPage } from './pages/PosPage';
import { SettingsPage } from './pages/SettingsPage';
import { canUserAccessWebScreen, isUserAdmin, type AppScreen, type PrintJobDoc, type SystemUserDoc } from './types/models';

const NAV_ITEMS: { id: AppScreen; label: string; icon: React.ReactNode }[] = [
  { id: 'POS', label: 'POS / Caja', icon: <ShoppingCart size={16} /> },
  { id: 'KITCHEN', label: 'Cocina (KDS)', icon: <ChefHat size={16} /> },
  { id: 'INVENTORY', label: 'Inventario', icon: <Package size={16} /> },
  { id: 'HOUSE_CONSUMPTION', label: 'Casa / Personal', icon: <Home size={16} /> },
  { id: 'MENU_ADMIN', label: 'Menú & Extras', icon: <BookOpen size={16} /> },
  { id: 'CLOSURES', label: 'Cierres', icon: <BarChart3 size={16} /> },
  { id: 'AI_ASSISTANT', label: 'Gemini AI', icon: <Sparkles size={16} /> },
  { id: 'SETTINGS', label: 'Ajustes', icon: <Settings size={16} /> }
];

export const App: React.FC = () => {
  const {
    loggedUser,
    simulateStaff,
    setSimulateStaff,
    currentScreen,
    setCurrentScreen,
    isCleanViewMode,
    toggleCleanViewMode,
    isHeaderCollapsed,
    setHeaderCollapsed,
    unpaidOrders,
    orders,
    kitchenOrders,
    urgentAlerts,
    criticalSupplies,
    config,
    isOnline,
    hasPendingSync,
    reconnectCloud,
    pushStatus,
    enablePushNotifications,
    refreshPushStatus,
    sendTestNotification,
    appTheme,
    toggleAppTheme,
    isTvDisplayMode,
    printJobs,
    isPcPrintBridgeEnabled,
    setPcPrintBridgeEnabled,
    reprintPrintJob,
    deletePrintJob,
    toast,
    logout
  } = useApp();

  const [showMessagesModal, setShowMessagesModal] = useState(false);
  const [showProfileModal, setShowProfileModal] = useState(false);
  const [showPrintBridgeModal, setShowPrintBridgeModal] = useState(false);
  const [installPromptEvent, setInstallPromptEvent] = useState<
    (Event & { prompt: () => Promise<void>; userChoice: Promise<{ outcome: string }> }) | null
  >(null);

  useEffect(() => {
    const onBeforeInstall = (e: Event) => {
      e.preventDefault();
      setInstallPromptEvent(
        e as Event & { prompt: () => Promise<void>; userChoice: Promise<{ outcome: string }> }
      );
    };
    const onAppInstalled = () => setInstallPromptEvent(null);
    window.addEventListener('beforeinstallprompt', onBeforeInstall);
    window.addEventListener('appinstalled', onAppInstalled);
    return () => {
      window.removeEventListener('beforeinstallprompt', onBeforeInstall);
      window.removeEventListener('appinstalled', onAppInstalled);
    };
  }, []);

  const handleInstallPwa = async () => {
    if (!installPromptEvent) return;
    await installPromptEvent.prompt();
    try {
      await installPromptEvent.userChoice;
    } finally {
      setInstallPromptEvent(null);
    }
  };

  const allowedScreens = useMemo(
    () => NAV_ITEMS.filter((item) => canUserAccessWebScreen(loggedUser, item.id, simulateStaff)),
    [loggedUser, simulateStaff]
  );

  // Si se abre en navegador de Smart TV con ?tv=1 o ?mode=tv, ir directo a Cocina (KDS)
  useEffect(() => {
    if (!loggedUser) return;
    const params = new URLSearchParams(window.location.search);
    if (
      (params.get('tv') === '1' || params.get('mode') === 'tv') &&
      allowedScreens.some((s) => s.id === 'KITCHEN')
    ) {
      setCurrentScreen('KITCHEN');
    }
    // Solo al iniciar sesión o cambiar de usuario
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loggedUser?.username]);

  // Ensure active screen is always permitted for the logged user
  useEffect(() => {
    if (!loggedUser || allowedScreens.length === 0) return;
    const isAllowed = allowedScreens.some((s) => s.id === currentScreen);
    if (!isAllowed) {
      setCurrentScreen(allowedScreens[0].id);
    }
  }, [loggedUser, allowedScreens, currentScreen, setCurrentScreen]);

  useEffect(() => {
    setHeaderCollapsed(false);
  }, [currentScreen, setHeaderCollapsed]);

  if (!loggedUser) {
    return (
      <>
        <AuthScreen />
        {toast && <div className="toast-banner">{toast}</div>}
      </>
    );
  }

  const kitchenPendingCount = kitchenOrders.filter((o) => o.status === 'EN_COCINA').length;
  const activeAlertsCount = urgentAlerts.filter((a) => a.status === 'ACTIVE').length;
  const pendingPrintJobsCount = printJobs.filter((j) => j.status === 'pendiente' || j.status === 'imprimiendo').length;
  const errorPrintJobsCount = printJobs.filter((j) => j.status === 'error').length;
  const actualAdmin = isUserAdmin(loggedUser);
  const topbarHidden =
    isCleanViewMode ||
    ((currentScreen === 'KITCHEN' || currentScreen === 'INVENTORY' || currentScreen === 'MENU_ADMIN') &&
      isHeaderCollapsed);

  return (
    <div className="app-shell">
      {!isCleanViewMode && (
        <header className={`topbar ${topbarHidden ? 'topbar-collapsed' : ''}`}>
          <div className="brand-group">
            <div className="brand-badge">P200</div>
            <div>
              <div style={{ fontWeight: 900, fontSize: 15, letterSpacing: 0.4 }}>
                {config.businessName || 'LA PARRILLA 200'}
              </div>
              <div style={{ fontSize: 11.5, color: 'var(--text-muted)', display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
                <span style={{ color: 'var(--amber-text)', fontWeight: 700 }}>
                  Tasa: {config.exchangeRateUsdToBs.toFixed(2)} Bs/$
                </span>
                <span>•</span>
                <button
                  type="button"
                  onClick={() => setShowProfileModal(true)}
                  style={{
                    background: 'transparent',
                    border: 'none',
                    padding: 0,
                    color: 'var(--text-soft)',
                    fontSize: 11.5,
                    fontWeight: 700,
                    cursor: 'pointer',
                    textDecoration: 'underline',
                    textUnderlineOffset: 2
                  }}
                  title="Ver Mi Perfil, Permisos y Estado de Alarma"
                >
                  {loggedUser.displayName} ({actualAdmin && !simulateStaff ? 'Admin' : 'Personal'})
                </button>
              </div>
            </div>
          </div>

          <nav className="nav-tabs" aria-label="Navegación principal">
            {allowedScreens.map((item) => {
              const active = currentScreen === item.id;
              const isAi = item.id === 'AI_ASSISTANT';
              return (
                <button
                  key={item.id}
                  type="button"
                  className={`nav-tab ${active ? (isAi ? 'ai-active' : 'active') : ''}`}
                  onClick={() => {
                    setHeaderCollapsed(false);
                    setCurrentScreen(item.id);
                  }}
                >
                  {item.icon}
                  <span>{item.label}</span>
                  {item.id === 'POS' && unpaidOrders.length > 0 && (
                    <span className="badge-pill" style={{ background: '#ffb300', color: '#000' }}>
                      {unpaidOrders.length}
                    </span>
                  )}
                  {item.id === 'KITCHEN' && kitchenPendingCount > 0 && (
                    <span className="badge-pill" style={{ background: '#ff5722', color: '#fff' }}>
                      {kitchenPendingCount}
                    </span>
                  )}
                  {item.id === 'INVENTORY' && criticalSupplies.length > 0 && (
                    <span className="badge-pill" style={{ background: '#ef4444', color: '#fff' }}>
                      {criticalSupplies.length}
                    </span>
                  )}
                </button>
              );
            })}
          </nav>

          <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
            {installPromptEvent && (
              <button
                type="button"
                className="btn btn-sm btn-primary"
                onClick={handleInstallPwa}
                title="Instalar La Parrilla 200 como aplicación en este dispositivo"
              >
                <Download size={14} /> Instalar App
              </button>
            )}
            <button
              type="button"
              className={`btn btn-sm ${activeAlertsCount > 0 ? 'btn-primary' : 'btn-surface'}`}
              onClick={() => setShowMessagesModal(true)}
              title="Mensajes internos y alertas urgentes con alarma"
            >
              <BellRing size={14} /> Mensajes{activeAlertsCount > 0 ? ` (${activeAlertsCount})` : ''}
            </button>
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={() => setShowProfileModal(true)}
              title="Ver Mi Perfil, Permisos y Estado de Alarma"
            >
              <User size={14} /> Mi Perfil
            </button>
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={() => setShowPrintBridgeModal(true)}
              data-testid="topbar_print_bridge_btn"
              style={{
                borderColor: errorPrintJobsCount > 0 ? '#ef4444' : isPcPrintBridgeEnabled ? '#0284c7' : undefined,
                color: errorPrintJobsCount > 0 ? 'var(--red-text)' : isPcPrintBridgeEnabled ? 'var(--blue-text)' : undefined
              }}
              title="Puente de impresión automática SAT 15T2U desde teléfono/nube"
            >
              <Printer size={14} /> 15T2U {isPcPrintBridgeEnabled ? 'ON' : 'OFF'}
              {(pendingPrintJobsCount > 0 || errorPrintJobsCount > 0) && (
                <span
                  className="badge-pill"
                  style={{
                    background: errorPrintJobsCount > 0 ? '#ef4444' : '#0284c7',
                    color: '#fff'
                  }}
                >
                  {pendingPrintJobsCount + errorPrintJobsCount}
                </span>
              )}
            </button>
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={toggleAppTheme}
              data-testid="toggle_web_theme_btn"
              title={appTheme === 'DARK' ? 'Cambiar a Modo Claro para mayor visibilidad' : 'Cambiar a Modo Oscuro'}
            >
              {appTheme === 'DARK' ? <Sun size={14} color="#fbbf24" /> : <Moon size={14} color="#0284c7" />}
              {appTheme === 'DARK' ? 'Claro' : 'Oscuro'}
            </button>
            <button
              type="button"
              className="btn btn-sm btn-surface"
              onClick={() => toggleCleanViewMode()}
              title="Ocultar encabezado para aprovechar toda la pantalla (Vista Limpia)"
            >
              <EyeOff size={14} /> Vista Limpia
            </button>
            <button
              type="button"
              className={`btn btn-sm ${!isOnline ? 'btn-danger-outline' : 'btn-surface'}`}
              onClick={() => reconnectCloud()}
              title="Estado de conexión con la nube (clic para sincronizar)"
              style={{
                borderColor: !isOnline ? '#ef4444' : hasPendingSync ? '#ffb300' : '#2e7d32',
                color: !isOnline ? '#fca5a5' : hasPendingSync ? '#fde047' : '#81c784'
              }}
            >
              {!isOnline ? (
                <>
                  <WifiOff size={14} /> Offline Local
                </>
              ) : hasPendingSync ? (
                <>
                  <RefreshCw size={14} /> Sincronizando...
                </>
              ) : (
                <>
                  <Wifi size={14} /> Nube OK
                </>
              )}
            </button>
            {actualAdmin && criticalSupplies.length > 0 && (
              <button
                type="button"
                className="btn btn-danger-outline btn-sm"
                onClick={() => setCurrentScreen('INVENTORY')}
                title="Ver insumos con stock crítico"
              >
                <AlertTriangle size={14} /> {criticalSupplies.length} Críticos
              </button>
            )}
            {actualAdmin && (
              <button
                type="button"
                className="btn btn-surface btn-sm"
                onClick={() => setSimulateStaff(!simulateStaff)}
                title="Cambiar entre vista Administrador y vista Personal"
              >
                <UserCheck size={14} /> {simulateStaff ? 'Modo Personal' : 'Admin'}
              </button>
            )}
            <button
              type="button"
              className="btn btn-outline btn-sm"
              onClick={logout}
              title="Cerrar sesión manualmente"
            >
              <LogOut size={14} /> Cerrar Sesión
            </button>
          </div>
        </header>
      )}

      {isCleanViewMode && (
        <div className="clean-view-controls">
          <button
            type="button"
            className={`btn btn-sm ${activeAlertsCount > 0 ? 'btn-primary' : 'btn-surface'}`}
            onClick={() => setShowMessagesModal(true)}
            title="Abrir mensajes y alertas del equipo"
          >
            <BellRing size={15} /> Mensajes{activeAlertsCount > 0 ? ` (${activeAlertsCount})` : ''}
          </button>
          <button
            type="button"
            className="btn btn-sm btn-surface"
            onClick={() => setShowProfileModal(true)}
            title="Ver Mi Perfil y Permisos"
          >
            <User size={15} /> Perfil
          </button>
          <button
            type="button"
            className="btn btn-sm btn-surface"
            onClick={toggleAppTheme}
            title={appTheme === 'DARK' ? 'Cambiar a Modo Claro' : 'Cambiar a Modo Oscuro'}
          >
            {appTheme === 'DARK' ? <Sun size={15} color="#fbbf24" /> : <Moon size={15} color="#0284c7" />}
            {appTheme === 'DARK' ? 'Modo Claro' : 'Modo Oscuro'}
          </button>
          <button
            type="button"
            className="btn btn-sm btn-surface"
            onClick={() => toggleCleanViewMode()}
            title="Volver a mostrar la barra de navegación superior"
          >
            <Eye size={16} /> Mostrar Encabezado
          </button>
        </div>
      )}

      <main className={`main-container ${isCleanViewMode ? 'clean-view' : ''} ${isTvDisplayMode && currentScreen === 'KITCHEN' ? 'tv-wide' : ''}`}>
        {currentScreen === 'POS' && <PosPage />}
        {currentScreen === 'KITCHEN' && <KitchenPage />}
        {currentScreen === 'INVENTORY' && <InventoryPage />}
        {currentScreen === 'HOUSE_CONSUMPTION' && <HouseConsumptionPage />}
        {currentScreen === 'MENU_ADMIN' && <MenuAdminPage />}
        {currentScreen === 'CLOSURES' && <ClosuresPage />}
        {currentScreen === 'AI_ASSISTANT' && <AiAssistantPage />}
        {currentScreen === 'SETTINGS' && <SettingsPage />}
      </main>

      <ThermalTicketModal />
      <UrgentAlarmBlockerModal />
      {showMessagesModal && <UrgentMessagesModal onClose={() => setShowMessagesModal(false)} />}
      {showPrintBridgeModal && (
        <PrintBridgeModal
          printJobs={printJobs}
          enabled={isPcPrintBridgeEnabled}
          onToggleEnabled={() => setPcPrintBridgeEnabled(!isPcPrintBridgeEnabled)}
          onReprint={(job) => void reprintPrintJob(job)}
          onDelete={(jobId) => void deletePrintJob(jobId)}
          onClearDone={async () => {
            const done = printJobs.filter((j) => j.status === 'impreso' || j.status === 'error');
            await Promise.all(done.map((j) => deletePrintJob(j.id)));
          }}
          onClose={() => setShowPrintBridgeModal(false)}
        />
      )}
      {showProfileModal && (
        <StaffProfileModal
          user={loggedUser}
          simulateStaff={simulateStaff}
          pushStatus={pushStatus}
          onToggleSimulateStaff={() => setSimulateStaff(!simulateStaff)}
          onEnablePush={enablePushNotifications}
          onRefreshPush={refreshPushStatus}
          onTestPush={sendTestNotification}
          onOpenMessages={() => {
            setShowProfileModal(false);
            setShowMessagesModal(true);
          }}
          onLogout={() => {
            setShowProfileModal(false);
            logout();
          }}
          onClose={() => setShowProfileModal(false)}
        />
      )}
      {toast && <div className="toast-banner">{toast}</div>}
    </div>
  );
};

const StaffProfileModal: React.FC<{
  user: SystemUserDoc;
  simulateStaff: boolean;
  pushStatus: string;
  onToggleSimulateStaff: () => void;
  onEnablePush: () => Promise<void>;
  onRefreshPush: () => void;
  onTestPush: () => Promise<void>;
  onOpenMessages: () => void;
  onLogout: () => void;
  onClose: () => void;
}> = ({
  user,
  simulateStaff,
  pushStatus,
  onToggleSimulateStaff,
  onEnablePush,
  onRefreshPush,
  onTestPush,
  onOpenMessages,
  onLogout,
  onClose
}) => {
  const actualAdmin = isUserAdmin(user);
  const effectiveAdmin = actualAdmin && !simulateStaff;
  const alarmEnabled = user.alarmSoundEnabled !== false;
  const initialLetter = (user.displayName || user.username || 'U').charAt(0).toUpperCase();

  const browserPermission: NotificationPermission | 'unsupported' =
    typeof Notification === 'undefined' ? 'unsupported' : Notification.permission;
  const isSecureContext = typeof window === 'undefined' ? true : window.isSecureContext;
  const supportsServiceWorker = typeof navigator !== 'undefined' && 'serviceWorker' in navigator;

  const isPushActive =
    browserPermission === 'granted' ||
    pushStatus.startsWith('Activadas') ||
    pushStatus.startsWith('FCM Activo');
  const isPushBlocked = browserPermission === 'denied' || pushStatus === 'Bloqueadas en navegador';
  const isPushUnsupported =
    browserPermission === 'unsupported' || pushStatus === 'No compatible' || pushStatus === 'No soportado';

  const [requestingPush, setRequestingPush] = useState(false);
  const [testingPush, setTestingPush] = useState(false);
  const [showPushGuide, setShowPushGuide] = useState(!isPushActive);
  const [deviceTab, setDeviceTab] = useState<'CHROME_PC' | 'IOS_SAFARI'>('CHROME_PC');

  useEffect(() => {
    onRefreshPush();
  }, [onRefreshPush]);

  useEffect(() => {
    if (!isPushActive) {
      setShowPushGuide(true);
    }
  }, [isPushActive]);

  const handleRequestBrowserPermission = async () => {
    setRequestingPush(true);
    try {
      await onEnablePush();
      onRefreshPush();
    } finally {
      setRequestingPush(false);
    }
  };

  const handleTestNotification = async () => {
    setTestingPush(true);
    try {
      await onTestPush();
    } finally {
      setTestingPush(false);
    }
  };

  const statusTone = isPushActive
    ? { bg: 'rgba(67, 160, 71, 0.14)', border: '#43a047', badgeBg: '#1b5e20', badgeText: '#bbf7d0', label: 'ACTIVADAS' }
    : isPushBlocked
      ? { bg: 'rgba(239, 68, 68, 0.12)', border: '#ef4444', badgeBg: '#7f1d1d', badgeText: '#fecaca', label: 'BLOQUEADAS' }
      : isPushUnsupported
        ? { bg: '#23232a', border: '#52525b', badgeBg: '#3f3f46', badgeText: '#e4e4e7', label: 'NO COMPATIBLE' }
        : { bg: 'rgba(255, 179, 0, 0.1)', border: '#ffb300', badgeBg: '#78350f', badgeText: '#fde68a', label: 'DESACTIVADAS' };

  const pcPerms = [
    { label: 'Acceso Web / PC', granted: effectiveAdmin || user.canAccessPc !== false },
    { label: 'POS / Caja PC', granted: effectiveAdmin || (user.canAccessPc !== false && user.canUsePosPc !== false) },
    { label: 'Cocina (KDS) PC', granted: effectiveAdmin || (user.canAccessPc !== false && user.canUseKitchenPc !== false) },
    { label: 'Cobranza PC', granted: effectiveAdmin || (user.canAccessPc !== false && user.canUseBillingPc !== false) },
    { label: 'Inventario PC', granted: effectiveAdmin || (user.canAccessPc !== false && Boolean(user.canUseInventoryPc)) },
    { label: 'Cierres / Reportes PC', granted: effectiveAdmin || (user.canAccessPc !== false && Boolean(user.canUseReportsPc)) }
  ];

  const appPerms = [
    { label: 'POS Móvil', granted: effectiveAdmin || user.canUsePosApp !== false },
    { label: 'Cocina Móvil', granted: effectiveAdmin || user.canUseKitchenApp !== false },
    { label: 'Cobranza Móvil', granted: effectiveAdmin || user.canUseBillingApp !== false },
    { label: 'Inventario Móvil', granted: effectiveAdmin || Boolean(user.canUseInventoryApp) },
    { label: 'Cierres Móvil', granted: effectiveAdmin || Boolean(user.canUseClosuresApp) },
    { label: 'Menú y Extras', granted: effectiveAdmin || Boolean(user.canUseMenuApp) },
    { label: 'Ajustes', granted: effectiveAdmin || Boolean(user.canUseSettingsApp) }
  ];

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel" style={{ maxWidth: 600 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <div
              style={{
                width: 44,
                height: 44,
                borderRadius: '50%',
                background: effectiveAdmin ? '#d32f2f' : '#38bdf8',
                color: effectiveAdmin ? '#fff' : '#000',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                fontWeight: 900,
                fontSize: 18
              }}
            >
              {initialLetter}
            </div>
            <div>
              <h3 style={{ margin: 0 }}>{user.displayName}</h3>
              <div style={{ fontSize: 12, color: '#9ca3af' }}>
                @{user.username} • {effectiveAdmin ? 'Administrador' : 'Personal'}
              </div>
            </div>
          </div>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose} aria-label="Cerrar perfil">
            <X size={16} />
          </button>
        </div>

        {actualAdmin && (
          <div
            className="card"
            style={{
              background: 'var(--bg-surface)',
              marginBottom: 12,
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              gap: 10,
              flexWrap: 'wrap'
            }}
          >
            <div>
              <div style={{ fontWeight: 800, fontSize: 13 }}>
                Vista actual: {simulateStaff ? 'Simulando Personal' : 'Administrador Completo'}
              </div>
              <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                Cambia entre vista completa y vista de cajero/cocina para pruebas.
              </div>
            </div>
            <button type="button" className="btn btn-sm btn-surface" onClick={onToggleSimulateStaff}>
              <UserCheck size={14} /> {simulateStaff ? 'Volver a Admin' : 'Simular Personal'}
            </button>
          </div>
        )}

        {/* Alarma Sonora (Solo lectura para personal; controlada por admin en Ajustes) */}
        <div
          className="card"
          style={{
            background: alarmEnabled ? 'var(--excl-bg)' : 'var(--bg-surface)',
            borderColor: alarmEnabled ? '#ef4444' : 'var(--border-dark)',
            marginBottom: 12
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            {alarmEnabled ? <Volume2 size={20} color="var(--red-text)" /> : <VolumeX size={20} color="var(--text-muted)" />}
            <div>
              <div style={{ fontWeight: 800, fontSize: 13.5 }}>
                Alarma de Mensajes Urgentes: {alarmEnabled ? 'ACTIVADA' : 'SILENCIADA'}
              </div>
              <div style={{ fontSize: 11.5, color: 'var(--text-soft)' }}>
                {alarmEnabled
                  ? 'Solo el Administrador Principal puede silenciar tu alarma; si recibes una alerta urgente, sonará hasta que respondas.'
                  : 'El Administrador Principal desactivó el sonido de alarma en tu usuario.'}
              </div>
            </div>
          </div>
        </div>

        {/* Estado Push FCM + Guía Visual Paso a Paso */}
        <div
          className="card"
          style={{
            background: statusTone.bg,
            borderColor: statusTone.border,
            marginBottom: 12
          }}
        >
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 10, flexWrap: 'wrap' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, flex: 1, minWidth: 220 }}>
              <div
                style={{
                  width: 38,
                  height: 38,
                  borderRadius: 10,
                  background: 'rgba(15, 23, 42, 0.65)',
                  border: `1px solid ${statusTone.border}`,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0
                }}
              >
                {isPushActive ? (
                  <BellRing size={19} color="#4ade80" />
                ) : isPushBlocked ? (
                  <BellOff size={19} color="#f87171" />
                ) : (
                  <Bell size={19} color="#fbbf24" />
                )}
              </div>
              <div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                  <span style={{ fontWeight: 800, fontSize: 13.5 }}>Notificaciones Push</span>
                  <span
                    className="badge-pill"
                    style={{
                      background: statusTone.badgeBg,
                      color: statusTone.badgeText,
                      fontSize: 10
                    }}
                  >
                    {statusTone.label}
                  </span>
                </div>
                <div style={{ fontSize: 11.5, color: 'var(--text-soft)', marginTop: 2 }}>
                  Estado actual: <strong>{pushStatus}</strong>
                </div>
              </div>
            </div>

            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', alignItems: 'center' }}>
              {isPushActive ? (
                <button
                  type="button"
                  className="btn btn-sm btn-green"
                  onClick={() => void handleTestNotification()}
                  disabled={testingPush}
                >
                  <BellRing size={14} /> {testingPush ? 'Enviando...' : 'Probar Alerta'}
                </button>
              ) : (
                !isPushUnsupported && (
                  <button
                    type="button"
                    className="btn btn-sm btn-blue"
                    onClick={() => void handleRequestBrowserPermission()}
                    disabled={requestingPush}
                  >
                    <Bell size={14} /> {requestingPush ? 'Solicitando...' : isPushBlocked ? 'Reintentar Permiso' : 'Activar Push'}
                  </button>
                )
              )}
              <button
                type="button"
                className="btn btn-sm btn-surface"
                onClick={() => setShowPushGuide((prev) => !prev)}
              >
                {showPushGuide ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
                {showPushGuide ? 'Ocultar guía' : 'Guía paso a paso'}
              </button>
            </div>
          </div>

          {/* Guía visual paso a paso cuando está desactivado o desplegada manualmente */}
          {showPushGuide && (
            <div
              style={{
                marginTop: 12,
                paddingTop: 12,
                borderTop: '1px solid var(--border-dark)',
                display: 'flex',
                flexDirection: 'column',
                gap: 10
              }}
            >
              <div style={{ fontSize: 12, fontWeight: 800, color: 'var(--amber-text)' }}>
                Guía visual para activar alertas en tu dispositivo (3 pasos)
              </div>

              {/* Stepper visual de progreso */}
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, minmax(0, 1fr))', gap: 6 }}>
                <div
                  style={{
                    background: 'var(--bg-surface)',
                    border: `1px solid ${isSecureContext && !isPushUnsupported ? '#2e7d32' : '#f59e0b'}`,
                    borderRadius: 10,
                    padding: '8px 10px'
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: 11.5, fontWeight: 800 }}>
                    {isSecureContext && !isPushUnsupported ? (
                      <CheckCircle2 size={14} color="var(--green-text)" />
                    ) : (
                      <AlertCircle size={14} color="var(--amber-text)" />
                    )}
                    1. Conexión
                  </div>
                  <div style={{ fontSize: 10.5, color: 'var(--text-muted)', marginTop: 2 }}>
                    {isSecureContext && !isPushUnsupported ? 'Navegador listo' : 'Requiere HTTPS'}
                  </div>
                </div>

                <div
                  style={{
                    background: 'var(--bg-surface)',
                    border: `1px solid ${isPushActive ? '#2e7d32' : isPushBlocked ? '#ef4444' : '#38bdf8'}`,
                    borderRadius: 10,
                    padding: '8px 10px'
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: 11.5, fontWeight: 800 }}>
                    {isPushActive ? (
                      <CheckCircle2 size={14} color="var(--green-text)" />
                    ) : isPushBlocked ? (
                      <Lock size={14} color="var(--red-text)" />
                    ) : (
                      <Bell size={14} color="var(--blue-text)" />
                    )}
                    2. Permiso
                  </div>
                  <div style={{ fontSize: 10.5, color: 'var(--text-muted)', marginTop: 2 }}>
                    {isPushActive ? 'Concedido' : isPushBlocked ? 'Bloqueado' : 'Pendiente'}
                  </div>
                </div>

                <div
                  style={{
                    background: 'var(--bg-surface)',
                    border: `1px solid ${isPushActive && supportsServiceWorker ? '#2e7d32' : 'var(--border-dark)'}`,
                    borderRadius: 10,
                    padding: '8px 10px'
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: 11.5, fontWeight: 800 }}>
                    {isPushActive && supportsServiceWorker ? (
                      <CheckCircle2 size={14} color="var(--green-text)" />
                    ) : (
                      <BellRing size={14} color="var(--text-muted)" />
                    )}
                    3. Segundo Plano
                  </div>
                  <div style={{ fontSize: 10.5, color: 'var(--text-muted)', marginTop: 2 }}>
                    {isPushActive ? 'Listo para recibir' : 'Al terminar paso 2'}
                  </div>
                </div>
              </div>

              {/* Paso 1 detalle */}
              <div style={{ background: 'var(--bg-surface)', borderRadius: 10, padding: 10, border: '1px solid var(--border-dark)' }}>
                <div style={{ fontWeight: 800, fontSize: 12, marginBottom: 4, display: 'flex', alignItems: 'center', gap: 6 }}>
                  <span className="badge-pill" style={{ background: 'var(--bg-variant)', color: 'var(--text-white)' }}>Paso 1</span>
                  Verifica conexión segura y soporte
                </div>
                <div style={{ fontSize: 11.5, color: 'var(--text-soft)', lineHeight: 1.45 }}>
                  {!isSecureContext ? (
                    <>
                      Esta pestaña no está en <strong>HTTPS</strong>. Abre el enlace seguro de La Parrilla 200 (o usa la app Android) para que el navegador habilite notificaciones.
                    </>
                  ) : isPushUnsupported ? (
                    <>
                      Este navegador no soporta alertas Web Push aquí. En <strong>iPhone / iPad</strong>, primero toca <strong>Compartir → Añadir a pantalla de inicio</strong> y abre la app desde allí.
                    </>
                  ) : (
                    <>
                      Tu navegador soporta notificaciones y estás conectado en modo seguro ({supportsServiceWorker ? 'Service Worker disponible' : 'Modo local'}).
                    </>
                  )}
                </div>
              </div>

              {/* Paso 2 detalle + solicitud directa o desbloqueo visual */}
              <div
                style={{
                  background: 'var(--bg-surface)',
                  borderRadius: 10,
                  padding: 10,
                  border: `1px solid ${isPushBlocked ? '#ef4444' : isPushActive ? '#2e7d32' : '#38bdf8'}`
                }}
              >
                <div style={{ fontWeight: 800, fontSize: 12, marginBottom: 6, display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8, flexWrap: 'wrap' }}>
                  <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                    <span className="badge-pill" style={{ background: isPushBlocked ? '#7f1d1d' : '#0369a1', color: '#fff' }}>Paso 2</span>
                    Concede el permiso al navegador
                  </span>
                  <button
                    type="button"
                    className="btn btn-sm btn-surface"
                    onClick={() => {
                      onRefreshPush();
                    }}
                    style={{ minHeight: 28, padding: '3px 8px', fontSize: 11 }}
                  >
                    <RefreshCw size={12} /> Verificar estado
                  </button>
                </div>

                {isPushActive ? (
                  <div style={{ fontSize: 11.5, color: 'var(--green-text)', fontWeight: 700 }}>
                    ✓ Permiso de notificaciones concedido correctamente en este navegador.
                  </div>
                ) : isPushBlocked ? (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                    <div style={{ fontSize: 11.5, color: 'var(--red-text)', lineHeight: 1.45 }}>
                      El navegador tiene las notificaciones <strong>bloqueadas</strong>, por eso no vuelve a mostrar la ventana automática. Desbloquéalas así:
                    </div>

                    <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                      <button
                        type="button"
                        className={`chip ${deviceTab === 'CHROME_PC' ? 'active' : ''}`}
                        onClick={() => setDeviceTab('CHROME_PC')}
                      >
                        <Monitor size={12} /> Chrome / Edge / Android
                      </button>
                      <button
                        type="button"
                        className={`chip ${deviceTab === 'IOS_SAFARI' ? 'active' : ''}`}
                        onClick={() => setDeviceTab('IOS_SAFARI')}
                      >
                        <Smartphone size={12} /> iPhone / iPad (Safari)
                      </button>
                    </div>

                    {deviceTab === 'CHROME_PC' ? (
                      <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                        {/* Mini diagrama visual de barra de direcciones */}
                        <div
                          style={{
                            background: 'var(--bg-subtle)',
                            border: '1px dashed #0284c7',
                            borderRadius: 10,
                            padding: '8px 10px',
                            display: 'flex',
                            alignItems: 'center',
                            gap: 8,
                            flexWrap: 'wrap',
                            fontSize: 11
                          }}
                        >
                          <span
                            style={{
                              display: 'inline-flex',
                              alignItems: 'center',
                              gap: 4,
                              background: 'var(--extra-bg)',
                              border: '1px solid #0284c7',
                              padding: '3px 8px',
                              borderRadius: 999,
                              color: 'var(--blue-text)',
                              fontWeight: 800
                            }}
                          >
                            <SlidersHorizontal size={12} /> <Lock size={11} /> Toca aquí
                          </span>
                          <span style={{ color: 'var(--text-muted)' }}>→</span>
                          <span style={{ color: 'var(--text-white)', fontWeight: 700 }}>Permisos / Config. del sitio</span>
                          <span style={{ color: 'var(--text-muted)' }}>→</span>
                          <span
                            style={{
                              background: '#166534',
                              color: '#ffffff',
                              padding: '2px 8px',
                              borderRadius: 6,
                              fontWeight: 800
                            }}
                          >
                            Notificaciones: Permitir
                          </span>
                        </div>
                        <ol style={{ margin: 0, paddingLeft: 18, fontSize: 11.5, color: 'var(--text-soft)', lineHeight: 1.55 }}>
                          <li>Pulsa el ícono del <strong>candado o ajustes</strong> a la izquierda de la dirección web arriba.</li>
                          <li>Activa el interruptor de <strong>Notificaciones</strong> (cámbialo de <em>Bloquear</em> a <em>Permitir</em>).</li>
                          <li>Pulsa <strong>“Verificar estado”</strong> o recarga la página si el navegador lo pide.</li>
                        </ol>
                      </div>
                    ) : (
                      <ol style={{ margin: 0, paddingLeft: 18, fontSize: 11.5, color: 'var(--text-soft)', lineHeight: 1.55 }}>
                        <li>En Safari toca <strong>Compartir</strong> y elige <strong>Añadir a pantalla de inicio</strong>.</li>
                        <li>Abre La Parrilla 200 desde el ícono creado en tu pantalla de inicio.</li>
                        <li>Ve a <strong>Ajustes de iOS → Notificaciones → La Parrilla 200</strong> y activa <strong>Permitir notificaciones</strong>.</li>
                      </ol>
                    )}

                    <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-blue"
                        onClick={() => void handleRequestBrowserPermission()}
                        disabled={requestingPush}
                      >
                        <RefreshCw size={13} /> {requestingPush ? 'Verificando...' : 'Ya lo activé, comprobar ahora'}
                      </button>
                    </div>
                  </div>
                ) : (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                    <div style={{ fontSize: 11.5, color: 'var(--text-soft)', lineHeight: 1.45 }}>
                      Pulsa el botón <strong>“Solicitar Permiso del Navegador”</strong> y luego elige <strong>Permitir</strong> en el cuadro emergente que aparecerá en tu pantalla.
                    </div>
                    {!isPushUnsupported && (
                      <div>
                        <button
                          type="button"
                          className="btn btn-blue"
                          style={{ width: '100%' }}
                          onClick={() => void handleRequestBrowserPermission()}
                          disabled={requestingPush}
                        >
                          <BellRing size={15} />
                          {requestingPush ? 'Esperando respuesta del navegador...' : 'Solicitar Permiso del Navegador'}
                        </button>
                      </div>
                    )}
                  </div>
                )}
              </div>

              {/* Paso 3 detalle */}
              <div style={{ background: 'var(--bg-surface)', borderRadius: 10, padding: 10, border: '1px solid var(--border-dark)' }}>
                <div style={{ fontWeight: 800, fontSize: 12, marginBottom: 4, display: 'flex', alignItems: 'center', gap: 6 }}>
                  <span className="badge-pill" style={{ background: 'var(--bg-variant)', color: 'var(--text-white)' }}>Paso 3</span>
                  Recibe alertas incluso en segundo plano
                </div>
                <div style={{ fontSize: 11.5, color: 'var(--text-soft)', lineHeight: 1.45 }}>
                  Una vez activadas, recibirás avisos cuando un <strong>pedido esté listo en cocina</strong>, haya <strong>insumos críticos</strong> o un administrador envíe un <strong>mensaje urgente</strong>.
                </div>
                {isPushActive && (
                  <button
                    type="button"
                    className="btn btn-sm btn-green"
                    style={{ marginTop: 8 }}
                    onClick={() => void handleTestNotification()}
                    disabled={testingPush}
                  >
                    <BellRing size={13} /> {testingPush ? 'Enviando...' : 'Enviar Notificación de Prueba'}
                  </button>
                )}
              </div>
            </div>
          )}
        </div>

        {/* Permisos */}
        <div className="card" style={{ background: 'var(--bg-surface)', marginBottom: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontWeight: 800, fontSize: 13, marginBottom: 8 }}>
            <ShieldCheck size={16} color="var(--amber-text)" /> Permisos Web / PC
          </div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginBottom: 12 }}>
            {pcPerms.map((p) => (
              <span
                key={p.label}
                className="badge-pill"
                style={{
                  background: p.granted ? '#1b5e20' : 'var(--bg-variant)',
                  color: p.granted ? '#fff' : 'var(--text-muted)'
                }}
              >
                {p.granted ? '✓' : '✕'} {p.label}
              </span>
            ))}
          </div>

          <div style={{ fontWeight: 800, fontSize: 13, marginBottom: 8 }}>Permisos App Móvil</div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
            {appPerms.map((p) => (
              <span
                key={p.label}
                className="badge-pill"
                style={{
                  background: p.granted ? '#1e3a5f' : 'var(--bg-variant)',
                  color: p.granted ? '#bae6fd' : 'var(--text-muted)'
                }}
              >
                {p.granted ? '✓' : '✕'} {p.label}
              </span>
            ))}
          </div>
        </div>

        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-surface" style={{ flex: 1 }} onClick={onOpenMessages}>
            <BellRing size={15} /> Buzón de Mensajes
          </button>
          <button type="button" className="btn btn-danger-outline" onClick={onLogout}>
            <LogOut size={15} /> Cerrar Sesión
          </button>
        </div>
      </div>
    </div>
  );
};

const PrintBridgeModal: React.FC<{
  printJobs: PrintJobDoc[];
  enabled: boolean;
  onToggleEnabled: () => void;
  onReprint: (job: PrintJobDoc) => void;
  onDelete: (jobId: string) => void;
  onClearDone: () => Promise<void>;
  onClose: () => void;
}> = ({ printJobs, enabled, onToggleEnabled, onReprint, onDelete, onClearDone, onClose }) => {
  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" style={{ maxWidth: 640 }} onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <Printer size={20} color="var(--blue-text)" />
            <div>
              <h3 style={{ margin: 0 }}>Puente de Impresión Remota SAT 15T2U</h3>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Recibe tickets enviados desde teléfonos Android/móviles e imprime al instante en esta PC
              </div>
            </div>
          </div>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose} aria-label="Cerrar">
            <X size={16} />
          </button>
        </div>

        <div
          className="card"
          style={{
            background: enabled ? 'rgba(2, 132, 199, 0.12)' : 'var(--bg-subtle)',
            borderColor: enabled ? '#0284c7' : 'var(--border-dark)',
            marginBottom: 12,
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 10,
            flexWrap: 'wrap'
          }}
        >
          <div>
            <div style={{ fontWeight: 800, fontSize: 14 }}>
              Impresión Automática en esta PC: {enabled ? 'ACTIVA' : 'PAUSADA'}
            </div>
            <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
              {enabled
                ? 'Todo trabajo en estado "pendiente" se imprime automáticamente en la impresora predeterminada (15T2U).'
                : 'En pausa: los trabajos quedan en cola hasta activar una PC puente o pulsar Reimprimir.'}
            </div>
          </div>
          <button
            type="button"
            className={`btn btn-sm ${enabled ? 'btn-green' : 'btn-surface'}`}
            onClick={onToggleEnabled}
            data-testid="print_bridge_toggle_btn"
          >
            {enabled ? 'Activa (Pausar)' : 'Activar en esta PC'}
          </button>
        </div>

        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 }}>
          <span style={{ fontWeight: 800, fontSize: 13 }}>Cola reciente ({printJobs.length})</span>
          {printJobs.some((j) => j.status === 'impreso' || j.status === 'error') && (
            <button type="button" className="btn btn-sm btn-surface" onClick={() => void onClearDone()}>
              Limpiar impresos
            </button>
          )}
        </div>

        {printJobs.length === 0 ? (
          <div style={{ textAlign: 'center', padding: 28, color: 'var(--text-muted)', fontSize: 13 }}>
            No hay trabajos de impresión remota en cola todavía.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8, maxHeight: '50vh', overflowY: 'auto' }}>
            {printJobs.map((job) => {
              const badgeColor =
                job.status === 'impreso'
                  ? '#1b5e20'
                  : job.status === 'error'
                    ? '#991b1b'
                    : job.status === 'imprimiendo'
                      ? '#b45309'
                      : '#0369a1';
              return (
                <div
                  key={job.id}
                  style={{
                    background: 'var(--bg-surface)',
                    border: '1px solid var(--border-dark)',
                    borderRadius: 10,
                    padding: 10,
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    gap: 10,
                    flexWrap: 'wrap'
                  }}
                >
                  <div style={{ flex: 1, minWidth: 200 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                      <span className="badge-pill" style={{ background: badgeColor, color: '#fff', textTransform: 'uppercase' }}>
                        {job.status}
                      </span>
                      <strong style={{ fontSize: 13.5 }}>{job.title || job.jobType}</strong>
                      <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>({job.paperWidth || 58}mm)</span>
                    </div>
                    <div style={{ fontSize: 12, color: 'var(--text-soft)', marginTop: 2 }}>
                      {job.tableOrDestination ? `${job.tableOrDestination} • ` : ''}
                      {job.customerName || 'Cliente'}
                      {job.totalUsd > 0 ? ` • $${job.totalUsd.toFixed(2)}` : ''}
                    </div>
                    <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                      {new Date(job.createdAt).toLocaleString('es-VE')} • Por: {job.requestedBy || 'Equipo'} ({job.sourcePlatform})
                    </div>
                    {job.errorMessage && (
                      <div style={{ fontSize: 11, color: 'var(--red-text)', marginTop: 2 }}>{job.errorMessage}</div>
                    )}
                  </div>
                  <div style={{ display: 'flex', gap: 6 }}>
                    <button type="button" className="btn btn-sm btn-blue" onClick={() => onReprint(job)}>
                      <Printer size={13} /> Reimprimir
                    </button>
                    <button type="button" className="btn btn-sm btn-danger-outline" onClick={() => onDelete(job.id)}>
                      <X size={13} />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};

export default App;
