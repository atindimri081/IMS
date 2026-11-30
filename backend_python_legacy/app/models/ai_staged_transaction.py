from datetime import datetime, date
from sqlalchemy import String, Integer, BigInteger, Float, Boolean, Date, DateTime, ForeignKey, Text, Index
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class AIStagedTransaction(Base):
    """
    Staging buffer for AI-extracted transactions awaiting human verification.
    NEVER committed directly to the ledger without user approval.
    """
    __tablename__ = "ai_staged_transactions"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    job_id: Mapped[int] = mapped_column(Integer, ForeignKey("ai_import_jobs.id", ondelete="CASCADE"), nullable=False, index=True)
    matched_customer_id: Mapped[int | None] = mapped_column(Integer, ForeignKey("customers.id", ondelete="SET NULL"), nullable=True, index=True)
    suggested_customer_name: Mapped[str | None] = mapped_column(String(150), nullable=True)
    customer_match_confidence: Mapped[float] = mapped_column(Float, default=0.0)
    
    raw_date_text: Mapped[str | None] = mapped_column(String(50), nullable=True)
    parsed_date: Mapped[date | None] = mapped_column(Date, nullable=True)
    raw_description: Mapped[str] = mapped_column(String(255), nullable=False)
    transaction_type: Mapped[str] = mapped_column(String(30), nullable=False)  # DEBIT or CREDIT
    raw_amount_text: Mapped[str | None] = mapped_column(String(50), nullable=True)
    parsed_amount_cents: Mapped[int] = mapped_column(BigInteger, nullable=False)
    confidence_score: Mapped[float] = mapped_column(Float, default=1.0)
    
    # 4-Pillar validation indicators
    is_duplicate_suspect: Mapped[bool] = mapped_column(Boolean, default=False, index=True)
    duplicate_match_reason: Mapped[str | None] = mapped_column(String(255), nullable=True)
    uncertain_fields_json: Mapped[str | None] = mapped_column(Text, nullable=True)  # JSON array of field names
    
    review_status: Mapped[str] = mapped_column(String(20), default="PENDING", nullable=False, index=True)  # PENDING, ACCEPTED, MODIFIED, REJECTED
    committed_transaction_id: Mapped[int | None] = mapped_column(Integer, ForeignKey("ledger_transactions.id", ondelete="SET NULL"), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now)

    # Relationships
    job: Mapped["AIImportJob"] = relationship("AIImportJob", back_populates="staged_transactions")
    matched_customer: Mapped["Customer | None"] = relationship("Customer")
