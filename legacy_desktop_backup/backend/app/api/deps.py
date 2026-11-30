from collections.abc import Generator
from fastapi import Depends
from sqlalchemy.orm import Session
from app.db.session import get_db
from app.core.security import verify_session_token

def get_current_session(
    token: str = Depends(verify_session_token),
    db: Session = Depends(get_db),
) -> Session:
    """
    Combined dependency ensuring request is authorized with valid X-IMS-Token
    and providing an isolated SQLAlchemy database session.
    """
    return db
