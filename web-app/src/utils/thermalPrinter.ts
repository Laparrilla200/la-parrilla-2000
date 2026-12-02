import {
  formatPaymentMethodLabel,
  parseClosureTableBreakdown,
  parseInternalConsumptionItems,
  parsePaymentSplits,
  type BusinessConfigDoc,
  type CartOrderItem,
  type ClosureDoc,
  type InternalConsumptionDoc,
  type OrderDoc,
  type PaperWidth
} from '../types/models';

function escapeHtml(text: string): string {
  return (text || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function formatDateTime(ts: number): string {
  const d = new Date(ts || Date.now());
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function getTicketCss(paperWidth: PaperWidth): string {
  const ticketWidthMm = paperWidth === 58 ? 48 : 72;
  const fontSize = paperWidth === 58 ? '12px' : '14px';
  return `
    @page {
      size: ${paperWidth}mm auto;
      margin: 0mm !important;
    }
    * {
      margin: 0;
      padding: 0;
      box-sizing: border-box;
      color: #000000 !important;
      text-shadow: none !important;
    }
    html, body {
      margin: 0 !important;
      padding: 0 !important;
      background: #ffffff !important;
      color: #000000 !important;
      font-family: 'Courier New', Courier, monospace;
      font-size: ${fontSize};
      line-height: 1.25;
      -webkit-print-color-adjust: exact !important;
      print-color-adjust: exact !important;
    }
    .ticket {
      width: ${ticketWidthMm}mm;
      max-width: ${ticketWidthMm}mm;
      margin: 0;
      padding: 0;
      background: #ffffff;
      color: #000000;
    }
    .center { text-align: center; }
    .bold { font-weight: 900; }
    .title { font-size: 1.25em; font-weight: 900; text-transform: uppercase; }
    .subtitle { font-size: 1.15em; font-weight: 900; }
    .row {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 4px;
      margin: 2px 0;
    }
    .dashed {
      border-top: 1px dashed #000000;
      margin: 5px 0;
    }
    .dashed-thick {
      border-top: 2px dashed #000000;
      margin: 6px 0;
    }
    table {
      width: 100%;
      border-collapse: collapse;
      margin: 4px 0;
    }
    th {
      border-top: 1px dashed #000000;
      border-bottom: 1px dashed #000000;
      padding: 3px 0;
      text-align: left;
      font-weight: 900;
    }
    td {
      padding: 3px 0;
      vertical-align: top;
    }
    .col-qty { width: 18%; font-weight: 900; text-align: left; }
    .col-prod { width: 55%; font-weight: 900; word-break: break-word; }
    .col-notes { width: 27%; text-align: right; font-weight: 900; white-space: nowrap; }
    .obs-box {
      border-top: 1px dashed #000000;
      border-bottom: 1px dashed #000000;
      padding: 4px 0;
      margin: 5px 0;
      font-weight: 900;
      text-transform: uppercase;
    }
    .mod-line {
      font-weight: 900;
      font-size: 0.95em;
      padding-left: 6px;
    }
    @media print {
      .no-print { display: none !important; }
      html, body {
        width: ${ticketWidthMm}mm !important;
        margin: 0 !important;
        padding: 0 !important;
      }
      .ticket {
        width: ${ticketWidthMm}mm !important;
        margin: 0 !important;
        padding: 0 !important;
      }
    }
  `;
}

export function generateKitchenTicketHtml(
  order: OrderDoc,
  items: CartOrderItem[],
  paperWidth: PaperWidth = 58
): string {
  const rowsHtml = items
    .map((item) => {
      const activeFlavors = (item.selectedFlavors || []).filter((f) => Number(f.count || 0) > 0);
      const unitSuffix = item.requiredFlavorUnits && activeFlavors.length > 0 ? ` (${item.requiredFlavorUnits} UDS)` : '';
      const flavorsHtml = activeFlavors.length > 0
        ? activeFlavors.map((fl) => `<div class="mod-line">• ${fl.count} ${escapeHtml(fl.name.toUpperCase())}</div>`).join('')
        : '';
      const mods = item.excludedIngredientNames?.length
        ? item.excludedIngredientNames.map((ex) => `<div class="mod-line">SIN ${escapeHtml(ex.toUpperCase())}</div>`).join('')
        : '';
      const note = item.specialInstructions
        ? `<div class="mod-line">NOTA: ${escapeHtml(item.specialInstructions.toUpperCase())}</div>`
        : '';
      return `
        <tr>
          <td class="col-qty">${item.quantity}x</td>
          <td class="col-prod">
            ${escapeHtml(item.dishName.toUpperCase() + unitSuffix)}
            ${flavorsHtml}
            ${mods}
            ${note}
          </td>
          <td class="col-notes">${flavorsHtml || mods || note ? 'MOD' : 'OK'}</td>
        </tr>
      `;
    })
    .join('');

  const specialAlerts = items
    .filter((i) => ((i.selectedFlavors || []).some((f) => Number(f.count || 0) > 0)) || (i.excludedIngredientNames?.length || 0) > 0 || Boolean(i.specialInstructions))
    .map((i) => {
      const parts: string[] = [];
      const activeFlavors = (i.selectedFlavors || []).filter((f) => Number(f.count || 0) > 0);
      if (activeFlavors.length > 0) {
        parts.push(activeFlavors.map((f) => `${f.count} ${f.name.toUpperCase()}`).join(' / '));
      }
      if (i.excludedIngredientNames?.length) {
        parts.push(...i.excludedIngredientNames.map((e) => `SIN ${e.toUpperCase()}`));
      }
      if (i.specialInstructions) parts.push(i.specialInstructions.toUpperCase());
      return `<div>• ${escapeHtml(i.dishName.toUpperCase())}: ${escapeHtml(parts.join(' | '))}</div>`;
    })
    .join('');

  const orderNum = String(order.orderNumber).padStart(4, '0');
  return `<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8" />
  <title>Comanda #${orderNum}</title>
  <style>${getTicketCss(paperWidth)}</style>
</head>
<body>
  <div class="ticket">
    <div class="center title">*** COMANDA COCINA ***</div>
    <div class="dashed-thick"></div>
    <div class="row subtitle"><span>ORDEN: #${orderNum}</span><span>${escapeHtml(order.tableOrDestination)}</span></div>
    <div class="row bold"><span>HORA: ${formatDateTime(order.timestamp)}</span></div>
    <div class="row bold"><span>CLIENTE: ${escapeHtml(order.customerName || 'Cliente')}</span></div>
    ${order.customerPhone ? `<div class="row bold"><span>TELF: ${escapeHtml(order.customerPhone)}</span></div>` : ''}
    <div class="dashed"></div>
    <table>
      <thead>
        <tr>
          <th class="col-qty">Cant</th>
          <th class="col-prod">Producto</th>
          <th class="col-notes">Notas</th>
        </tr>
      </thead>
      <tbody>${rowsHtml}</tbody>
    </table>
    ${
      specialAlerts || order.notes
        ? `<div class="obs-box">
            <div>*** OBSERVACIONES ESPECIALES ***</div>
            ${specialAlerts}
            ${order.notes ? `<div>GENERAL: ${escapeHtml(order.notes.toUpperCase())}</div>` : ''}
          </div>`
        : ''
    }
    <div class="dashed-thick"></div>
    <div class="center bold">LA PARRILLA 200 — COCINA</div>
  </div>
</body>
</html>`;
}

export function generateOrderReceiptHtml(
  order: OrderDoc,
  items: CartOrderItem[],
  config: BusinessConfigDoc,
  paperWidth: PaperWidth = 58
): string {
  const orderNum = String(order.orderNumber).padStart(4, '0');
  const tipUsd = Number(order.tipUsd || 0);
  const tipBs = Number(order.tipBs || 0);
  const grandTotalUsd = order.totalUsd + tipUsd;
  const grandTotalBs = order.totalBs + tipBs;
  const splits = parsePaymentSplits(order.paymentSplitsJson);
  const transferBs = Number(order.amountTransferBs || 0);
  const otherAmt = Number(order.amountOtherCurrency || 0);
  const otherCode = (order.otherCurrencyCode || order.paymentCurrency || 'DIVISA').toUpperCase();

  const tipLabel = order.noTip
    ? 'No dejó propina'
    : tipUsd > 0
      ? `$${tipUsd.toFixed(2)}${order.tipPercent ? ` (${Number(order.tipPercent).toFixed(0)}%)` : ''}`
      : '$0.00';

  const rowsHtml = items
    .map((item) => {
      const total = (item.priceUsd * item.quantity).toFixed(2);
      const activeFlavors = (item.selectedFlavors || []).filter((f) => Number(f.count || 0) > 0);
      const unitSuffix = item.requiredFlavorUnits && activeFlavors.length > 0 ? ` (${item.requiredFlavorUnits} uds)` : '';
      const flavorsHtml = activeFlavors.length > 0
        ? activeFlavors.map((fl) => `<div class="mod-line">• ${fl.count} ${escapeHtml(fl.name.toUpperCase())}</div>`).join('')
        : '';
      const mods = item.excludedIngredientNames?.length
        ? item.excludedIngredientNames.map((ex) => `<div class="mod-line">SIN ${escapeHtml(ex.toUpperCase())}</div>`).join('')
        : '';
      const note = item.specialInstructions
        ? `<div class="mod-line">* ${escapeHtml(item.specialInstructions)}</div>`
        : '';
      return `
        <tr>
          <td class="col-qty">${item.quantity}x</td>
          <td class="col-prod">${escapeHtml(item.dishName + unitSuffix)}${flavorsHtml}${mods}${note}</td>
          <td class="col-notes">$${total}</td>
        </tr>
      `;
    })
    .join('');

  const splitsHtml = splits.length > 0
    ? splits
        .map((s) => `<div class="row bold"><span>• ${escapeHtml(formatPaymentMethodLabel(s.method, s.currency))}:</span><span>${Number(s.amount).toFixed(2)} ${escapeHtml(s.currency)}</span></div>`)
        .join('')
    : '';

  return `<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8" />
  <title>Ticket #${orderNum}</title>
  <style>${getTicketCss(paperWidth)}</style>
</head>
<body>
  <div class="ticket">
    <div class="center title">${escapeHtml(config.businessName || 'LA PARRILLA 200')}</div>
    ${config.rif ? `<div class="center bold">RIF: ${escapeHtml(config.rif)}</div>` : ''}
    ${config.phone ? `<div class="center bold">TELF: ${escapeHtml(config.phone)}</div>` : ''}
    ${config.address ? `<div class="center bold">${escapeHtml(config.address)}</div>` : ''}
    <div class="dashed-thick"></div>
    <div class="row bold"><span>TICKET: #${orderNum}</span><span>${escapeHtml(order.tableOrDestination)}</span></div>
    <div class="row bold"><span>CLIENTE: ${escapeHtml(order.customerName || 'Cliente')}</span></div>
    ${order.customerPhone ? `<div class="row bold"><span>TELF: ${escapeHtml(order.customerPhone)}</span></div>` : ''}
    <div class="row bold"><span>FECHA: ${formatDateTime(order.timestamp)}</span></div>
    ${order.createdBy ? `<div class="row bold"><span>ATENDIO: ${escapeHtml(order.createdBy)}</span></div>` : ''}
    <table>
      <thead>
        <tr>
          <th class="col-qty">Cant</th>
          <th class="col-prod">Producto</th>
          <th class="col-notes">Total</th>
        </tr>
      </thead>
      <tbody>${rowsHtml}</tbody>
    </table>
    <div class="dashed"></div>
    <div class="row bold"><span>CONSUMO NETO ($):</span><span>$${order.totalUsd.toFixed(2)}</span></div>
    <div class="row bold"><span>PROPINA:</span><span>${escapeHtml(tipLabel)}</span></div>
    <div class="row subtitle"><span>TOTAL COBRADO ($):</span><span>$${grandTotalUsd.toFixed(2)}</span></div>
    <div class="row bold"><span>TASA:</span><span>${order.exchangeRate.toFixed(2)} Bs/$</span></div>
    <div class="row subtitle"><span>TOTAL COBRADO (Bs):</span><span>${grandTotalBs.toFixed(2)} Bs</span></div>
    <div class="dashed"></div>
    <div class="center bold">DETALLE DE PAGO</div>
    <div class="row bold"><span>METODO:</span><span>${escapeHtml(formatPaymentMethodLabel(order.paymentMethod, order.paymentCurrency))}</span></div>
    ${order.paymentCurrency ? `<div class="row bold"><span>MONEDA:</span><span>${escapeHtml(order.paymentCurrency)}</span></div>` : ''}
    ${order.amountUsdPaid > 0 ? `<div class="row bold"><span>USD EFECTIVO:</span><span>$${order.amountUsdPaid.toFixed(2)}</span></div>` : ''}
    ${order.amountPagoMovilBs > 0 ? `<div class="row bold"><span>PAGO MOVIL:</span><span>${order.amountPagoMovilBs.toFixed(2)} Bs</span></div>` : ''}
    ${order.amountPuntoVentaBs > 0 ? `<div class="row bold"><span>PUNTO VENTA:</span><span>${order.amountPuntoVentaBs.toFixed(2)} Bs</span></div>` : ''}
    ${transferBs > 0 ? `<div class="row bold"><span>TRANSFERENCIA:</span><span>${transferBs.toFixed(2)} Bs</span></div>` : ''}
    ${otherAmt > 0 ? `<div class="row bold"><span>${escapeHtml(otherCode)}:</span><span>${otherAmt.toFixed(2)} ${escapeHtml(otherCode)}</span></div>` : ''}
    ${splitsHtml}
    ${order.referenceCode ? `<div class="row bold"><span>REF / LOTE:</span><span>${escapeHtml(order.referenceCode)}</span></div>` : ''}
    <div class="row bold"><span>ESTADO:</span><span>${order.isPaid ? 'PAGADO - CONFORME' : 'POR COBRAR'}</span></div>
    <div class="dashed-thick"></div>
    <div class="center bold">${escapeHtml(config.ticketFooter || '¡Gracias por su compra!').replace(/\n/g, '<br/>')}</div>
    <div class="center bold">*** SAT 15T2U (${paperWidth}MM) ***</div>
  </div>
</body>
</html>`;
}

export function generateClosureReceiptHtml(
  closure: ClosureDoc,
  config: BusinessConfigDoc,
  paperWidth: PaperWidth = 58
): string {
  const num = String(closure.closureNumber).padStart(4, '0');
  const totalTipsUsd = Number(closure.totalTipsUsd || 0);
  const totalTipsBs = Number(closure.totalTipsBs || 0);
  const netSalesUsd = closure.netSalesUsd ?? Math.max(0, closure.totalSalesUsd - totalTipsUsd);
  const netSalesBs = closure.netSalesBs ?? Math.max(0, closure.totalSalesBs - totalTipsBs);
  const transferBs = Number(closure.totalTransferBs || 0);
  const digitalBs = closure.totalPagoMovilBs + closure.totalPuntoVentaBs + transferBs;
  const tables = parseClosureTableBreakdown(closure.tableBreakdownJson);

  const tablesHtml = tables.length > 0
    ? `<div class="dashed"></div>
       <div class="center bold">DETALLE POR MESA (UNA POR UNA)</div>
       ${tables
         .map((t) => {
           const totalUsd = (t.totalPaidUsd || t.netUsd + (t.tipUsd || 0)).toFixed(2);
           const statusLbl = t.isPaid ? 'PAG' : 'PEND';
           return `<div class="row bold">
             <span>#${t.orderNumber} ${escapeHtml(t.tableOrDestination)} (${escapeHtml(t.customerName)})</span>
             <span>$${totalUsd} ${statusLbl}</span>
           </div>`;
         })
         .join('')}`
    : '';

  return `<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8" />
  <title>Cierre #${num}</title>
  <style>${getTicketCss(paperWidth)}</style>
</head>
<body>
  <div class="ticket">
    <div class="center title">${escapeHtml(config.businessName || 'LA PARRILLA 200')}</div>
    <div class="center subtitle">CIERRE ${escapeHtml(closure.closureType)} #${num}</div>
    <div class="dashed-thick"></div>
    <div class="row bold"><span>EMISION:</span><span>${formatDateTime(closure.timestamp)}</span></div>
    <div class="row bold"><span>DESDE:</span><span>${formatDateTime(closure.startDate)}</span></div>
    <div class="row bold"><span>HASTA:</span><span>${formatDateTime(closure.endDate)}</span></div>
    <div class="row bold"><span>FACTURAS EMITIDAS:</span><span>${closure.orderCount}</span></div>
    ${Number(closure.lastOrderNumber || 0) > 0 ? `<div class="row bold"><span>RANGO FACTURAS:</span><span>#${String(closure.firstOrderNumber || 1).padStart(4, '0')} - #${String(closure.lastOrderNumber).padStart(4, '0')}</span></div>` : ''}
    ${closure.closedBy ? `<div class="row bold"><span>RESPONSABLE:</span><span>${escapeHtml(closure.closedBy)}</span></div>` : ''}
    <div class="dashed"></div>
    <div class="center bold">DESGLOSE DE CAJA</div>
    <div class="row bold"><span>USD / DIVISA EFECT.:</span><span>$${closure.totalUsdCash.toFixed(2)}</span></div>
    <div class="row bold"><span>PAGO MOVIL:</span><span>${closure.totalPagoMovilBs.toFixed(2)} Bs</span></div>
    <div class="row bold"><span>PUNTO VENTA:</span><span>${closure.totalPuntoVentaBs.toFixed(2)} Bs</span></div>
    ${transferBs > 0 ? `<div class="row bold"><span>TRANSFERENCIA:</span><span>${transferBs.toFixed(2)} Bs</span></div>` : ''}
    ${closure.totalOtherCurrencySummary ? `<div class="row bold"><span>OTRAS DIVISAS:</span><span>${escapeHtml(closure.totalOtherCurrencySummary)}</span></div>` : ''}
    <div class="row bold"><span>TOTAL BS DIGITAL:</span><span>${digitalBs.toFixed(2)} Bs</span></div>
    <div class="dashed"></div>
    <div class="center bold">VENTAS Y PROPINAS (SEPARADAS)</div>
    <div class="row bold"><span>VENTAS NETAS USD:</span><span>$${netSalesUsd.toFixed(2)}</span></div>
    <div class="row bold"><span>VENTAS NETAS BS:</span><span>${netSalesBs.toFixed(2)} Bs</span></div>
    <div class="row bold"><span>PROPINAS USD:</span><span>$${totalTipsUsd.toFixed(2)}</span></div>
    <div class="row bold"><span>PROPINAS BS:</span><span>${totalTipsBs.toFixed(2)} Bs</span></div>
    ${tablesHtml}
    <div class="dashed"></div>
    <div class="row subtitle"><span>TOTAL COBRADO BS:</span><span>${closure.totalSalesBs.toFixed(2)} Bs</span></div>
    <div class="row subtitle"><span>TOTAL COBRADO USD:</span><span>$${closure.totalSalesUsd.toFixed(2)}</span></div>
    ${closure.notes ? `<div class="obs-box">OBS: ${escapeHtml(closure.notes)}</div>` : ''}
    <div class="dashed-thick"></div>
    <div class="center bold" style="margin-top: 18px;">__________________________<br/>FIRMA RESPONSABLE</div>
  </div>
</body>
</html>`;
}

function getSpecialStampSvg(stampId: string): string {
  switch (stampId) {
    case 'HEART':
      return `<svg width="64" height="58" viewBox="0 0 64 58" xmlns="http://www.w3.org/2000/svg"><path d="M32 52 C14 38 4 28 4 16 C4 8 10 2 18 2 C24 2 29 6 32 11 C35 6 40 2 46 2 C54 2 60 8 60 16 C60 28 50 38 32 52 Z" fill="none" stroke="#000" stroke-width="3.5"/></svg>`;
    case 'CAKE':
      return `<svg width="64" height="60" viewBox="0 0 64 60" xmlns="http://www.w3.org/2000/svg"><rect x="8" y="34" width="48" height="20" rx="3" fill="none" stroke="#000" stroke-width="3"/><rect x="14" y="20" width="36" height="14" rx="2" fill="none" stroke="#000" stroke-width="2.5"/><line x1="24" y1="10" x2="24" y2="20" stroke="#000" stroke-width="2.5"/><line x1="32" y1="8" x2="32" y2="20" stroke="#000" stroke-width="2.5"/><line x1="40" y1="10" x2="40" y2="20" stroke="#000" stroke-width="2.5"/><circle cx="24" cy="7" r="2.5" fill="#000"/><circle cx="32" cy="5" r="2.5" fill="#000"/><circle cx="40" cy="7" r="2.5" fill="#000"/></svg>`;
    case 'STAR':
      return `<svg width="64" height="60" viewBox="0 0 64 60" xmlns="http://www.w3.org/2000/svg"><polygon points="32,3 40,21 60,23 45,36 49,55 32,45 15,55 19,36 4,23 24,21" fill="none" stroke="#000" stroke-width="3"/></svg>`;
    case 'CROWN':
      return `<svg width="68" height="52" viewBox="0 0 68 52" xmlns="http://www.w3.org/2000/svg"><polygon points="6,42 10,14 24,26 34,8 44,26 58,14 62,42" fill="none" stroke="#000" stroke-width="3"/><line x1="6" y1="47" x2="62" y2="47" stroke="#000" stroke-width="3"/></svg>`;
    case 'FIRE':
      return `<svg width="56" height="60" viewBox="0 0 56 60" xmlns="http://www.w3.org/2000/svg"><path d="M28 4 C38 18 46 26 46 38 C46 48 38 56 28 56 C18 56 10 48 10 38 C10 29 16 21 21 16 C21 23 25 26 28 26 C26 18 27 10 28 4 Z" fill="none" stroke="#000" stroke-width="3"/></svg>`;
    default:
      return '';
  }
}

export function generateSpecialSheetHtml(params: {
  businessName: string;
  customerName: string;
  occasionTitle: string;
  message: string;
  drawingDataUrl?: string;
  stampId?: string;
  paperWidth?: PaperWidth;
}): string {
  const pw: PaperWidth = params.paperWidth || 58;
  const stampSvg = params.stampId ? getSpecialStampSvg(params.stampId) : '';
  return `<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8" />
  <title>Hoja Especial</title>
  <style>${getTicketCss(pw)}</style>
</head>
<body>
  <div class="ticket">
    <div class="center bold">================================</div>
    <div class="center title">${escapeHtml(params.businessName || 'LA PARRILLA 200')}</div>
    <div class="center subtitle">${escapeHtml(params.occasionTitle || 'DETALLE ESPECIAL')}</div>
    <div class="center bold">================================</div>
    ${stampSvg ? `<div class="center" style="margin: 8px 0;">${stampSvg}</div>` : ''}
    ${params.customerName.trim() ? `<div class="center subtitle" style="margin: 6px 0;">PARA: ${escapeHtml(params.customerName.trim().toUpperCase())}</div>` : ''}
    ${params.message.trim() ? `<div class="obs-box" style="text-align:center; padding: 8px 4px; font-size:1.05em;">${escapeHtml(params.message.trim()).replace(/\n/g, '<br/>')}</div>` : ''}
    ${
      params.drawingDataUrl
        ? `<div class="center" style="margin: 8px 0;">
             <img src="${params.drawingDataUrl}" alt="Dibujo personalizado" style="width:100%; max-width:100%; height:auto; border:1px dashed #000;" />
           </div>`
        : ''
    }
    <div class="dashed-thick"></div>
    <div class="center bold">${formatDateTime(Date.now())}</div>
    <div class="center bold">Con carino, ${escapeHtml(params.businessName || 'La Parrilla 200')}</div>
    <div style="height: 18px;"></div>
  </div>
</body>
</html>`;
}

export function generateInternalConsumptionHtml(
  entry: InternalConsumptionDoc,
  config: BusinessConfigDoc,
  paperWidth: PaperWidth
): string {
  const items = parseInternalConsumptionItems(entry.deductedItemsJson);
  const groupLabel =
    entry.consumerGroup === 'JEFES'
      ? 'JEFES / DUEÑOS'
      : entry.consumerGroup === 'FAMILIARES'
      ? 'FAMILIARES'
      : 'TRABAJADORES / PERSONAL';
  const rate = entry.exchangeRate || config.exchangeRateUsdToBs || 65;
  const totalUsd = Math.max(0, Number(entry.totalValueUsd || 0));
  const paidUsd = Math.min(totalUsd, Math.max(0, Number(entry.paidUsd || 0)));
  const remainingUsd = Math.max(0, Number((totalUsd - paidUsd).toFixed(2)));
  const isSettled = totalUsd <= 0.009 || remainingUsd <= 0.009;
  return `<!DOCTYPE html>
<html>
<head><meta charset="utf-8" /><style>${getTicketCss(paperWidth)}</style></head>
<body>
  <div class="ticket">
    <div class="center title">${escapeHtml(config.businessName || 'LA PARRILLA 200')}</div>
    <div class="center bold">CONTROL CONSUMO INTERNO</div>
    <div class="center bold">(NO SUMADO A VENTAS)</div>
    <div class="dashed-thick"></div>
    <div class="row"><span>Grupo:</span><span class="bold">${escapeHtml(groupLabel)}</span></div>
    <div class="row"><span>Persona:</span><span class="bold">${escapeHtml(entry.consumerName)}</span></div>
    <div class="row"><span>Fecha:</span><span>${formatDateTime(entry.timestamp)}</span></div>
    <div class="row"><span>Registró:</span><span>${escapeHtml(entry.recordedBy || '-')}</span></div>
    <div class="dashed"></div>
    <table>
      <thead>
        <tr>
          <th class="col-qty">Cant</th>
          <th class="col-prod">Detalle</th>
          <th class="col-notes">Valor</th>
        </tr>
      </thead>
      <tbody>
        ${items
          .map((it) => {
            const activeFlavors = (it.selectedFlavors || []).filter((f) => Number(f.count || 0) > 0);
            const unitSuffix = it.requiredFlavorUnits && activeFlavors.length > 0 ? ` (${it.requiredFlavorUnits} uds)` : '';
            const flavorsHtml = activeFlavors.length > 0
              ? activeFlavors.map((f) => `<div class="mod-line">• ${f.count} ${escapeHtml(f.name.toUpperCase())}</div>`).join('')
              : '';
            return `<tr>
              <td class="col-qty">${it.quantity} ${escapeHtml(it.unit)}</td>
              <td class="col-prod">${escapeHtml(it.name + unitSuffix)}${flavorsHtml}${
              it.excludedIngredientNames && it.excludedIngredientNames.length > 0
                ? `<div class="mod-line">SIN: ${escapeHtml(it.excludedIngredientNames.join(', '))}</div>`
                : ''
            }</td>
              <td class="col-notes">$${(it.totalValueUsd || 0).toFixed(2)}</td>
            </tr>`;
          })
          .join('')}
      </tbody>
    </table>
    <div class="dashed-thick"></div>
    <div class="row subtitle"><span>VALOR ESTIMADO $:</span><span>$${totalUsd.toFixed(2)}</span></div>
    <div class="row bold"><span>EQUIVALENTE Bs:</span><span>${(entry.totalValueBs || totalUsd * rate).toFixed(2)} Bs</span></div>
    ${
      totalUsd > 0
        ? `<div class="dashed"></div>
           <div class="row bold"><span>DESCONTADO / ABONADO:</span><span>$${paidUsd.toFixed(2)} (${(paidUsd * rate).toFixed(0)} Bs)</span></div>
           <div class="row subtitle"><span>FALTA POR PAGAR:</span><span>$${remainingUsd.toFixed(2)} (${(remainingUsd * rate).toFixed(0)} Bs)</span></div>
           <div class="row bold"><span>ESTADO:</span><span>${isSettled ? 'SALDADO' : 'PENDIENTE'}</span></div>`
        : ''
    }
    ${entry.notes ? `<div class="obs-box">Nota: ${escapeHtml(entry.notes)}</div>` : ''}
    <div style="height: 18px;"></div>
  </div>
</body>
</html>`;
}

export function printThermalHtml(html: string): void {
  const iframe = document.createElement('iframe');
  iframe.style.position = 'fixed';
  iframe.style.right = '0';
  iframe.style.bottom = '0';
  iframe.style.width = '0';
  iframe.style.height = '0';
  iframe.style.border = '0';
  document.body.appendChild(iframe);

  const doc = iframe.contentWindow?.document;
  if (!doc || !iframe.contentWindow) {
    document.body.removeChild(iframe);
    return;
  }
  doc.open();
  doc.write(html);
  doc.close();

  setTimeout(() => {
    try {
      iframe.contentWindow?.focus();
      iframe.contentWindow?.print();
    } finally {
      setTimeout(() => {
        if (document.body.contains(iframe)) {
          document.body.removeChild(iframe);
        }
      }, 1000);
    }
  }, 150);
}
