from datetime import datetime, date
from sqlalchemy import String, Integer, BigInteger, Date, DateTime, ForeignKey, Index
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class BillPayment(Base):
    """
    Authoritative record of payments credited toward an invoice.
    Supports multiple partial payments.
    """
    __tablename__ = "bill_payments"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    bill_id: Mapped[int] = mapped_column(Integer, ForeignKey("bills.id", ondelete="RESTRICT"), nullable=False, index=True)
    ledger_transaction_id: Mapped[int] = mapped_column(Integer, ForeignKey("ledger_transactions.id", ondelete="RESTRICT"), nullable=False, index=True)
    
    amount_cents: Mapped[int] = mapped_column(BigInteger, nullable=False)
    payment_date: Mapped[date] = mapped_column(Date, nullable=False)
    payment_mode: Mapped[str] = mapped_column(String(30), default="CASH", nullable=False)  # CASH, BANK_TRANSFER, UPI, CHEQUE, OTHER
    reference_note: Mapped[str | None] = mapped_column(String(255), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now)

    # Relationships
    bill: Mapped["Bill"] = relationship("Bill", back_populates="payments")
    ledger_transaction: Mapped["LedgerTransaction"] = relationship("LedgerTransaction", back_populates="bill_payment")
