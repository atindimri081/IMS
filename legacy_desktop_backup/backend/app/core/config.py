import os
import secrets
from pathlib import Path
from pydantic_settings import BaseSettings

class Settings(BaseSettings):
    APP_NAME: str = "Local Inventory & Customer Ledger"
    APP_VERSION: str = "0.1.0"
    API_V1_PREFIX: str = "/api/v1"
    
    # Environment mode: development or production
    ENV: str = os.getenv("IMS_ENV", "development")
    
    # Base Data Directory: defaults to %APPDATA%/IMS on Windows
    # Can be overridden by IMS_DATA_DIR for development/testing
    @property
    def DATA_ROOT(self) -> Path:
        custom_dir = os.getenv("IMS_DATA_DIR")
        if custom_dir:
            path = Path(custom_dir)
        elif os.name == "nt" and "APPDATA" in os.environ:
            path = Path(os.environ["APPDATA"]) / "IMS"
        else:
            path = Path.home() / ".ims"
        path.mkdir(parents=True, exist_ok=True)
        return path

    @property
    def DB_DIR(self) -> Path:
        d = self.DATA_ROOT / "data"
        d.mkdir(parents=True, exist_ok=True)
        return d

    @property
    def UPLOADS_DIR(self) -> Path:
        d = self.DATA_ROOT / "uploads"
        d.mkdir(parents=True, exist_ok=True)
        return d

    @property
    def INVOICES_DIR(self) -> Path:
        d = self.DATA_ROOT / "invoices"
        d.mkdir(parents=True, exist_ok=True)
        return d

    @property
    def BACKUPS_DIR(self) -> Path:
        d = self.DATA_ROOT / "backups"
        d.mkdir(parents=True, exist_ok=True)
        return d

    @property
    def SAFETY_BACKUPS_DIR(self) -> Path:
        d = self.DATA_ROOT / "safety_backups"
        d.mkdir(parents=True, exist_ok=True)
        return d

    @property
    def LOGS_DIR(self) -> Path:
        d = self.DATA_ROOT / "logs"
        d.mkdir(parents=True, exist_ok=True)
        return d

    @property
    def DATABASE_PATH(self) -> Path:
        return self.DB_DIR / "ims.db"

    @property
    def DATABASE_URL(self) -> str:
        # SQLite URL with absolute path
        # Replace backslashes with forward slashes for SQLite URI on Windows
        clean_path = str(self.DATABASE_PATH).replace("\\", "/")
        return f"sqlite:///{clean_path}"

    # Ephemeral session token for local loopback authorization
    # Shared with Tauri frontend via %LOCALAPPDATA%/IMS/.session
    SESSION_TOKEN: str = os.getenv("IMS_SESSION_TOKEN", "")

    def get_or_create_session_token(self) -> str:
        if self.SESSION_TOKEN:
            return self.SESSION_TOKEN
        
        # Local session token location
        if os.name == "nt" and "LOCALAPPDATA" in os.environ:
            session_dir = Path(os.environ["LOCALAPPDATA"]) / "IMS"
        else:
            session_dir = Path.home() / ".ims"
        session_dir.mkdir(parents=True, exist_ok=True)
        
        token_file = session_dir / ".session"
        if token_file.exists():
            token = token_file.read_text(encoding="utf-8").strip()
            if token:
                self.SESSION_TOKEN = token
                return token
        
        token = secrets.token_hex(32)
        try:
            token_file.write_text(token, encoding="utf-8")
        except Exception:
            pass
        self.SESSION_TOKEN = token
        return token

settings = Settings()
# Initialize session token
settings.get_or_create_session_token()
