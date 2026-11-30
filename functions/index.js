/**
 * IMS Mobile — Secure Gemini Cloud Functions (2nd Generation)
 * 
 * Centralized server-side AI proxy for IMS Mobile.
 * Encapsulates the Google Gemini API key securely inside Google Cloud Secret Manager.
 * 
 * Invariants:
 * - Never prints, logs, or returns the secret GEMINI_API_KEY.
 * - Does not log sensitive customer financial statement text.
 * - Enforces request validation, payload size limits and structured responses.
 */

const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getAppCheck } = require("firebase-admin/app-check");
const { GoogleGenerativeAI } = require("@google/generative-ai");

// Initialize Firebase Admin if not already initialized
if (getApps().length === 0) {
  initializeApp();
}

// Bind to Google Cloud Secret Manager secret "GEMINI_API_KEY"
const geminiApiKey = defineSecret("GEMINI_API_KEY");

/**
 * Extraction prompt instruction for ledger & bank statement parsing
 */
const SYSTEM_PROMPT = `You are a precise industrial accounting parser.
Extract ledger/bank statement data from the provided text into valid JSON.
Requirements:
{
  "customer_name": "Name of customer, vendor, or account holder (or null if absent)",
  "opening_balance": 0.0,
  "closing_balance": 0.0,
  "transactions": [
    {
      "date": "dd/MM/yyyy or raw date string",
      "description": "Transaction particulars or description",
      "type": "DEBIT" or "CREDIT",
      "amount": 1250.00,
      "confidence": 0.95
    }
  ]
}

Accounting rules:
- "DEBIT" represents receivables, sales, or goods supplied to customer (+ balance increase).
- "CREDIT" represents payments made by customer or returns (- balance decrease).
- All amount values must be positive numbers in rupees.
- Respond ONLY with the clean JSON object without any Markdown formatting or code fences.`;

/**
 * 2nd Generation Cloud Function: extractStatement
 * Accepts extracted text, calls Gemini using server-side secret, returns structured JSON.
 */
exports.extractStatement = onRequest(
  {
    secrets: [geminiApiKey],
    cors: true,
    maxInstances: 10,
    timeoutSeconds: 60,
    memory: "256MiB",
    invoker: "public"
  },
  async (req, res) => {
    // 1. Verify HTTP method
    if (req.method !== "POST") {
      return res.status(405).json({
        success: false,
        error: "Method Not Allowed. Use HTTP POST."
      });
    }

    // 2. Validate Firebase App Check token
    const appCheckToken = req.header("X-Firebase-AppCheck");
    const enforceAppCheck = process.env.ENFORCE_APP_CHECK === "true";
    if (enforceAppCheck && !appCheckToken) {
      return res.status(401).json({
        success: false,
        error: "Unauthorized: Missing mandatory X-Firebase-AppCheck header."
      });
    }
    if (appCheckToken) {
      try {
        await getAppCheck().verifyToken(appCheckToken);
      } catch (appCheckErr) {
        return res.status(401).json({
          success: false,
          error: "Unauthorized: Invalid App Check token."
        });
      }
    }

    // 3. Validate request payload
    const body = req.body || {};
    const text = typeof body.text === "string" ? body.text.trim() : "";

    if (!text) {
      return res.status(400).json({
        success: false,
        error: "Missing required 'text' field in JSON request body."
      });
    }

    // Enforce 150KB maximum text length limit
    if (text.length > 150000) {
      return res.status(413).json({
        success: false,
        error: "Payload too large. Extracted text must not exceed 150,000 characters."
      });
    }

    // 4. Retrieve Gemini API key securely from Secret Manager
    const apiKey = geminiApiKey.value();
    if (!apiKey || apiKey.trim().length === 0) {
      return res.status(500).json({
        success: false,
        error: "GEMINI_API_KEY secret is not configured in Google Cloud Secret Manager."
      });
    }

    try {
      const genAI = new GoogleGenerativeAI(apiKey.trim());
      const model = genAI.getGenerativeModel({
        model: "gemini-1.5-flash",
        generationConfig: {
          responseMimeType: "application/json",
          temperature: 0.1
        }
      });

      const fullPrompt = `${SYSTEM_PROMPT}\n\nSTATEMENT TEXT:\n${text}`;
      const result = await model.generateContent(fullPrompt);
      const responseText = result.response.text();

      // Clean response (strip any accidental fences if present)
      let cleanJson = responseText.trim();
      if (cleanJson.startsWith("```json")) {
        cleanJson = cleanJson.substring(7);
      } else if (cleanJson.startsWith("```")) {
        cleanJson = cleanJson.substring(3);
      }
      if (cleanJson.endsWith("```")) {
        cleanJson = cleanJson.substring(0, cleanJson.length - 3);
      }
      cleanJson = cleanJson.trim();

      const parsedData = JSON.parse(cleanJson);

      return res.status(200).json({
        success: true,
        data: parsedData,
        model: "gemini-1.5-flash",
        timestamp: Date.now()
      });
    } catch (err) {
      // Do not log sensitive text
      console.error("Gemini server proxy processing error:", err.message);
      return res.status(500).json({
        success: false,
        error: "Server-side Gemini processing failed: " + err.message
      });
    }
  }
);

/**
 * 2nd Generation Cloud Function: healthCheck
 * Lightweight ping to verify backend availability and secret configuration without spending inference tokens.
 */
exports.healthCheck = onRequest(
  {
    secrets: [geminiApiKey],
    cors: true,
    maxInstances: 5,
    timeoutSeconds: 15,
    memory: "128MiB",
    invoker: "public"
  },
  async (req, res) => {
    const isSecretConfigured = !!(geminiApiKey.value() && geminiApiKey.value().trim().length > 0);

    return res.status(200).json({
      success: true,
      service: "IMS Secure Gemini Proxy (2nd Gen)",
      status: "connected",
      secretConfigured: isSecretConfigured,
      model: "gemini-1.5-flash",
      version: "2.0.0",
      timestamp: Date.now()
    });
  }
);
