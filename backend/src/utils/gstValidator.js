/**
 * Validation and parsing utilities for Indian GSTIN (Goods and Services Tax Identification Number),
 * PAN, and State Codes.
 * Parallels GstValidationUtils.kt on Android.
 */

// 15-character Indian GSTIN pattern
// 2-digit State Code + 10-char PAN + 1 entity code + 'Z' + 1 checksum char
export const GSTIN_REGEX = /^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$/;
export const PAN_REGEX = /^[A-Z]{5}[0-9]{4}[A-Z]{1}$/;

export const INDIAN_STATES = [
  { code: "01", name: "Jammu and Kashmir" },
  { code: "02", name: "Himachal Pradesh" },
  { code: "03", name: "Punjab" },
  { code: "04", name: "Chandigarh" },
  { code: "05", name: "Uttarakhand" },
  { code: "06", name: "Haryana" },
  { code: "07", name: "Delhi" },
  { code: "08", name: "Rajasthan" },
  { code: "09", name: "Uttar Pradesh" },
  { code: "10", name: "Bihar" },
  { code: "11", name: "Sikkim" },
  { code: "12", name: "Arunachal Pradesh" },
  { code: "13", name: "Nagaland" },
  { code: "14", name: "Manipur" },
  { code: "15", name: "Mizoram" },
  { code: "16", name: "Tripura" },
  { code: "17", name: "Meghalaya" },
  { code: "18", name: "Assam" },
  { code: "19", name: "West Bengal" },
  { code: "20", name: "Jharkhand" },
  { code: "21", name: "Odisha" },
  { code: "22", name: "Chhattisgarh" },
  { code: "23", name: "Madhya Pradesh" },
  { code: "24", name: "Gujarat" },
  { code: "26", name: "Dadra and Nagar Haveli and Daman and Diu" },
  { code: "27", name: "Maharashtra" },
  { code: "29", name: "Karnataka" },
  { code: "30", name: "Goa" },
  { code: "31", name: "Lakshadweep" },
  { code: "32", name: "Kerala" },
  { code: "33", name: "Tamil Nadu" },
  { code: "34", name: "Puducherry" },
  { code: "35", name: "Andaman and Nicobar Islands" },
  { code: "36", name: "Telangana" },
  { code: "37", name: "Andhra Pradesh" },
  { code: "38", name: "Ladakh" },
  { code: "97", name: "Other Territory" },
];

export function getStateByCode(code) {
  if (!code) return null;
  const clean = String(code).trim().padStart(2, "0");
  return INDIAN_STATES.find((s) => s.code === clean) || null;
}

export function validateGstin(gstin) {
  if (!gstin || typeof gstin !== "string") {
    return { isValid: false, error: "GSTIN is required" };
  }
  const clean = gstin.trim().toUpperCase();
  if (clean.length !== 15) {
    return { isValid: false, error: `GSTIN must be exactly 15 characters (currently ${clean.length})` };
  }
  if (!GSTIN_REGEX.test(clean)) {
    return { isValid: false, error: "Invalid 15-character GSTIN structure (Expected: 2-digit State + 10-char PAN + 1 Entity + 'Z' + Checksum)" };
  }

  const stateCode = clean.substring(0, 2);
  const state = getStateByCode(stateCode);
  const pan = clean.substring(2, 12);

  return {
    isValid: true,
    gstin: clean,
    stateCode,
    stateName: state ? state.name : "Unknown State",
    pan,
  };
}
