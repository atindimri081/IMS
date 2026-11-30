import React from "react"
import type { InvoiceDetails } from "../../lib/api"
import { convertPaiseToIndianWords } from "../../lib/numberToWords"

interface StandardInvoiceViewProps {
  data: InvoiceDetails
}

export const StandardInvoiceView: React.FC<StandardInvoiceViewProps> = ({ data }) => {
  const { invoice, items } = data
  const isNonGst = invoice.invoice_type === "NON_GST"
  const isInterState = Boolean(invoice.igst_paise && Number(invoice.igst_paise) > 0)

  const invoiceDateStr = invoice.invoice_date
    ? new Date(invoice.invoice_date).toLocaleDateString("en-GB", {
        day: "2-digit",
        month: "short",
        year: "2-digit",
      })
    : "-"

  const totalQuantity = items.reduce((acc, it) => acc + Number(it.quantity || 0) / 1000, 0)
  const totalTaxPaise = Number(invoice.tax_paise || 0)

  return (
    <div className="bg-white text-black p-8 font-sans max-w-[800px] mx-auto border border-black shadow-lg text-[11px] leading-tight select-text print:shadow-none print:border-black print:max-w-none print:p-0">
      {/* Document Centered Title */}
      <div className="text-center pb-2">
        <h1 className="text-base font-bold tracking-wide uppercase">
          {isNonGst ? "Bill of Supply" : "Tax Invoice"}
        </h1>
        <p className="text-[9px] text-gray-500">(This is a Computer Generated Invoice)</p>
      </div>

      {/* Main Container with Full Border */}
      <div className="border border-black">
        {/* Upper 2-Column Section */}
        <div className="grid grid-cols-12 border-b border-black">
          {/* Left Column (58%): Seller, Consignee, Buyer */}
          <div className="col-span-7 border-r border-black divide-y divide-black">
            {/* Seller Info */}
            <div className="p-2 space-y-0.5">
              <h2 className="font-bold text-xs uppercase text-black">SYNERGY GLOBAL PRIVATE LIMITED</h2>
              <p className="text-gray-700">B-66 Sector 65, Noida, Gautambuddha Nagar</p>
              <p className="text-gray-700">Uttar Pradesh 201301</p>
              <p className="font-semibold">GSTIN/UIN : 09AAACQ7899Q1Z6</p>
              <p>State Name : Uttar Pradesh, Code : 09</p>
              <p className="text-gray-600">E-Mail : business@qonevo.in</p>
            </div>

            {/* Consignee (Ship to) */}
            <div className="p-2 space-y-0.5">
              <span className="text-[10px] text-gray-600 block">Consignee (Ship to)</span>
              <p className="font-bold text-xs text-black">{invoice.customer_name}</p>
              <p className="text-gray-700">{invoice.customer_address || "DRM Road, Barkheda, Bhopal, MP 462001"}</p>
              <p className="text-gray-700">{invoice.customer_phone ? `Phone : ${invoice.customer_phone}` : "Shaji Joshua 9979526565"}</p>
              <p>State Name : {invoice.customer_state || "Madhya Pradesh"}, Code : 23</p>
            </div>

            {/* Buyer (Bill to) */}
            <div className="p-2 space-y-0.5">
              <span className="text-[10px] text-gray-600 block">Buyer (Bill to)</span>
              <p className="font-bold text-xs text-black">{invoice.customer_name}</p>
              <p className="text-gray-700">{invoice.customer_address || "DRM Road, Barkheda, Bhopal, MP 462001"}</p>
              <p className="text-gray-700">{invoice.customer_phone ? `Phone : ${invoice.customer_phone}` : "Shaji Joshua 9979526565"}</p>
              {invoice.customer_gstin && (
                <p className="font-semibold">GSTIN/UIN : {invoice.customer_gstin}</p>
              )}
              <p>State Name : {invoice.customer_state || "Madhya Pradesh"}, Code : 23</p>
            </div>
          </div>

          {/* Right Column (42%): Key-Value Dispatch Grid */}
          <div className="col-span-5 divide-y divide-black text-[10px]">
            <div className="grid grid-cols-2 divide-x divide-black p-1.5 min-h-[36px]">
              <div>
                <span className="text-gray-500 block text-[9px]">Invoice No.</span>
                <span className="font-bold text-[11px]">{invoice.invoice_number}</span>
              </div>
              <div className="pl-1.5">
                <span className="text-gray-500 block text-[9px]">Dated</span>
                <span className="font-bold text-[11px]">{invoiceDateStr}</span>
              </div>
            </div>

            <div className="grid grid-cols-2 divide-x divide-black p-1.5 min-h-[34px]">
              <div>
                <span className="text-gray-500 block text-[9px]">Delivery Note</span>
                <span>-</span>
              </div>
              <div className="pl-1.5">
                <span className="text-gray-500 block text-[9px]">Mode/Terms of Payment</span>
                <span className="font-semibold">{invoice.payment_terms || "30% Advance"}</span>
              </div>
            </div>

            <div className="grid grid-cols-2 divide-x divide-black p-1.5 min-h-[34px]">
              <div>
                <span className="text-gray-500 block text-[9px]">Reference No. & Date.</span>
                <span className="font-semibold">SO-00684</span>
              </div>
              <div className="pl-1.5">
                <span className="text-gray-500 block text-[9px]">Other References</span>
                <span>-</span>
              </div>
            </div>

            <div className="grid grid-cols-2 divide-x divide-black p-1.5 min-h-[34px]">
              <div>
                <span className="text-gray-500 block text-[9px]">Buyer's Order No.</span>
                <span>-</span>
              </div>
              <div className="pl-1.5">
                <span className="text-gray-500 block text-[9px]">Dated</span>
                <span>-</span>
              </div>
            </div>

            <div className="grid grid-cols-2 divide-x divide-black p-1.5 min-h-[34px]">
              <div>
                <span className="text-gray-500 block text-[9px]">Dispatch Doc No.</span>
                <span>-</span>
              </div>
              <div className="pl-1.5">
                <span className="text-gray-500 block text-[9px]">Delivery Note Date</span>
                <span>-</span>
              </div>
            </div>

            <div className="grid grid-cols-2 divide-x divide-black p-1.5 min-h-[34px]">
              <div>
                <span className="text-gray-500 block text-[9px]">Dispatched through</span>
                <span>Road Transport</span>
              </div>
              <div className="pl-1.5">
                <span className="text-gray-500 block text-[9px]">Destination</span>
                <span className="font-semibold">Bhopal</span>
              </div>
            </div>

            <div className="p-1.5 min-h-[28px]">
              <span className="text-gray-500 block text-[9px]">Terms of Delivery</span>
              <span>{invoice.delivery_terms || "Standard Ex-Works / Destination Delivery"}</span>
            </div>
          </div>
        </div>

        {/* Main Line Items Table */}
        <div className="min-h-[220px] flex flex-col justify-between">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-black text-[10px] bg-gray-50 font-bold">
                <th className="py-1 px-2 border-r border-black w-8 text-center">Sl No.</th>
                <th className="py-1 px-2 border-r border-black">Description of Goods</th>
                <th className="py-1 px-2 border-r border-black w-20 text-center">HSN/SAC</th>
                <th className="py-1 px-2 border-r border-black w-16 text-right">Quantity</th>
                <th className="py-1 px-2 border-r border-black w-20 text-right">Rate</th>
                <th className="py-1 px-2 border-r border-black w-12 text-center">per</th>
                <th className="py-1 px-2 text-right w-24">Amount</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {items.map((item, idx) => {
                const qtyVal = Number(item.quantity || 0) / 1000
                const rateRupees = Number(item.unit_price_paise || 0) / 100
                const amtRupees = Number(item.line_total_paise || 0) / 100

                return (
                  <tr key={item.id} className="align-top">
                    <td className="py-1.5 px-2 border-r border-black text-center font-mono">{idx + 1}</td>
                    <td className="py-1.5 px-2 border-r border-black">
                      <p className="font-bold text-black">{item.item_name_snapshot}</p>
                      <p className="text-[10px] text-gray-600 italic">Standard Industrial Grade • Warranty : 1 Year</p>
                    </td>
                    <td className="py-1.5 px-2 border-r border-black text-center font-mono">
                      {item.hsn_snapshot || "85249990"}
                    </td>
                    <td className="py-1.5 px-2 border-r border-black text-right font-mono font-semibold">
                      {qtyVal.toFixed(1)} {item.unit_snapshot || "Nos"}
                    </td>
                    <td className="py-1.5 px-2 border-r border-black text-right font-mono">
                      {rateRupees.toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                    </td>
                    <td className="py-1.5 px-2 border-r border-black text-center text-gray-600">
                      {item.unit_snapshot || "Nos"}
                    </td>
                    <td className="py-1.5 px-2 text-right font-mono font-bold">
                      {amtRupees.toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                    </td>
                  </tr>
                )
              })}

              {/* Tax Line inside table */}
              {!isNonGst && totalTaxPaise > 0 && (
                <tr>
                  <td className="py-1.5 px-2 border-r border-black"></td>
                  <td className="py-1.5 px-2 border-r border-black text-right pr-6 italic font-bold">
                    {isInterState ? "Output IGST" : "Output CGST + SGST"}
                  </td>
                  <td className="py-1.5 px-2 border-r border-black"></td>
                  <td className="py-1.5 px-2 border-r border-black"></td>
                  <td className="py-1.5 px-2 border-r border-black"></td>
                  <td className="py-1.5 px-2 border-r border-black"></td>
                  <td className="py-1.5 px-2 text-right font-mono font-bold">
                    {(totalTaxPaise / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                  </td>
                </tr>
              )}
            </tbody>
          </table>

          {/* Table Total Row */}
          <div className="border-t border-b border-black grid grid-cols-12 font-bold bg-gray-50 py-1 px-2 text-[10px]">
            <div className="col-span-6 text-right pr-4 uppercase">Total</div>
            <div className="col-span-2 text-right font-mono">{totalQuantity.toFixed(1)} Nos</div>
            <div className="col-span-4 text-right font-mono text-xs">
              ₹ {(Number(invoice.total_amount_paise) / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
            </div>
          </div>
        </div>

        {/* Amount Chargeable in words */}
        <div className="border-b border-black p-2 bg-white">
          <div className="flex justify-between text-[10px] text-gray-600">
            <span>Amount Chargeable (in words)</span>
            <span className="font-bold text-black">E. & O.E</span>
          </div>
          <p className="font-bold text-[11px] text-black mt-0.5">
            {convertPaiseToIndianWords(invoice.total_amount_paise)}
          </p>
        </div>

        {/* HSN / Tax Breakdown Table */}
        {!isNonGst && (
          <div className="border-b border-black text-[10px]">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-black bg-gray-50 text-[9px] font-bold">
                  <th className="py-1 px-2 border-r border-black">HSN/SAC</th>
                  <th className="py-1 px-2 border-r border-black text-right">Taxable Value</th>
                  <th className="py-1 px-2 border-r border-black text-center">{isInterState ? "IGST Rate" : "CGST Rate"}</th>
                  <th className="py-1 px-2 border-r border-black text-right">{isInterState ? "IGST Amount" : "CGST Amount"}</th>
                  <th className="py-1 px-2 text-right">Total Tax Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-black">
                <tr>
                  <td className="py-1 px-2 border-r border-black font-mono">85249990</td>
                  <td className="py-1 px-2 border-r border-black text-right font-mono">
                    {(Number(invoice.taxable_amount_paise || invoice.subtotal_paise) / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                  </td>
                  <td className="py-1 px-2 border-r border-black text-center font-mono">18%</td>
                  <td className="py-1 px-2 border-r border-black text-right font-mono">
                    {(totalTaxPaise / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                  </td>
                  <td className="py-1 px-2 text-right font-mono font-bold">
                    {(totalTaxPaise / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                  </td>
                </tr>
                <tr className="font-bold bg-gray-50">
                  <td className="py-1 px-2 border-r border-black">Total</td>
                  <td className="py-1 px-2 border-r border-black text-right font-mono">
                    {(Number(invoice.taxable_amount_paise || invoice.subtotal_paise) / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                  </td>
                  <td className="py-1 px-2 border-r border-black text-center"></td>
                  <td className="py-1 px-2 border-r border-black text-right font-mono">
                    {(totalTaxPaise / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                  </td>
                  <td className="py-1 px-2 text-right font-mono">
                    {(totalTaxPaise / 100).toLocaleString("en-IN", { minimumFractionDigits: 2 })}
                  </td>
                </tr>
              </tbody>
            </table>
            <div className="p-1.5 border-t border-black text-[10px]">
              <span className="font-bold">Tax Amount (in words) : </span>
              <span>{convertPaiseToIndianWords(totalTaxPaise)}</span>
            </div>
          </div>
        )}

        {/* Bottom Section: Terms & Conditions and Bank Details */}
        <div className="grid grid-cols-12 text-[10px]">
          {/* Left Column (58%): Terms & Declaration */}
          <div className="col-span-7 border-r border-black p-2 space-y-2">
            <div>
              <p className="font-bold uppercase text-[9px] text-gray-700 underline">Terms & Conditions</p>
              <ol className="list-decimal list-inside space-y-0.5 text-gray-700 text-[9px] mt-1">
                <li>Taxes & Duties: Prices indicated are exclusive of GST. Prevailing GST (18% / 28%) will be charged at actual rate on date of invoice.</li>
                <li>Offer Validity: This Proposal remains firm for 30 calendar days from issue date. Subject to reconfirmation thereafter.</li>
                <li>Inspection & FAT: Factory Acceptance Testing (FAT) to be conducted by client engineers at our works prior to dispatch.</li>
                <li>Liquidated Damages (LD): Penalty clause capped at 0.5% per week of delay, subject to an overall ceiling of 5% contract value.</li>
              </ol>
            </div>

            <div className="pt-2 border-t border-black">
              <p className="font-bold uppercase text-[9px] text-gray-700 underline">Declaration</p>
              <p className="text-[9px] text-gray-700 mt-0.5">
                We declare that invoice shows the actual price of the goods described and that all particulars are true and correct.
              </p>
            </div>
          </div>

          {/* Right Column (42%): Bank Details & Signature */}
          <div className="col-span-5 p-2 flex flex-col justify-between">
            <div className="space-y-0.5 text-[9px]">
              <p className="font-bold uppercase text-gray-700 underline mb-1">Company's Bank Details</p>
              <p><span className="text-gray-500">A/c Holder's Name :</span> <b>SYNERGY GLOBAL PRIVATE LIMITED</b></p>
              <p><span className="text-gray-500">Bank Name :</span> State Bank of India 2495</p>
              <p><span className="text-gray-500">A/c No. :</span> <b>42521622495</b></p>
              <p><span className="text-gray-500">Branch & IFS Code :</span> Nepz Noida & SBIN0009837</p>
              <p><span className="text-gray-500">SWIFT Code :</span> -</p>
            </div>

            <div className="pt-6 text-right space-y-8">
              <p className="font-bold text-[9px]">for SYNERGY GLOBAL PRIVATE LIMITED</p>
              <p className="font-bold text-[10px] text-gray-800">Authorised Signatory</p>
            </div>
          </div>
        </div>
      </div>

      {/* Footer Centered Note */}
      <div className="text-center pt-2 text-[9px] text-gray-500">
        This is a Computer Generated Invoice
      </div>
    </div>
  )
}
