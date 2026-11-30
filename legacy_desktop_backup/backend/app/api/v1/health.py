from datetime import datetime, timezone
from fastapi import APIRouter, Depends
from sqlalchemy import text
from sqlalchemy.orm import Session
from app.api.deps import get_db
from app.core.config import settings
from app.schemas.health import HealthResponse

router = APIRouter(tags=["health"])

@router.get("/health", response_model=HealthResponse)
def get_health_status(db: Session = Depends(get_db)) -> HealthResponse:
    """
    Diagnostic healthcheck verifying:
    - FastAPI application responsiveness
    - SQLite database connectivity
    - PRAGMA foreign_keys enforcement
    - WAL journal mode active
    - Storage paths
    """
    db_connected = False
    fk_enabled = False
    journal_mode = "unknown"
    
    try:
        fk_val = db.execute(text("PRAGMA foreign_keys;")).scalar()
        fk_enabled = bool(fk_val)
        jm_val = db.execute(text("PRAGMA journal_mode;")).scalar()
        journal_mode = str(jm_val)
        db_connected = True
    except Exception:
        db_connected = False

    return HealthResponse(
        status="healthy" if db_connected else "degraded",
        app_name=settings.APP_NAME,
        app_version=settings.APP_VERSION,
        timestamp=datetime.now(timezone.utc),
        database_connected=db_connected,
        database_path=str(settings.DATABASE_PATH),
        foreign_keys_enabled=fk_enabled,
        journal_mode=journal_mode,
        data_root=str(settings.DATA_ROOT),
        session_auth_enabled=bool(settings.SESSION_TOKEN),
    )
