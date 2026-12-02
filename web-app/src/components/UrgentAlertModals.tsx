import React, { useState } from 'react';
import { BellRing, CheckCircle2, Send, Volume2, VolumeX, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { isUserAdmin } from '../types/models';

export const UrgentAlarmBlockerModal: React.FC = () => {
  const { activeAlarmForMe, loggedUser, respondToUrgentAlert } = useApp();
  const [replyText, setReplyText] = useState('');
  const [sending, setSending] = useState(false);

  if (!activeAlarmForMe || !loggedUser) return null;
  const soundEnabled = loggedUser.alarmSoundEnabled !== false;

  const submitReply = async (textToSend?: string) => {
    const finalReply = (textToSend ?? replyText).trim();
    if (!finalReply || sending) return;
    setSending(true);
    try {
      await respondToUrgentAlert(activeAlarmForMe.id, finalReply);
      setReplyText('');
    } finally {
      setSending(false);
    }
  };

  return (
    <div
      className="modal-backdrop"
      style={{
        zIndex: 9999,
        background: 'rgba(120, 12, 12, 0.88)',
        backdropFilter: 'blur(6px)'
      }}
    >
      <div
        className="modal-panel"
        style={{
          border: '2px solid #ef4444',
          boxShadow: '0 0 40px rgba(239, 68, 68, 0.55)'
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 12 }}>
          <div
            style={{
              width: 44,
              height: 44,
              borderRadius: '50%',
              background: '#dc2626',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0
            }}
          >
            <BellRing size={22} color="#fff" />
          </div>
          <div>
            <div style={{ fontSize: 16, fontWeight: 900, color: 'var(--red-text)' }}>
              🚨 ALERTA URGENTE DE {activeAlarmForMe.senderName.toUpperCase()}
            </div>
            <div style={{ fontSize: 12, color: 'var(--amber-text)', fontWeight: 700 }}>
              {soundEnabled && activeAlarmForMe.isHighVolumeAlarm
                ? '🔊 Alarma continua activa — SOLO SE DETIENE AL RESPONDER'
                : '🔇 Mensaje obligatorio — Responde para continuar'}
            </div>
          </div>
        </div>

        <div
          style={{
            background: 'var(--urgent-card-bg)',
            border: '1px solid #b91c1c',
            borderRadius: 12,
            padding: 14,
            marginBottom: 14
          }}
        >
          <div style={{ fontWeight: 800, fontSize: 15, color: 'var(--text-white)', marginBottom: 4 }}>
            {activeAlarmForMe.title}
          </div>
          <div style={{ fontSize: 14, color: 'var(--text-soft)', whiteSpace: 'pre-wrap' }}>
            {activeAlarmForMe.message}
          </div>
        </div>

        <div className="label">Respuestas rápidas de confirmación:</div>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginBottom: 12 }}>
          {['✅ Entendido', '🔥 En camino', '👨‍🍳 Listo ahora'].map((preset) => (
            <button
              key={preset}
              type="button"
              className="chip"
              onClick={() => submitReply(preset)}
            >
              {preset}
            </button>
          ))}
        </div>

        <label className="label">Escribe tu respuesta para apagar la alarma:</label>
        <textarea
          className="textarea"
          rows={2}
          placeholder="Ej: Recibido, ya voy saliendo con el pedido..."
          value={replyText}
          onChange={(e) => setReplyText(e.target.value)}
        />

        <button
          type="button"
          className="btn btn-green"
          style={{ width: '100%', marginTop: 12, minHeight: 48, fontSize: 14 }}
          disabled={!replyText.trim() || sending}
          onClick={() => submitReply()}
        >
          <Send size={16} />
          {sending ? 'Enviando...' : 'Enviar Respuesta y Detener Alarma'}
        </button>
      </div>
    </div>
  );
};

export const UrgentMessagesModal: React.FC<{ onClose: () => void }> = ({ onClose }) => {
  const {
    loggedUser,
    systemUsers,
    urgentAlerts,
    sendUrgentAlert,
    respondToUrgentAlert,
    toggleUserAlarmSound
  } = useApp();

  const isMainAdmin = isUserAdmin(loggedUser);
  const [targetUsername, setTargetUsername] = useState('ALL');
  const [title, setTitle] = useState('Atención Inmediata');
  const [message, setMessage] = useState('');
  const [isHighVolumeAlarm, setIsHighVolumeAlarm] = useState(true);
  const [sending, setSending] = useState(false);
  const [inlineReplies, setInlineReplies] = useState<Record<string, string>>({});

  const handleSend = async () => {
    if (!message.trim() || sending) return;
    setSending(true);
    try {
      const targetUser = systemUsers.find((u) => u.username === targetUsername);
      const targetDisplayName =
        targetUsername === 'ALL'
          ? 'Todo el Personal'
          : targetUser?.displayName || targetUsername;
      await sendUrgentAlert({
        targetUsername,
        targetDisplayName,
        title,
        message,
        isHighVolumeAlarm
      });
      setMessage('');
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <BellRing size={20} color="#fbbf24" />
            <h3 style={{ margin: 0, fontSize: 18 }}>Mensajes Internos & Alarmas del Equipo</h3>
          </div>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} /> Cerrar
          </button>
        </div>

        {isMainAdmin && (
          <div
            style={{
              background: 'var(--bg-surface)',
              border: '1px solid #d32f2f',
              borderRadius: 12,
              padding: 14,
              marginBottom: 14
            }}
          >
            <div style={{ fontWeight: 800, fontSize: 14, color: 'var(--red-text)', marginBottom: 10 }}>
              🚨 Enviar Mensaje con Alarma Persistente (Solo se apaga al responder)
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10, marginBottom: 10 }}>
              <div>
                <label className="label">Destinatario</label>
                <select
                  className="select"
                  value={targetUsername}
                  onChange={(e) => setTargetUsername(e.target.value)}
                >
                  <option value="ALL">📢 Todos los Usuarios</option>
                  {systemUsers
                    .filter((u) => u.username.toLowerCase() !== loggedUser?.username.toLowerCase())
                    .map((u) => (
                      <option key={u.username} value={u.username}>
                        👤 {u.displayName} (@{u.username}) {u.alarmSoundEnabled === false ? '🔇' : '🔊'}
                      </option>
                    ))}
                </select>
              </div>
              <div>
                <label className="label">Título / Asunto</label>
                <input
                  className="input"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Ej. Pedido Urgente Mesa 4"
                />
              </div>
            </div>

            <label className="label">Mensaje</label>
            <textarea
              className="textarea"
              rows={2}
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder="Escribe la instrucción o alerta urgente..."
            />

            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                gap: 10,
                flexWrap: 'wrap',
                marginTop: 10
              }}
            >
              <label style={{ display: 'flex', alignItems: 'center', gap: 8, cursor: 'pointer', fontSize: 13 }}>
                <input
                  type="checkbox"
                  checked={isHighVolumeAlarm}
                  onChange={(e) => setIsHighVolumeAlarm(e.target.checked)}
                />
                <span>🔊 Activar alarma de alto volumen continua</span>
              </label>

              <button
                type="button"
                className="btn btn-primary"
                disabled={!message.trim() || sending}
                onClick={handleSend}
              >
                <Send size={15} />
                {sending ? 'Enviando...' : 'Enviar Alerta Ahora'}
              </button>
            </div>

            <div style={{ marginTop: 12, paddingTop: 10, borderTop: '1px dashed var(--border-dark)' }}>
              <div style={{ fontSize: 12, fontWeight: 700, color: 'var(--amber-text)', marginBottom: 6 }}>
                🔊 Control de Sonido de Alarma por Usuario (Solo Administrador Principal — el personal no puede desactivarlo):
              </div>
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
                {systemUsers.map((u) => {
                  const enabled = u.alarmSoundEnabled !== false;
                  return (
                    <button
                      key={u.username}
                      type="button"
                      className={enabled ? 'chip active' : 'chip'}
                      style={{
                        background: enabled ? '#166534' : 'var(--bg-variant)',
                        borderColor: enabled ? '#22c55e' : 'var(--border-dark)',
                        color: enabled ? '#ffffff' : 'var(--text-soft)'
                      }}
                      onClick={() => toggleUserAlarmSound(u.username, !enabled)}
                    >
                      {enabled ? <Volume2 size={14} /> : <VolumeX size={14} />}
                      <span>{u.displayName}: {enabled ? 'Sonido ON' : 'Silenciado'}</span>
                    </button>
                  );
                })}
              </div>
            </div>
          </div>
        )}

        <div style={{ fontWeight: 800, fontSize: 14, marginBottom: 8 }}>
          Historial de Mensajes ({urgentAlerts.length})
        </div>

        {urgentAlerts.length === 0 ? (
          <div style={{ color: 'var(--text-muted)', fontSize: 13, padding: 16, textAlign: 'center' }}>
            No hay mensajes registrados aún.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {urgentAlerts.map((al) => {
              const isActive = al.status === 'ACTIVE';
              const isForMe =
                loggedUser &&
                al.senderUsername.toLowerCase() !== loggedUser.username.toLowerCase() &&
                (al.targetUsername.toUpperCase() === 'ALL' ||
                  al.targetUsername.toLowerCase() === loggedUser.username.toLowerCase());
              const draft = inlineReplies[al.id] || '';
              return (
                <div
                  key={al.id}
                  style={{
                    background: isActive ? 'var(--urgent-card-bg)' : 'var(--bg-surface)',
                    border: `1px solid ${isActive ? '#ef4444' : '#2e7d32'}`,
                    borderRadius: 10,
                    padding: 12
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                    <div style={{ fontWeight: 800, fontSize: 13.5, color: 'var(--text-white)' }}>
                      {isActive ? '🚨 ' : '✅ '}
                      {al.title}
                    </div>
                    <span
                      className="badge-pill"
                      style={{
                        background: isActive ? '#dc2626' : '#16a34a',
                        color: '#fff'
                      }}
                    >
                      {isActive ? 'PENDIENTE' : 'RESPONDIDO'}
                    </span>
                  </div>
                  <div style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 2 }}>
                    De: <b style={{ color: 'var(--text-soft)' }}>{al.senderName}</b> → Para:{' '}
                    <b style={{ color: 'var(--blue-text)' }}>{al.targetDisplayName}</b>
                  </div>
                  <div style={{ fontSize: 13, color: 'var(--text-white)', marginTop: 6 }}>{al.message}</div>

                  {al.responseText && (
                    <div
                      style={{
                        marginTop: 6,
                        padding: '6px 10px',
                        borderRadius: 8,
                        background: 'rgba(34, 197, 94, 0.14)',
                        fontSize: 12.5,
                        color: 'var(--green-text)'
                      }}
                    >
                      <CheckCircle2 size={13} style={{ verticalAlign: 'middle', marginRight: 5 }} />
                      <b>{al.respondedByName || al.respondedByUsername}:</b> {al.responseText}
                    </div>
                  )}

                  {isActive && isForMe && (
                    <div style={{ display: 'flex', gap: 8, marginTop: 8 }}>
                      <input
                        className="input"
                        placeholder="Escribe respuesta rápida..."
                        value={draft}
                        onChange={(e) => setInlineReplies((p) => ({ ...p, [al.id]: e.target.value }))}
                      />
                      <button
                        type="button"
                        className="btn btn-green"
                        disabled={!draft.trim()}
                        onClick={async () => {
                          await respondToUrgentAlert(al.id, draft);
                          setInlineReplies((p) => ({ ...p, [al.id]: '' }));
                        }}
                      >
                        Responder
                      </button>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};
