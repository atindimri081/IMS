from datetime import datetime
from sqlalchemy import String, Integer, BigInteger, Boolean, DateTime, ForeignKey, Index
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class LedgerTransaction(Base):
    """
    Authoritative double-entry running balance customer ledger.
    Debit (+) increases receivable (customer debt).
    Credit (-) decreases receivable (customer payment/advance).
    """
    __tablename__ = "ledger_transactions"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    customer_id: Mapped[int] = mapped_column(Integer, ForeignKey("customers.id", ondelete="RESTRICT"), nullable=False, index=True)
    transaction_date: Mapped[datetime] = mapped_column(DateTime, default=utc_now, nullable=False)
    transaction_type: Mapped[str] = mapped_column(String(30), nullable=False)  # OPENING_BALANCE, INVOICE_DEBIT, PAYMENT_CREDIT, ADJUSTMENT_DEBIT, ADJUSTMENT_CREDIT, RETURN_CREDIT
    
    debit_amount_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    credit_amount_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    running_balance_cents: Mapped[int] = mapped_column(BigInteger, nullable=False)
    
    reference_type: Mapped[str | None] = mapped_column(String(30), nullable=True)  # BILL, BILL_PAYMENT, DIRECT_PAYMENT, MANUAL_ADJUSTMENT, AI_IMPORT
    reference_id: Mapped[int | None] = mapped_column(Integer, nullable=True)
    description: Mapped[str] = mapped_column(String(255), nullable=False)
    is_voided: Mapped[bool] = mapped_column(Boolean, default=False, index=True)
    
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now, onupdate=utc_now)

    # Relationships
    customer: Mapped["Customer"] = relationship("Customer", back_populates="ledger_transactions")
    bill_payment: Mapped["BillPayment | None"] = relationship("BillPayment", back_populates="ledger_transaction", uselist=False)

    __table_args__ = (
        Index("idx_ledger_customer_date", "customer_id", "transaction_date"),
        Index("idx_ledger_ref", "reference_type", "reference_id"),
    )
