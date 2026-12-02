import React, { useEffect, useRef, useState } from 'react';
import { Eraser, Monitor, Printer, RotateCcw, Sparkles, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { generateSpecialSheetHtml, printThermalHtml } from '../utils/thermalPrinter';

interface SpecialPrintModalProps {
  initialCustomerName?: string;
  onClose: () => void;
}

const STAMPS = [
  { id: 'NONE', label: 'Sin Sello' },
  { id: 'HEART', label: '❤️ Corazón' },
  { id: 'CAKE', label: '🎂 Cumpleaños' },
  { id: 'STAR', label: '⭐ Estrella' },
  { id: 'CROWN', label: '👑 Corona' },
  { id: 'FIRE', label: '🔥 Fuego' }
];

const OCCASIONS = [
  'FELIZ CUMPLEAÑOS',
  'DEDICATORIA ESPECIAL',
  'ANIVERSARIO',
  'AGRADECIMIENTO',
  '¡BIENVENIDO!'
];

export const SpecialPrintModal: React.FC<SpecialPrintModalProps> = ({
  initialCustomerName = '',
  onClose
}) => {
  const { config, paperWidth, openTicketModal, sendPrintJobToPc, showToast } = useApp();
  const [customerName, setCustomerName] = useState(
    initialCustomerName && initialCustomerName.toLowerCase() !== 'cliente' ? initialCustomerName : ''
  );
  const [occasionTitle, setOccasionTitle] = useState('DEDICATORIA ESPECIAL');
  const [message, setMessage] = useState('');
  const [stampId, setStampId] = useState('HEART');

  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const isDrawingRef = useRef(false);
  const historyRef = useRef<ImageData[]>([]);
  const [hasDrawing, setHasDrawing] = useState(false);

  const resetCanvas = () => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    historyRef.current = [];
    setHasDrawing(false);
  };

  useEffect(() => {
    resetCanvas();
  }, []);

  const getCoords = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current!;
    const rect = canvas.getBoundingClientRect();
    return {
      x: ((e.clientX - rect.left) / rect.width) * canvas.width,
      y: ((e.clientY - rect.top) / rect.height) * canvas.height
    };
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    canvas.setPointerCapture(e.pointerId);
    historyRef.current.push(ctx.getImageData(0, 0, canvas.width, canvas.height));
    if (historyRef.current.length > 25) historyRef.current.shift();

    const { x, y } = getCoords(e);
    ctx.strokeStyle = '#000000';
    ctx.lineWidth = 4;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.beginPath();
    ctx.moveTo(x, y);
    isDrawingRef.current = true;
    setHasDrawing(true);
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (!isDrawingRef.current) return;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    const { x, y } = getCoords(e);
    ctx.lineTo(x, y);
    ctx.stroke();
  };

  const handlePointerUp = () => {
    isDrawingRef.current = false;
  };

  const handleUndo = () => {
    const canvas = canvasRef.current;
    if (!canvas || historyRef.current.length === 0) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    const prev = historyRef.current.pop()!;
    ctx.putImageData(prev, 0, 0);
    setHasDrawing(historyRef.current.length > 0);
  };

  const buildSpecialHtml = () => {
    const canvas = canvasRef.current;
    const drawingDataUrl = hasDrawing && canvas ? canvas.toDataURL('image/png') : undefined;
    return generateSpecialSheetHtml({
      businessName: config.businessName || 'LA PARRILLA 200',
      customerName,
      occasionTitle,
      message,
      drawingDataUrl,
      stampId,
      paperWidth
    });
  };

  const handlePrint = () => {
    const html = buildSpecialHtml();
    printThermalHtml(html);
    openTicketModal(`Hoja Especial (${paperWidth}mm)`, html);
    showToast('🖨️ Hoja especial enviada a la impresora registrada');
    onClose();
  };

  const handleSendToPc = async () => {
    const html = buildSpecialHtml();
    await sendPrintJobToPc({
      jobType: 'SPECIAL_SHEET',
      title: `Hoja Especial (${paperWidth}mm)`,
      html,
      paperWidth,
      customerName: customerName.trim() || 'Cliente',
      tableOrDestination: occasionTitle.trim() || 'Dedicatoria',
      itemsSummary: message.trim() || 'Hoja Especial con dibujo/sello'
    });
    onClose();
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-panel modal-panel-xl" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <Sparkles size={20} color="#c084fc" />
            <h3 style={{ margin: 0, fontSize: 18 }}>Hoja Especial con Mensaje y Dibujo</h3>
          </div>
          <button type="button" className="btn btn-surface btn-sm" onClick={onClose}>
            <X size={16} /> Cerrar
          </button>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10, marginBottom: 10 }}>
          <div>
            <label className="label">Para (Nombre del Cliente)</label>
            <input
              className="input"
              placeholder="Ej. María Fernanda"
              value={customerName}
              onChange={(e) => setCustomerName(e.target.value)}
            />
          </div>
          <div>
            <label className="label">Motivo / Encabezado</label>
            <input
              className="input"
              placeholder="Ej. FELIZ CUMPLEAÑOS"
              value={occasionTitle}
              onChange={(e) => setOccasionTitle(e.target.value)}
            />
          </div>
        </div>

        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginBottom: 10 }}>
          {OCCASIONS.map((occ) => (
            <button
              key={occ}
              type="button"
              className={occasionTitle === occ ? 'chip active' : 'chip'}
              onClick={() => setOccasionTitle(occ)}
            >
              {occ}
            </button>
          ))}
        </div>

        <label className="label">Mensaje especial para el cliente</label>
        <textarea
          className="textarea"
          rows={3}
          placeholder="Escribe aquí el mensaje, dedicatoria o nota especial..."
          value={message}
          onChange={(e) => setMessage(e.target.value)}
        />

        <div style={{ marginTop: 10 }}>
          <div className="label">Sello / Gráfica Térmica</div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
            {STAMPS.map((st) => (
              <button
                key={st.id}
                type="button"
                className={stampId === st.id ? 'chip active' : 'chip'}
                onClick={() => setStampId(st.id)}
              >
                {st.label}
              </button>
            ))}
          </div>
        </div>

        <div style={{ marginTop: 12 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
            <span className="label" style={{ margin: 0 }}>
              ✏️ Dibuja con el dedo o mouse (se imprime directo en el ticket):
            </span>
            <div style={{ display: 'flex', gap: 6 }}>
              <button type="button" className="btn btn-surface btn-sm" onClick={handleUndo}>
                <RotateCcw size={13} /> Deshacer
              </button>
              <button type="button" className="btn btn-danger-outline btn-sm" onClick={resetCanvas}>
                <Eraser size={13} /> Limpiar
              </button>
            </div>
          </div>
          <canvas
            ref={canvasRef}
            width={420}
            height={220}
            onPointerDown={handlePointerDown}
            onPointerMove={handlePointerMove}
            onPointerUp={handlePointerUp}
            onPointerCancel={handlePointerUp}
            style={{
              width: '100%',
              height: 200,
              background: '#ffffff',
              borderRadius: 10,
              border: '2px dashed #6b7280',
              touchAction: 'none',
              cursor: 'crosshair',
              display: 'block'
            }}
          />
        </div>

        <div style={{ display: 'flex', gap: 8, marginTop: 14, flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-primary"
            style={{ flex: '1 1 210px', minHeight: 48, fontSize: 14 }}
            disabled={!message.trim() && !hasDrawing && stampId === 'NONE'}
            onClick={handlePrint}
          >
            <Printer size={17} /> Imprimir Local ({paperWidth}mm)
          </button>
          <button
            type="button"
            className="btn btn-blue"
            style={{ flex: '1 1 200px', minHeight: 48, fontSize: 14 }}
            data-testid="special_print_send_pc_btn"
            disabled={!message.trim() && !hasDrawing && stampId === 'NONE'}
            onClick={() => void handleSendToPc()}
          >
            <Monitor size={17} /> Imprimir (vía PC / 15tu2)
          </button>
        </div>
      </div>
    </div>
  );
};
