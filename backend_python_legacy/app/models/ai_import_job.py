from datetime import datetime
from sqlalchemy import String, Integer, BigInteger, Boolean, DateTime, Text, Index
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class AIImportJob(Base):
    """
    Tracks uploaded customer statements and extraction progress.
    """
    __tablename__ = "ai_import_jobs"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    original_filename: Mapped[str] = mapped_column(String(255), nullable=False)
    stored_file_path: Mapped[str] = mapped_column(String(500), nullable=False)
    file_sha256: Mapped[str] = mapped_column(String(64), nullable=False, index=True)
    extraction_mode: Mapped[str] = mapped_column(String(30), nullable=False)  # PYMUPDF_TEXT, OCR_FALLBACK, GEMINI_VISION
    status: Mapped[str] = mapped_column(String(30), default="PENDING", nullable=False, index=True)  # PENDING, PARSING, EXTRACTING, NEEDS_REVIEW, COMPLETED, FAILED
    
    # Statement reconciliation fields
    statement_opening_balance_cents: Mapped[int | None] = mapped_column(BigInteger, nullable=True)
    statement_closing_balance_cents: Mapped[int | None] = mapped_column(BigInteger, nullable=True)
    calculated_closing_balance_cents: Mapped[int | None] = mapped_column(BigInteger, nullable=True)
    balance_reconciled: Mapped[bool] = mapped_column(Boolean, default=False)
    
    raw_extracted_text: Mapped[str | None] = mapped_column(Text, nullable=True)
    total_records_extracted: Mapped[int] = mapped_column(Integer, default=0)
    confirmed_records_count: Mapped[int] = mapped_column(Integer, default=0)
    error_message: Mapped[str | None] = mapped_column(Text, nullable=True)
    
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now, onupdate=utc_now)

    # Relationships
    staged_transactions: Mapped[list["AIStagedTransaction"]] = relationship(
        "AIStagedTransaction", back_populates="job", cascade="all, delete-orphan"
    )
