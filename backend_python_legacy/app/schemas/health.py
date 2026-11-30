from datetime import datetime
from pydantic import BaseModel, Field

class HealthResponse(BaseModel):
    status: str = Field(default="healthy", description="Overall health state")
    app_name: str
    app_version: str
    timestamp: datetime
    database_connected: bool
    database_path: str
    foreign_keys_enabled: bool
    journal_mode: str
    data_root: str
    session_auth_enabled: bool
