from datetime import datetime, date
from sqlalchemy import String, Integer, BigInteger, Date, DateTime, ForeignKey, Text, Index
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class Bill(Base):
    """
    Invoices issued to customers.
    States: DRAFT, UNPAID, PARTIALLY_PAID, PAID, VOID.
    total_amount_cents is immutable once finalized.
    """
    __tablename__ = "bills"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    invoice_number: Mapped[str] = mapped_column(String(50), unique=True, nullable=False, index=True)
    customer_id: Mapped[int] = mapped_column(Integer, ForeignKey("customers.id", ondelete="RESTRICT"), nullable=False, index=True)
    invoice_date: Mapped[date] = mapped_column(Date, nullable=False)
    due_date: Mapped[date | None] = mapped_column(Date, nullable=True)
    status: Mapped[str] = mapped_column(String(20), default="DRAFT", nullable=False, index=True)  # DRAFT, UNPAID, PARTIALLY_PAID, PAID, VOID
    
    subtotal_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    discount_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    tax_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    total_amount_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    
    # Cached cumulative payments made against this bill (authoritative source is bill_payments)
    paid_amount_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    
    notes: Mapped[str | None] = mapped_column(Text, nullable=True)
    pdf_file_path: Mapped[str | None] = mapped_column(String(500), nullable=True)
    
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now, onupdate=utc_now)

    # Relationships
    customer: Mapped["Customer"] = relationship("Customer", back_populates="bills")
    items: Mapped[list["BillItem"]] = relationship("BillItem", back_populates="bill", cascade="all, delete-orphan")
    payments: Mapped[list["BillPayment"]] = relationship("BillPayment", back_populates="bill")

    __table_args__ = (
        Index("idx_bills_customer_date", "customer_id", "invoice_date"),
    )
