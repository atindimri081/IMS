from datetime import datetime
from sqlalchemy import String, Integer, BigInteger, Boolean, DateTime, Text
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class Customer(Base):
    __tablename__ = "customers"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    name: Mapped[str] = mapped_column(String(150), nullable=False, index=True)
    phone: Mapped[str | None] = mapped_column(String(30), nullable=True, index=True)
    email: Mapped[str | None] = mapped_column(String(100), nullable=True)
    address: Mapped[str | None] = mapped_column(Text, nullable=True)
    notes: Mapped[str | None] = mapped_column(Text, nullable=True)
    
    credit_limit_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    opening_balance_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    
    # Cached derived running balance (Authoritative source is ledger_transactions)
    # Positive (>0) = Receivable (customer owes merchant)
    # Negative (<0) = Advance credit (merchant owes customer)
    current_balance_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False, index=True)
    
    is_active: Mapped[bool] = mapped_column(Boolean, default=True, index=True)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now, onupdate=utc_now)

    # Relationships
    ledger_transactions: Mapped[list["LedgerTransaction"]] = relationship("LedgerTransaction", back_populates="customer")
    bills: Mapped[list["Bill"]] = relationship("Bill", back_populates="customer")
