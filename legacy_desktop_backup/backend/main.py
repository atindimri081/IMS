import uvicorn
import os
import sys

# Ensure backend directory is in python path
sys.path.insert(0, os.path.abspath(os.path.dirname(__file__)))

from app.core.config import settings

if __name__ == "__main__":
    port = int(os.getenv("IMS_PORT", "8000"))
    host = os.getenv("IMS_HOST", "127.0.0.1")
    print(f"Starting IMS Backend on {host}:{port}")
    uvicorn.run("app.main:app", host=host, port=port, reload=False)
