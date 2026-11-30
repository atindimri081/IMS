import pytest
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from app.db.base import Base
from app.models.category import Category
from app.models.item import Item
from app.models.stock_movement import StockMovement
from app.models.customer import Customer
from app.models.ledger_transaction import LedgerTransaction
from app.services.reconciliation_service import ReconciliationService

@pytest.fixture
def test_db():
    engine = create_engine("sqlite:///:memory:", connect_args={"check_same_thread": False})
    Base.metadata.create_all(bind=engine)
    TestingSession = sessionmaker(autocommit=False, autoflush=False, bind=engine)
    db = TestingSession()
    try:
        yield db
    finally:
        db.close()

def test_stock_movement_reconciliation(test_db):
    # Setup Category and Item
    cat = Category(name="Electronics")
    test_db.add(cat)
    test_db.flush()

    item = Item(
        category_id=cat.id,
        sku="TEST-001",
        name="Wireless Mouse",
        unit="pcs",
        cost_price_cents=1000,
        selling_price_cents=1500,
        current_stock_qty=999,  # Intentionally corrupted cached stock
        min_stock_alert=5
    )
    test_db.add(item)
    test_db.flush()

    # Add real movements: +10 purchase, -3 sale = 7 actual stock
    m1 = StockMovement(
        item_id=item.id,
        movement_type="PURCHASE",
        quantity_delta=10,
        resulting_stock=10
    )
    m2 = StockMovement(
        item_id=item.id,
        movement_type="SALE",
        quantity_delta=-3,
        resulting_stock=7
    )
    test_db.add_all([m1, m2])
    test_db.commit()

    # Verify drift before reconciliation
    assert item.current_stock_qty == 999

    # Run reconciliation
    res = ReconciliationService.reconcile_all(test_db)
    assert res["items_adjusted"] == 1
    
    # Reload item and verify it was corrected to 7
    test_db.refresh(item)
    assert item.current_stock_qty == 7

def test_customer_ledger_reconciliation(test_db):
    customer = Customer(
        name="Test Merchant Customer",
        phone="1234567890",
        opening_balance_cents=5000,  # 50.00 opening receivable
        current_balance_cents=0      # Intentionally corrupted cached balance
    )
    test_db.add(customer)
    test_db.flush()

    # Add ledger transactions:
    # 1. Invoice debit: +2000 (debt increases)
    # 2. Payment credit: -1500 (debt decreases)
    # Expected running balance = 5000 + 2000 - 1500 = 5500
    t1 = LedgerTransaction(
        customer_id=customer.id,
        transaction_type="INVOICE_DEBIT",
        debit_amount_cents=2000,
        credit_amount_cents=0,
        running_balance_cents=7000,
        description="Invoice #1"
    )
    t2 = LedgerTransaction(
        customer_id=customer.id,
        transaction_type="PAYMENT_CREDIT",
        debit_amount_cents=0,
        credit_amount_cents=1500,
        running_balance_cents=5500,
        description="Payment #1"
    )
    test_db.add_all([t1, t2])
    test_db.commit()

    # Verify drift
    assert customer.current_balance_cents == 0

    # Run reconciliation
    res = ReconciliationService.reconcile_all(test_db)
    assert res["customers_adjusted"] == 1

    test_db.refresh(customer)
    assert customer.current_balance_cents == 5500
