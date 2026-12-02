import React, { useMemo, useState } from 'react';
import {
  BellRing,
  KeyRound,
  Monitor,
  Moon,
  Plus,
  Printer,
  Save,
  Settings as SettingsIcon,
  ShieldCheck,
  Sun,
  Trash2,
  UserCog,
  Users,
  Volume2,
  VolumeX,
  X
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { isUserAdmin, type BusinessConfigDoc, type SystemUserDoc } from '../types/models';
import { KITCHEN_TONE_OPTIONS } from '../utils/kitchenTvAudio';
import { printThermalHtml } from '../utils/thermalPrinter';

export const SettingsPage: React.FC = () => {
  const {
    config,
    paperWidth,
    setPaperWidth,
    systemUsers,
    loggedUser,
    simulateStaff,
    setSimulateStaff,
    pushStatus,
    enablePushNotifications,
    kitchenAlertTone,
    setKitchenAlertTone,
    previewKitchenAlertTone,
    stopKitchenAlertPreview,
    saveConfig,
    saveUser,
    toggleUserAlarmSound,
    deleteUser,
    clearTestOrdersAndClosures,
    appTheme,
    setAppTheme,
    showToast
  } = useApp();

  const actualAdmin = isUserAdmin(loggedUser);
  const isPrimaryAdmin = loggedUser?.username?.trim().toLowerCase() === 'admin';
  const [cleaningTestData, setCleaningTestData] = useState(false);

  const [rateInput, setRateInput] = useState(config.exchangeRateUsdToBs.toFixed(2));
  const [formConfig, setFormConfig] = useState<BusinessConfigDoc>(config);
  const [userModal, setUserModal] = useState<{ mode: 'NEW' | 'EDIT'; user: SystemUserDoc; prevUsername?: string } | null>(null);
  const [adminQuickModal, setAdminQuickModal] = useState(false);

  // Sync form when remote config updates
  React.useEffect(() => {
    setFormConfig(config);
    setRateInput(config.exchangeRateUsdToBs.toFixed(2));
  }, [config]);

  const adminUser = useMemo(
    () =>
      systemUsers.find((u) => isUserAdmin(u)) || {
        id: 'admin',
        username: 'admin',
        password: 'admin200',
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
      },
    [systemUsers]
  );

  const handleSaveRate = async () => {
    const val = parseFloat(rateInput.replace(',', '.'));
    if (isNaN(val) || val <= 0) {
      showToast('Ingresa una tasa válida en Bs/$');
      return;
    }
    await saveConfig({ ...config, exchangeRateUsdToBs: val });
  };

  const handleSaveBusinessConfig = async (e: React.FormEvent) => {
    e.preventDefault();
    await saveConfig({
      ...formConfig,
      printerWidthMm: paperWidth === 58 ? 48 : 72
    });
  };

  const handleTestThermalPrint = () => {
    const w = paperWidth === 58 ? 48 : 72;
    const html = `<!DOCTYPE html><html><head><meta charset="utf-8" /><style>
      @page { size: ${paperWidth}mm auto; margin: 0mm !important; }
      * { margin: 0; padding: 0; box-sizing: border-box; color: #000 !important; }
      body { font-family: 'Courier New', monospace; font-size: ${paperWidth === 58 ? '12px' : '14px'}; background: #fff; }
      .ticket { width: ${w}mm; max-width: ${w}mm; margin: 0; padding: 0; }
      .center { text-align: center; } .bold { font-weight: 900; }
      .dashed { border-top: 1px dashed #000; margin: 5px 0; }
    </style></head><body><div class="ticket">
      <div class="center bold">${formConfig.businessName}</div>
      <div class="center">RIF: ${formConfig.rif} | Telf: ${formConfig.phone}</div>
      <div class="dashed"></div>
      <div class="center bold">PRUEBA TÉRMICA ${paperWidth}MM (WEB PC)</div>
      <div class="dashed"></div>
      <div>• Impresión sin marcos ni bordes: OK</div>
      <div>• Ancho útil ${w}mm SAT 15T2U: OK</div>
      <div>• Sincronización Firebase en la nube: OK</div>
      <div class="dashed"></div>
      <div class="center">${formConfig.ticketFooter}</div>
    </div></body></html>`;
    printThermalHtml(html);
  };

  const openNewUserModal = () => {
    setUserModal({
      mode: 'NEW',
      user: {
        id: '',
        username: '',
        password: '',
        displayName: '',
        role: 'STAFF',
        createdAt: Date.now(),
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
        canUseKitchenPc: true,
        canUseBillingPc: true,
        canUseInventoryPc: false,
        canUseReportsPc: false,
        alarmSoundEnabled: true
      }
    });
  };

  const previewRate = parseFloat(rateInput.replace(',', '.')) || config.exchangeRateUsdToBs || 65;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* Header */}
      <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        <SettingsIcon size={24} color="#e53935" />
        <div>
          <h2 style={{ margin: 0, fontSize: 19, fontWeight: 900 }}>Panel de Configuración y Permisos</h2>
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
            Apariencia (Modo Oscuro / Claro), tasa del día (USD ↔ Bs), impresión térmica y personal (App + PC)
          </div>
        </div>
      </div>

      {/* Appearance Theme Selector (Dark / Light) */}
      <div className="card" style={{ borderColor: appTheme === 'LIGHT' ? '#0284c7' : 'var(--border-dark)' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            {appTheme === 'LIGHT' ? (
              <Sun size={22} color="var(--amber-text)" />
            ) : (
              <Moon size={22} color="var(--blue-text)" />
            )}
            <div>
              <h3 style={{ margin: 0, fontSize: 15, fontWeight: 800 }}>
                Apariencia de Pantalla (Modo Oscuro / Modo Claro)
              </h3>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Cambia a Modo Claro de alto contraste si se ve mejor en tu pantalla, cocina o Smart TV
              </div>
            </div>
          </div>

          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <button
              type="button"
              data-testid="settings_theme_dark_btn"
              className={`chip ${appTheme === 'DARK' ? 'active' : ''}`}
              style={{ minHeight: 40, padding: '8px 14px', fontSize: 13 }}
              onClick={() => setAppTheme('DARK')}
            >
              <Moon size={15} /> Modo Oscuro
            </button>
            <button
              type="button"
              data-testid="settings_theme_light_btn"
              className={`chip ${appTheme === 'LIGHT' ? 'active' : ''}`}
              style={{ minHeight: 40, padding: '8px 14px', fontSize: 13 }}
              onClick={() => setAppTheme('LIGHT')}
            >
              <Sun size={15} /> Modo Claro
            </button>
          </div>
        </div>
      </div>

      {/* Exchange Rate (USD <-> Bs) */}
      <div className="card">
        <h3 style={{ margin: '0 0 10px', fontSize: 15, fontWeight: 800, color: 'var(--amber-text)' }}>
          Tasa de Cambio del Día (Dólares USD ↔ Bolívares Bs)
        </h3>
        <div style={{ display: 'flex', gap: 10, alignItems: 'end', flexWrap: 'wrap' }}>
          <div style={{ flex: '1 1 220px' }}>
            <label className="label">Bolívares (Bs) por cada $1 USD</label>
            <input
              type="number"
              step="0.01"
              className="input"
              value={rateInput}
              onChange={(e) => setRateInput(e.target.value)}
            />
          </div>
          <button type="button" className="btn btn-primary" style={{ height: 44 }} onClick={handleSaveRate}>
            <Save size={16} /> Guardar Tasa del Día
          </button>
        </div>
        <div style={{ fontSize: 12.5, color: 'var(--amber-text)', fontWeight: 700, marginTop: 8 }}>
          Conversión en tiempo real: $1 USD = {previewRate.toFixed(2)} Bs • $10 USD = {(previewRate * 10).toFixed(2)} Bs
        </div>
      </div>

      {/* Push Notifications FCM (2do Plano) */}
      <div className="card" style={{ borderColor: 'rgba(56, 189, 248, 0.35)' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <BellRing size={22} color="var(--blue-text)" />
            <div>
              <h3 style={{ margin: 0, fontSize: 15, fontWeight: 800 }}>Notificaciones Push en Segundo Plano (FCM)</h3>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Estado: <strong style={{ color: 'var(--blue-text)' }}>{pushStatus}</strong> • Recibe alertas de pedidos listos e insumos críticos incluso con la pestaña cerrada
              </div>
            </div>
          </div>
          <button type="button" className="btn btn-primary" onClick={() => void enablePushNotifications()}>
            <BellRing size={15} /> Activar Push (2do Plano)
          </button>
        </div>
      </div>

      {/* Kitchen Alert Tone Selector (15s) */}
      <div className="card" style={{ borderColor: 'rgba(245, 158, 11, 0.45)' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <Volume2 size={22} color="var(--amber-text)" />
            <div>
              <h3 style={{ margin: 0, fontSize: 15, fontWeight: 800 }}>
                Tono de Notificación en Cocina (15s)
              </h3>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Elige la melodía de 15 segundos para nuevos pedidos en este navegador / Smart TV / Tablet
              </div>
            </div>
          </div>
          <div style={{ display: 'flex', gap: 8 }}>
            <button
              type="button"
              className="btn btn-sm btn-primary"
              data-testid="settings_test_kitchen_tone_btn"
              onClick={() => void previewKitchenAlertTone(kitchenAlertTone)}
            >
              <Volume2 size={14} /> Probar 15s
            </button>
            <button
              type="button"
              className="btn btn-sm btn-surface"
              data-testid="settings_stop_kitchen_tone_btn"
              onClick={stopKitchenAlertPreview}
            >
              <VolumeX size={14} /> Detener
            </button>
          </div>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(230px, 1fr))', gap: 8 }}>
          {KITCHEN_TONE_OPTIONS.map((opt) => {
            const selected = kitchenAlertTone === opt.id;
            return (
              <div
                key={opt.id}
                onClick={() => {
                  setKitchenAlertTone(opt.id);
                  void previewKitchenAlertTone(opt.id);
                }}
                data-testid={`settings_tone_option_${opt.id}`}
                style={{
                  cursor: 'pointer',
                  padding: '10px 12px',
                  borderRadius: 10,
                  background: selected ? 'var(--note-bg)' : 'var(--bg-surface)',
                  border: `1.5px solid ${selected ? '#f59e0b' : 'var(--border-dark)'}`,
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 4
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <input
                    type="radio"
                    name="kitchen_alert_tone"
                    checked={selected}
                    onChange={() => setKitchenAlertTone(opt.id)}
                    style={{ accentColor: '#f59e0b' }}
                  />
                  <strong style={{ fontSize: 13.5, color: selected ? 'var(--amber-text)' : 'var(--text-white)' }}>
                    {opt.label}
                  </strong>
                </div>
                <div style={{ fontSize: 11.5, color: 'var(--text-muted)', paddingLeft: 22 }}>{opt.description}</div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Business & Thermal Printer Config */}
      <form className="card" onSubmit={handleSaveBusinessConfig}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 12 }}>
          <div>
            <h3 style={{ margin: 0, fontSize: 15, fontWeight: 800 }}>
              Negocio e Impresión Térmica (SAT 15T2U / 58mm & 80mm)
            </h3>
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
              Personaliza los datos de factura y selecciona el ancho de rollo predeterminado en esta PC
            </div>
          </div>

          <div style={{ display: 'flex', gap: 6 }}>
            <button
              type="button"
              className={`chip ${paperWidth === 58 ? 'active' : ''}`}
              onClick={() => setPaperWidth(58)}
            >
              Rollo 58mm
            </button>
            <button
              type="button"
              className={`chip ${paperWidth === 80 ? 'active' : ''}`}
              onClick={() => setPaperWidth(80)}
            >
              Rollo 80mm
            </button>
          </div>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: 10 }}>
          <div>
            <label className="label">Nombre del Negocio</label>
            <input
              className="input"
              value={formConfig.businessName}
              onChange={(e) => setFormConfig({ ...formConfig, businessName: e.target.value })}
            />
          </div>
          <div>
            <label className="label">RIF</label>
            <input
              className="input"
              value={formConfig.rif}
              onChange={(e) => setFormConfig({ ...formConfig, rif: e.target.value })}
            />
          </div>
          <div>
            <label className="label">Teléfono</label>
            <input
              className="input"
              value={formConfig.phone}
              onChange={(e) => setFormConfig({ ...formConfig, phone: e.target.value })}
            />
          </div>
          <div>
            <label className="label">Dirección</label>
            <input
              className="input"
              value={formConfig.address}
              onChange={(e) => setFormConfig({ ...formConfig, address: e.target.value })}
            />
          </div>
        </div>

        <div style={{ marginTop: 10 }}>
          <label className="label">Mensaje de Encabezado del Ticket</label>
          <input
            className="input"
            value={formConfig.ticketHeader}
            onChange={(e) => setFormConfig({ ...formConfig, ticketHeader: e.target.value })}
          />
        </div>

        <div style={{ marginTop: 10 }}>
          <label className="label">Mensaje de Despedida / Pie de Ticket</label>
          <textarea
            className="textarea"
            rows={2}
            value={formConfig.ticketFooter}
            onChange={(e) => setFormConfig({ ...formConfig, ticketFooter: e.target.value })}
          />
        </div>

        <div style={{ display: 'flex', gap: 10, marginTop: 14, flexWrap: 'wrap' }}>
          <button type="submit" className="btn btn-primary">
            <Save size={16} /> Guardar Cambios
          </button>
          <button type="button" className="btn btn-outline" onClick={handleTestThermalPrint}>
            <Printer size={16} /> Probar Impresión {paperWidth}mm
          </button>
        </div>
      </form>

      {/* Cloud / Web URL Card */}
      <div className="card">
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 8 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <Monitor size={20} color="var(--blue-text)" />
            <h3 style={{ margin: 0, fontSize: 15, fontWeight: 800 }}>Modo Web / Netlify en la Nube</h3>
          </div>
          <span className="badge-pill" style={{ background: '#1b5e20', color: '#fff' }}>
            SINCRONIZADO CON ANDROID
          </span>
        </div>
        <p style={{ fontSize: 12.5, color: 'var(--text-muted)', margin: '8px 0 0' }}>
          Esta aplicación web se conecta directamente en tiempo real a la misma base de datos Firebase que la app
          Android. Puedes abrirla desde cualquier PC, tablet o teléfono en{' '}
          <strong style={{ color: 'var(--blue-text)' }}>{window.location.origin}</strong>.
        </p>
      </div>

      {/* Safe Test Data Cleanup (Only Primary User 'admin') */}
      {isPrimaryAdmin && (
        <div className="card" style={{ borderColor: 'rgba(239, 68, 68, 0.45)', background: 'var(--urgent-card-bg)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
            <div>
              <h3 style={{ margin: 0, fontSize: 15, fontWeight: 900, color: 'var(--red-text)' }}>
                🧹 Limpiar Pedidos y Cierres de Prueba
              </h3>
              <div style={{ fontSize: 12, color: 'var(--text-soft)', marginTop: 4 }}>
                Elimina únicamente comandas en <strong>orders</strong> y cierres en <strong>closures</strong> para dejar el sistema en cero.
                <br />
                <span style={{ color: 'var(--green-text)', fontWeight: 700 }}>
                  ✓ Conserva intactos tu Menú, Inventario de Insumos, Clientes y Usuarios.
                </span>
              </div>
            </div>
            <button
              type="button"
              className="btn btn-danger-outline"
              disabled={cleaningTestData}
              onClick={async () => {
                if (
                  !window.confirm(
                    '¿Seguro que deseas borrar TODOS los pedidos y cierres de prueba?\n\nTu Menú, Insumos de Inventario, Clientes y Usuarios NO se tocarán.'
                  )
                ) {
                  return;
                }
                setCleaningTestData(true);
                try {
                  await clearTestOrdersAndClosures();
                } finally {
                  setCleaningTestData(false);
                }
              }}
            >
              <Trash2 size={15} /> {cleaningTestData ? 'Limpiando...' : 'Limpiar Pedidos y Cierres'}
            </button>
          </div>
        </div>
      )}

      {/* Users & Permissions Management */}
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10, marginBottom: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <Users size={20} color="#e53935" />
            <div>
              <h3 style={{ margin: 0, fontSize: 16, fontWeight: 800 }}>Gestión de Personal, Claves y Permisos</h3>
              <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                Define exactamente qué módulos puede usar cada perfil en la App Móvil y en la PC / Web
              </div>
            </div>
          </div>

          {actualAdmin && (
            <button type="button" className="btn btn-primary" onClick={openNewUserModal}>
              <Plus size={16} /> Nuevo Personal
            </button>
          )}
        </div>

        {/* Admin Quick Card + View Switcher */}
        {actualAdmin && (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: 10, marginBottom: 14 }}>
            <div style={{ background: 'var(--excl-bg)', border: '1px solid #d32f2f', borderRadius: 12, padding: 12, display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
              <div>
                <div style={{ fontWeight: 800, fontSize: 13 }}>👑 Cuenta Administrador</div>
                <div style={{ fontSize: 12, color: 'var(--amber-text)', fontWeight: 700 }}>
                  Usuario: @{adminUser.username} | Clave: {adminUser.password}
                </div>
              </div>
              <button type="button" className="btn btn-primary btn-sm" onClick={() => setAdminQuickModal(true)}>
                <KeyRound size={14} /> Cambiar Admin
              </button>
            </div>

            <div style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-dark)', borderRadius: 12, padding: 12, display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
              <div>
                <div style={{ fontWeight: 800, fontSize: 13 }}>Simular Vista de Personal</div>
                <div style={{ fontSize: 12, color: simulateStaff ? 'var(--green-text)' : 'var(--amber-text)', fontWeight: 700 }}>
                  {simulateStaff ? '🍳 Viendo como Personal (POS / Cocina)' : '👑 Viendo como Administrador'}
                </div>
              </div>
              <button
                type="button"
                className={`btn btn-sm ${simulateStaff ? 'btn-primary' : 'btn-green'}`}
                onClick={() => setSimulateStaff(!simulateStaff)}
              >
                <ShieldCheck size={14} /> {simulateStaff ? 'Volver a Admin' : 'Ver como Personal'}
              </button>
            </div>
          </div>
        )}

        {/* User List */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          {systemUsers.map((u) => {
            const uAdmin = isUserAdmin(u);
            const appPerms = [
              u.canUsePosApp && 'POS',
              u.canUseKitchenApp && 'Cocina',
              u.canUseBillingApp && 'Cobros',
              u.canUseInventoryApp && 'Stock',
              u.canUseClosuresApp && 'Cierres',
              u.canUseMenuApp && 'Menú',
              u.canUseSettingsApp && 'Ajustes'
            ].filter(Boolean);

            const pcPerms = !u.canAccessPc
              ? []
              : [
                  u.canUsePosPc && 'POS',
                  u.canUseKitchenPc && 'Cocina',
                  u.canUseBillingPc && 'Cobros',
                  u.canUseInventoryPc && 'Stock',
                  u.canUseReportsPc && 'Cierres'
                ].filter(Boolean);

            return (
              <div
                key={u.username}
                style={{
                  background: 'var(--bg-surface)',
                  border: '1px solid var(--border-dark)',
                  borderRadius: 12,
                  padding: 12,
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: 12,
                  flexWrap: 'wrap'
                }}
              >
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                    <strong style={{ fontSize: 14.5 }}>{u.displayName || u.username}</strong>
                    <span style={{ fontSize: 12, color: 'var(--amber-text)', fontWeight: 700 }}>@{u.username}</span>
                    <span
                      className="badge-pill"
                      style={{
                        background: uAdmin ? 'var(--excl-bg)' : 'rgba(67,160,71,0.18)',
                        color: uAdmin ? 'var(--excl-text)' : 'var(--green-text)'
                      }}
                    >
                      {uAdmin ? '👑 ADMIN' : '🍳 PERSONAL'}
                    </span>
                    <span
                      className="badge-pill"
                      style={{
                        background: u.alarmSoundEnabled !== false ? 'rgba(34,197,94,0.18)' : 'var(--bg-variant)',
                        color: u.alarmSoundEnabled !== false ? 'var(--green-text)' : 'var(--text-muted)'
                      }}
                    >
                      {u.alarmSoundEnabled !== false ? '🔊 Alarma ON' : '🔇 Silenciada'}
                    </span>
                  </div>
                  {!uAdmin && (
                    <div style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 4 }}>
                      <div>📱 App: {appPerms.length ? appPerms.join(', ') : 'Sin módulos'}</div>
                      <div style={{ color: u.canAccessPc ? 'var(--green-text)' : 'var(--red-text)' }}>
                        💻 PC/Web:{' '}
                        {!u.canAccessPc
                          ? '🚫 Acceso bloqueado en PC'
                          : pcPerms.length
                          ? pcPerms.join(', ')
                          : 'Solo lectura'}
                      </div>
                    </div>
                  )}
                </div>

                {actualAdmin && (
                  <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                    <button
                      type="button"
                      className={`btn btn-sm ${u.alarmSoundEnabled !== false ? 'btn-green' : 'btn-surface'}`}
                      onClick={() => void toggleUserAlarmSound(u.username, u.alarmSoundEnabled === false)}
                      title="Solo Admin: activar o desactivar sonido de alarmas urgentes para este usuario"
                    >
                      {u.alarmSoundEnabled !== false ? <Volume2 size={14} /> : <VolumeX size={14} />}
                      {u.alarmSoundEnabled !== false ? 'Sonido ON' : 'Silenciado'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-surface btn-sm"
                      onClick={() => setUserModal({ mode: 'EDIT', user: { ...u }, prevUsername: u.username })}
                    >
                      <UserCog size={14} /> Editar Permisos
                    </button>
                    {u.username !== loggedUser?.username && (
                      <button
                        type="button"
                        className="btn btn-danger-outline btn-sm"
                        onClick={() => {
                          if (window.confirm(`¿Eliminar al usuario @${u.username}?`)) {
                            deleteUser(u.username);
                          }
                        }}
                      >
                        <Trash2 size={14} />
                      </button>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>

      {/* Add/Edit User Modal */}
      {userModal && (
        <UserEditorModal
          mode={userModal.mode}
          initialUser={userModal.user}
          onClose={() => setUserModal(null)}
          onSave={async (user) => {
            await saveUser(user, userModal.prevUsername || null);
            setUserModal(null);
          }}
        />
      )}

      {/* Quick Admin Password Modal */}
      {adminQuickModal && (
        <AdminCredsModal
          adminUser={adminUser}
          onClose={() => setAdminQuickModal(false)}
          onSave={async (updated) => {
            await saveUser(updated, adminUser.username);
            setAdminQuickModal(false);
          }}
        />
      )}
    </div>
  );
};

const UserEditorModal: React.FC<{
  mode: 'NEW' | 'EDIT';
  initialUser: SystemUserDoc;
  onClose: () => void;
  onSave: (u: SystemUserDoc) => Promise<void>;
}> = ({ mode, initialUser, onClose, onSave }) => {
  const [user, setUser] = useState<SystemUserDoc>(initialUser);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const isAdmin = user.role.toUpperCase() === 'ADMIN';

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanUser = user.username.trim().toLowerCase().replace(/[^a-z0-9_]/g, '');
    if (!cleanUser || !user.password.trim()) {
      setError('Usuario y clave son obligatorios.');
      return;
    }
    setSaving(true);
    try {
      await onSave({
        ...user,
        id: cleanUser,
        username: cleanUser,
        displayName: user.displayName.trim() || cleanUser,
        canUsePosApp: isAdmin ? true : user.canUsePosApp,
        canUseKitchenApp: isAdmin ? true : user.canUseKitchenApp,
        canUseBillingApp: isAdmin ? true : user.canUseBillingApp,
        canUseInventoryApp: isAdmin ? true : user.canUseInventoryApp,
        canUseClosuresApp: isAdmin ? true : user.canUseClosuresApp,
        canUseMenuApp: isAdmin ? true : user.canUseMenuApp,
        canUseSettingsApp: isAdmin ? true : user.canUseSettingsApp,
        canAccessPc: isAdmin ? true : user.canAccessPc,
        canUsePosPc: isAdmin ? true : user.canUsePosPc,
        canUseKitchenPc: isAdmin ? true : user.canUseKitchenPc,
        canUseBillingPc: isAdmin ? true : user.canUseBillingPc,
        canUseInventoryPc: isAdmin ? true : user.canUseInventoryPc,
        canUseReportsPc: isAdmin ? true : user.canUseReportsPc,
        alarmSoundEnabled: user.alarmSoundEnabled !== false
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <form className="modal-panel modal-panel-xl" onClick={(e) => e.stopPropagation()} onSubmit={handleSubmit}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
          <h3 style={{ margin: 0, fontSize: 18, fontWeight: 900 }}>
            {mode === 'NEW' ? 'Agregar Nuevo Personal' : `Permisos de @${initialUser.username}`}
          </h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: 10 }}>
          <div>
            <label className="label">Nombre del Colaborador</label>
            <input
              className="input"
              value={user.displayName}
              onChange={(e) => setUser({ ...user, displayName: e.target.value })}
              placeholder="Ej: María Gómez"
            />
          </div>
          <div>
            <label className="label">Usuario de Acceso</label>
            <input
              className="input"
              value={user.username}
              onChange={(e) => setUser({ ...user, username: e.target.value.toLowerCase().replace(/[^a-z0-9_]/g, '') })}
              placeholder="Ej: maria"
            />
          </div>
          <div>
            <label className="label">Clave / Contraseña</label>
            <input
              className="input"
              value={user.password}
              onChange={(e) => setUser({ ...user, password: e.target.value })}
              placeholder="Ej: 1234"
            />
          </div>
          <div>
            <label className="label">Rol Principal</label>
            <select
              className="select"
              value={user.role}
              onChange={(e) => setUser({ ...user, role: e.target.value })}
            >
              <option value="STAFF">🍳 Personal (Permisos Granulares)</option>
              <option value="ADMIN">👑 Administrador (Control Total)</option>
            </select>
          </div>
        </div>

        {!isAdmin && (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: 12, marginTop: 16 }}>
            <div style={{ background: 'var(--bg-surface)', border: '1px solid rgba(56,189,248,0.4)', borderRadius: 12, padding: 12 }}>
              <div style={{ fontWeight: 800, fontSize: 13, color: 'var(--blue-text)', marginBottom: 8 }}>
                📱 Permisos en la App Android
              </div>
              <PermCheck label="Tomar Pedidos (POS)" checked={user.canUsePosApp} onChange={(v) => setUser({ ...user, canUsePosApp: v })} />
              <PermCheck label="Monitor de Cocina (KDS)" checked={user.canUseKitchenApp} onChange={(v) => setUser({ ...user, canUseKitchenApp: v })} />
              <PermCheck label="Cobrar Cuentas y Facturar" checked={user.canUseBillingApp} onChange={(v) => setUser({ ...user, canUseBillingApp: v })} />
              <PermCheck label="Inventario e Insumos" checked={user.canUseInventoryApp} onChange={(v) => setUser({ ...user, canUseInventoryApp: v })} />
              <PermCheck label="Cierres de Caja" checked={user.canUseClosuresApp} onChange={(v) => setUser({ ...user, canUseClosuresApp: v })} />
              <PermCheck label="Editar Menú y Platos" checked={user.canUseMenuApp} onChange={(v) => setUser({ ...user, canUseMenuApp: v })} />
              <PermCheck label="Ajustes del Sistema" checked={user.canUseSettingsApp} onChange={(v) => setUser({ ...user, canUseSettingsApp: v })} />
            </div>

            <div style={{ background: 'var(--bg-surface)', border: '1px solid rgba(34,197,94,0.45)', borderRadius: 12, padding: 12 }}>
              <div style={{ fontWeight: 800, fontSize: 13, color: 'var(--green-text)', marginBottom: 8 }}>
                💻 Permisos en la PC / Web
              </div>
              <PermCheck label="Permitir Acceso a PC / Web" checked={user.canAccessPc} onChange={(v) => setUser({ ...user, canAccessPc: v })} />
              {user.canAccessPc && (
                <div style={{ paddingLeft: 12, borderLeft: '2px solid var(--border-dark)', marginTop: 6 }}>
                  <PermCheck label="Tomar Pedidos en PC" checked={user.canUsePosPc} onChange={(v) => setUser({ ...user, canUsePosPc: v })} />
                  <PermCheck label="Monitor de Cocina en PC" checked={user.canUseKitchenPc} onChange={(v) => setUser({ ...user, canUseKitchenPc: v })} />
                  <PermCheck label="Cobros y Cuentas en PC" checked={user.canUseBillingPc} onChange={(v) => setUser({ ...user, canUseBillingPc: v })} />
                  <PermCheck label="Inventario en PC" checked={user.canUseInventoryPc} onChange={(v) => setUser({ ...user, canUseInventoryPc: v })} />
                  <PermCheck label="Cierres y Finanzas en PC" checked={user.canUseReportsPc} onChange={(v) => setUser({ ...user, canUseReportsPc: v })} />
                </div>
              )}
            </div>
          </div>
        )}

        <div style={{ background: 'var(--bg-surface)', border: '1px solid rgba(251,191,36,0.55)', borderRadius: 12, padding: 12, marginTop: 12 }}>
          <PermCheck
            label="🔊 Activar sonido de alarma en mensajes urgentes (solo Admin puede cambiarlo)"
            checked={user.alarmSoundEnabled !== false}
            onChange={(v) => setUser({ ...user, alarmSoundEnabled: v })}
          />
        </div>

        {error && <div style={{ color: 'var(--red-text)', fontSize: 12.5, marginTop: 10 }}>{error}</div>}

        <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end', marginTop: 16 }}>
          <button type="button" className="btn btn-outline" onClick={onClose}>
            Cancelar
          </button>
          <button type="submit" className="btn btn-primary" disabled={saving}>
            <Save size={16} /> {saving ? 'Guardando...' : 'Guardar Usuario'}
          </button>
        </div>
      </form>
    </div>
  );
};

const PermCheck: React.FC<{ label: string; checked: boolean; onChange: (v: boolean) => void }> = ({
  label,
  checked,
  onChange
}) => (
  <label style={{ display: 'flex', alignItems: 'center', gap: 8, padding: '5px 0', cursor: 'pointer', fontSize: 13 }}>
    <input type="checkbox" checked={checked} onChange={(e) => onChange(e.target.checked)} />
    <span>{label}</span>
  </label>
);

const AdminCredsModal: React.FC<{
  adminUser: SystemUserDoc;
  onClose: () => void;
  onSave: (u: SystemUserDoc) => Promise<void>;
}> = ({ adminUser, onClose, onSave }) => {
  const [username, setUsername] = useState(adminUser.username);
  const [password, setPassword] = useState(adminUser.password);
  const [saving, setSaving] = useState(false);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!username.trim() || !password.trim()) return;
    setSaving(true);
    try {
      await onSave({
        ...adminUser,
        id: username.trim().toLowerCase(),
        username: username.trim().toLowerCase(),
        password: password.trim(),
        role: 'ADMIN'
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <form className="modal-panel" onClick={(e) => e.stopPropagation()} onSubmit={handleSave}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 style={{ margin: 0, fontSize: 17, fontWeight: 900 }}>Cambiar Credenciales Administrador</h3>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} />
          </button>
        </div>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div>
            <label className="label">Usuario Admin</label>
            <input className="input" value={username} onChange={(e) => setUsername(e.target.value.toLowerCase())} />
          </div>
          <div>
            <label className="label">Nueva Clave Admin</label>
            <input className="input" value={password} onChange={(e) => setPassword(e.target.value)} />
          </div>
        </div>
        <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end', marginTop: 16 }}>
          <button type="button" className="btn btn-outline" onClick={onClose}>
            Cancelar
          </button>
          <button type="submit" className="btn btn-primary" disabled={saving}>
            {saving ? 'Guardando...' : 'Actualizar Admin'}
          </button>
        </div>
      </form>
    </div>
  );
};
