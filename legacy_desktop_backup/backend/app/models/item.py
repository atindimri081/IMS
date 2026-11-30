from datetime import datetime
from sqlalchemy import String, Integer, BigInteger, Boolean, DateTime, ForeignKey
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base, utc_now

class Item(Base):
    __tablename__ = "items"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    category_id: Mapped[int] = mapped_column(Integer, ForeignKey("categories.id", ondelete="RESTRICT"), nullable=False, index=True)
    sku: Mapped[str | None] = mapped_column(String(50), unique=True, nullable=True, index=True)
    name: Mapped[str] = mapped_column(String(200), nullable=False, index=True)
    unit: Mapped[str] = mapped_column(String(20), default="pcs", nullable=False)
    
    # Financial fields in minor currency units (cents/paise)
    cost_price_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    selling_price_cents: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False)
    
    # Cached current stock (authoritative source of truth is stock_movements)
    current_stock_qty: Mapped[int] = mapped_column(BigInteger, default=0, nullable=False, index=True)
    min_stock_alert: Mapped[int] = mapped_column(BigInteger, default=5, nullable=False)
    
    is_active: Mapped[bool] = mapped_column(Boolean, default=True, index=True)
    created_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime, default=utc_now, onupdate=utc_now)

    # Relationships
    category: Mapped["Category"] = relationship("Category", back_populates="items")
    stock_movements: Mapped[list["StockMovement"]] = relationship("StockMovement", back_populates="item")
