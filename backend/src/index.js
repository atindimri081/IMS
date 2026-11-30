import express from "express";
import cors from "cors";
import morgan from "morgan";
import dotenv from "dotenv";
import path from "path";
import { fileURLToPath } from "url";
import { initDatabase } from "./db/init.js";
import { apiRouter } from "./routes/api.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
dotenv.config({ path: path.resolve(__dirname, "../.env") });

const app = express();
const port = parseInt(process.env.PORT || "5001", 10);

// Middleware
app.use(cors({
  origin: process.env.CORS_ORIGIN ? [process.env.CORS_ORIGIN, "http://localhost:5173", "http://127.0.0.1:5173"] : "*",
  credentials: true,
}));
app.use(express.json());
app.use(morgan("dev"));

// Mount API routes
app.use("/api", apiRouter);

// Root greeting
app.get("/", (req, res) => {
  res.json({
    app: "Industrial Mould Supplies (IMS) Admin API",
    version: "1.0.0",
    engine: "Node.js & Express with PostgreSQL",
    docs: "/api/health",
  });
});

// Centralized 404 handler
app.use((req, res) => {
  res.status(404).json({ success: false, error: `Route ${req.method} ${req.url} not found` });
});

// Centralized error handler
app.use((err, req, res, next) => {
  console.error("Unhandled API Error:", err);
  res.status(err.status || 500).json({
    success: false,
    error: err.message || "Internal Server Error",
    stack: process.env.NODE_ENV === "development" ? err.stack : undefined,
  });
});

// Initialize database and start HTTP server
async function startServer() {
  try {
    await initDatabase();
    app.listen(port, () => {
      console.log(`===============================================`);
      console.log(` IMS Express Backend is running on port ${port}`);
      console.log(` Connected to PostgreSQL: ${process.env.DB_NAME}`);
      console.log(` Health check: http://localhost:${port}/api/health`);
      console.log(`===============================================`);
    });
  } catch (err) {
    console.error("Fatal: failed to start IMS Express server:", err);
    process.exit(1);
  }
}

startServer();
