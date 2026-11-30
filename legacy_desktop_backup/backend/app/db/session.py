import logging
from collections.abc import Generator
from sqlalchemy import create_engine, event, text
from sqlalchemy.engine import Engine
from sqlalchemy.orm import sessionmaker, Session
from app.core.config import settings
from app.db.base import Base

logger = logging.getLogger("ims.db")

# Create SQLite Engine
engine = create_engine(
    settings.DATABASE_URL,
    connect_args={"check_same_thread": False},
    pool_pre_ping=True,
    echo=False
)

# Enforce SQLite foreign keys, WAL mode, and busy timeout on every connection
@event.listens_for(Engine, "connect")
def set_sqlite_pragma(dbapi_connection, connection_record):
    cursor = dbapi_connection.cursor()
    cursor.execute("PRAGMA foreign_keys = ON;")
    cursor.execute("PRAGMA journal_mode = WAL;")
    cursor.execute("PRAGMA busy_timeout = 5000;")
    cursor.execute("PRAGMA synchronous = NORMAL;")
    cursor.close()

# Session factory
SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)

def get_db() -> Generator[Session, None, None]:
    """
    FastAPI dependency that yields an isolated database session per request
    and guarantees proper closure.
    """
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()

def init_db() -> None:
    """
    Initializes database schema and verifies connectivity and PRAGMA configuration.
    """
    logger.info("Initializing database at: %s", settings.DATABASE_PATH)
    # Import all models to ensure they are registered with Base.metadata
    from app.models import (
        category, item, stock_movement, customer,
        ledger_transaction, bill, bill_item, bill_payment,
        ai_import_job, ai_staged_transaction, setting, audit_log
    )
    
    # Create all tables if not already present
    Base.metadata.create_all(bind=engine)
    
    # Perform pre-flight connection and PRAGMA verification
    with engine.connect() as conn:
        fk_status = conn.execute(text("PRAGMA foreign_keys;")).scalar()
        journal_mode = conn.execute(text("PRAGMA journal_mode;")).scalar()
        logger.info("Database initialized. Foreign Keys: %s, Journal Mode: %s", fk_status, journal_mode)
