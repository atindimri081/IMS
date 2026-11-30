/**
 * Deterministic GST Calculation Engine for IMS Backend.
 * Strictly uses integer paise for all monetary values.
 * Mirrors the Android app's GstCalculationEngine.kt with zero floating-point drift.
 */

export function calculateGstInvoice({
  items, // array of { itemId, itemName, hsnCode, quantityMilli, unitPricePaise, itemDiscountPaise, gstRatePercent }
  invoiceDiscountPaise = 0,
  supplierStateCode = "09",
  placeOfSupplyCode = "09",
  isNonGst = false,
}) {
  const cleanSupplierCode = String(supplierStateCode || "09").trim().padStart(2, "0");
  const cleanPosCode = String(placeOfSupplyCode || "09").trim().padStart(2, "0");
  const isInterState = isNonGst ? false : cleanSupplierCode !== cleanPosCode;

  // 1. Calculate Gross and Direct Taxable for each line
  const lineDrafts = items.map((item) => {
    const qtyMilli = parseInt(item.quantityMilli, 10);
    const unitPricePaise = parseInt(item.unitPricePaise, 10);
    const itemDiscPaise = parseInt(item.itemDiscountPaise || 0, 10);

    // Gross Paise = (quantityMilli * unitPricePaise) / 1000
    const grossPaise = Math.round((qtyMilli * unitPricePaise) / 1000);
    const directTaxable = Math.max(0, grossPaise - itemDiscPaise);

    return {
      itemId: item.itemId,
      itemName: item.itemName,
      hsnCode: item.hsnCode?.trim() || null,
      unit: item.unit || "PCS",
      quantityMilli: qtyMilli,
      unitPricePaise,
      grossPaise,
      itemDiscountPaise: itemDiscPaise,
      directTaxable,
      gstRatePercent: isNonGst ? 0 : parseFloat(item.gstRatePercent || 0),
    };
  });

  const totalGross = lineDrafts.reduce((sum, l) => sum + l.grossPaise, 0);
  const totalItemDiscounts = lineDrafts.reduce((sum, l) => sum + l.itemDiscountPaise, 0);
  const sumDirectTaxable = lineDrafts.reduce((sum, l) => sum + l.directTaxable, 0);

  // 2. Proportional Invoice-Level Discount Allocation (exact to the paise)
  const cleanInvoiceDiscount = Math.min(Math.max(0, parseInt(invoiceDiscountPaise || 0, 10)), sumDirectTaxable);
  const allocatedDiscounts = new Array(lineDrafts.length).fill(0);

  if (cleanInvoiceDiscount > 0 && sumDirectTaxable > 0) {
    let allocatedSoFar = 0;
    for (let i = 0; i < lineDrafts.length; i++) {
      if (i === lineDrafts.length - 1) {
        // Remainder paise allocated to the last item to ensure exact sum match
        allocatedDiscounts[i] = cleanInvoiceDiscount - allocatedSoFar;
      } else {
        const share = Math.round((cleanInvoiceDiscount * lineDrafts[i].directTaxable) / sumDirectTaxable);
        allocatedDiscounts[i] = share;
        allocatedSoFar += share;
      }
    }
  }

  // 3. Line Items Tax Computation
  const calculatedLines = lineDrafts.map((line, idx) => {
    const allocatedDisc = allocatedDiscounts[idx];
    const totalDisc = line.itemDiscountPaise + allocatedDisc;
    const taxable = Math.max(0, line.grossPaise - totalDisc);

    const taxAmount = isNonGst ? 0 : Math.round(taxable * (line.gstRatePercent / 100));

    let cgst = 0;
    let sgst = 0;
    let igst = 0;

    if (!isNonGst) {
      if (isInterState) {
        igst = taxAmount;
      } else {
        cgst = Math.floor(taxAmount / 2);
        sgst = taxAmount - cgst; // Eliminates odd-paise drift
      }
    }

    const lineTotal = taxable + taxAmount;

    return {
      itemId: line.itemId,
      itemName: line.itemName,
      hsnCode: line.hsnCode,
      unit: line.unit,
      quantityMilli: line.quantityMilli,
      unitPricePaise: line.unitPricePaise,
      grossAmountPaise: line.grossPaise,
      itemDiscountPaise: line.itemDiscountPaise,
      allocatedInvoiceDiscountPaise: allocatedDisc,
      totalDiscountPaise: totalDisc,
      taxableAmountPaise: taxable,
      gstRatePercent: line.gstRatePercent,
      cgstPaise: cgst,
      sgstPaise: sgst,
      igstPaise: igst,
      totalTaxPaise: taxAmount,
      lineTotalPaise: lineTotal,
    };
  });

  // 4. Summaries and Round-off
  const totalTaxable = calculatedLines.reduce((sum, l) => sum + l.taxableAmountPaise, 0);
  const totalCgst = calculatedLines.reduce((sum, l) => sum + l.cgstPaise, 0);
  const totalSgst = calculatedLines.reduce((sum, l) => sum + l.sgstPaise, 0);
  const totalIgst = calculatedLines.reduce((sum, l) => sum + l.igstPaise, 0);
  const totalTax = totalCgst + totalSgst + totalIgst;
  const unroundedTotal = totalTaxable + totalTax;

  // Round-off to nearest rupee (100 paise)
  const remainder = unroundedTotal % 100;
  let roundOff = 0;
  if (remainder >= 50) roundOff = 100 - remainder;
  else if (remainder > 0) roundOff = -remainder;

  const grandTotal = unroundedTotal + roundOff;

  // 5. HSN Summary breakdown
  const hsnMap = {};
  for (const l of calculatedLines) {
    const key = `${l.hsnCode || "8480"}_${l.gstRatePercent}`;
    if (!hsnMap[key]) {
      hsnMap[key] = {
        hsnCode: l.hsnCode || "8480",
        gstRatePercent: l.gstRatePercent,
        taxableAmountPaise: 0,
        cgstPaise: 0,
        sgstPaise: 0,
        igstPaise: 0,
        totalTaxPaise: 0,
      };
    }
    hsnMap[key].taxableAmountPaise += l.taxableAmountPaise;
    hsnMap[key].cgstPaise += l.cgstPaise;
    hsnMap[key].sgstPaise += l.sgstPaise;
    hsnMap[key].igstPaise += l.igstPaise;
    hsnMap[key].totalTaxPaise += l.totalTaxPaise;
  }

  return {
    isInterState,
    supplierStateCode: cleanSupplierCode,
    placeOfSupplyCode: cleanPosCode,
    lines: calculatedLines,
    subtotalPaise: totalGross,
    itemDiscountsPaise: totalItemDiscounts,
    invoiceDiscountPaise: cleanInvoiceDiscount,
    totalDiscountPaise: totalItemDiscounts + cleanInvoiceDiscount,
    totalTaxablePaise: totalTaxable,
    totalCgstPaise: totalCgst,
    totalSgstPaise: totalSgst,
    totalIgstPaise: totalIgst,
    totalTaxPaise: totalTax,
    unroundedTotalPaise: unroundedTotal,
    roundOffPaise: roundOff,
    grandTotalPaise: grandTotal,
    hsnSummaries: Object.values(hsnMap),
  };
}
