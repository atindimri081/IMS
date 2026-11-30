from datetime import datetime
from sqlalchemy import String, Integer, BigInteger, DateTime, ForeignKey, Index
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class StockMovement(Base):
    """
    Authoritative append-only ledger for all inventory quantity adjustments.
    """
    __tablename__ = "stock_movements"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    item_id: Mapped[int] = mapped_column(Integer, ForeignKey("items.id", ondelete="RESTRICT"), nullable=False, index=True)
    movement_type: Mapped[str] = mapped_column(String(30), nullable=False)  # INITIAL, PURCHASE, SALE, ADJUSTMENT_ADD, etc.
    quantity_delta: Mapped[int] = mapped_column(BigInteger, nullable=False)   # Signed integer
    resulting_stock: Mapped[int] = mapped_column(BigInteger, nullable=False)
    unit_cost_cents: Mapped[int | None] = mapped_column(BigInteger, nullable=True)
    reference_type: Mapped[str | None] = mapped_column(String(30), nullable=True)  # BILL, MANUAL_ADJUSTMENT, etc.
    reference_id: Mapped[int | None] = mapped_column(Integer, nullable=True)
    notes: Mapped[str | None] = mapped_column(String(255), nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now, nullable=False)

    # Relationships
    item: Mapped["Item"] = relationship("Item", back_populates="stock_movements")

    __table_args__ = (
        Index("idx_stock_movements_item_date", "item_id", "created_at"),
        Index("idx_stock_movements_ref", "reference_type", "reference_id"),
    )
