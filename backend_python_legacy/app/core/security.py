import hmac
import logging
from fastapi import Header, HTTPException, status
from app.core.config import settings

logger = logging.getLogger("ims.security")

def verify_session_token(x_ims_token: str | None = Header(None, alias="X-IMS-Token")) -> str:
    """
    Validates that incoming requests to the localhost API contain the matching
    session token issued by the backend on startup. Prevents other local applications
    from querying the IMS API.
    """
    expected_token = settings.SESSION_TOKEN
    
    # If no token is set in settings, allow in development but block in production
    if not expected_token:
        if settings.ENV == "production":
            logger.error("SESSION_TOKEN is required in production environment but not configured.")
            raise HTTPException(
                status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
                detail="Server configuration error: session token is mandatory in production.",
            )
        return "unrestricted"
        
    if not x_ims_token:
        # In development mode, allow if explicitly configured
        if settings.ENV == "development" and not settings.SESSION_TOKEN:
            return "dev-unrestricted"
        logger.warning("Rejected request lacking X-IMS-Token header")
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing or invalid session authorization token.",
            headers={"WWW-Authenticate": "Bearer"},
        )
    
    # Constant-time comparison to prevent timing attacks
    if not hmac.compare_digest(x_ims_token, expected_token):
        logger.warning("Rejected request with invalid X-IMS-Token")
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Session authorization token verification failed.",
            headers={"WWW-Authenticate": "Bearer"},
        )
        
    return x_ims_token
