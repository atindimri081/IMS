import logging
from sqlalchemy import func, select
from sqlalchemy.orm import Session
from app.models.item import Item
from app.models.stock_movement import StockMovement
from app.models.customer import Customer
from app.models.ledger_transaction import LedgerTransaction
from app.models.bill import Bill
from app.models.bill_payment import BillPayment

logger = logging.getLogger("ims.reconciliation")

class ReconciliationService:
    """
    Verifies that cached totals (item stock, customer balances, bill paid amounts)
    match the authoritative append-only ledger transaction sums.
    """

    @staticmethod
    def reconcile_all(db: Session) -> dict[str, int]:
        discrepancies = {
            "items_adjusted": 0,
            "customers_adjusted": 0,
            "bills_adjusted": 0,
        }

        # 1. Reconcile Item Stock
        items = db.scalars(select(Item)).all()
        for item in items:
            calculated_stock = db.scalar(
                select(func.coalesce(func.sum(StockMovement.quantity_delta), 0))
                .where(StockMovement.item_id == item.id)
            ) or 0
            
            if item.current_stock_qty != calculated_stock:
                logger.warning(
                    "Item %s (id=%d) stock mismatch: cached=%d, calculated=%d. Resyncing.",
                    item.name, item.id, item.current_stock_qty, calculated_stock
                )
                item.current_stock_qty = calculated_stock
                discrepancies["items_adjusted"] += 1

        # 2. Reconcile Customer Balances
        # Balance = opening_balance + sum(debit) - sum(credit)
        customers = db.scalars(select(Customer)).all()
        for customer in customers:
            totals = db.execute(
                select(
                    func.coalesce(func.sum(LedgerTransaction.debit_amount_cents), 0).label("debits"),
                    func.coalesce(func.sum(LedgerTransaction.credit_amount_cents), 0).label("credits")
                )
                .where(
                    LedgerTransaction.customer_id == customer.id,
                    LedgerTransaction.is_voided.is_(False)
                )
            ).one()
            
            calculated_balance = customer.opening_balance_cents + totals.debits - totals.credits
            if customer.current_balance_cents != calculated_balance:
                logger.warning(
                    "Customer %s (id=%d) balance mismatch: cached=%d, calculated=%d. Resyncing.",
                    customer.name, customer.id, customer.current_balance_cents, calculated_balance
                )
                customer.current_balance_cents = calculated_balance
                discrepancies["customers_adjusted"] += 1

        # 3. Reconcile Bill Paid Amounts
        bills = db.scalars(select(Bill)).all()
        for bill in bills:
            calculated_paid = db.scalar(
                select(func.coalesce(func.sum(BillPayment.amount_cents), 0))
                .where(BillPayment.bill_id == bill.id)
            ) or 0
            
            if bill.paid_amount_cents != calculated_paid:
                logger.warning(
                    "Bill %s (id=%d) paid amount mismatch: cached=%d, calculated=%d. Resyncing.",
                    bill.invoice_number, bill.id, bill.paid_amount_cents, calculated_paid
                )
                bill.paid_amount_cents = calculated_paid
                discrepancies["bills_adjusted"] += 1

        if any(discrepancies.values()):
            db.commit()
            logger.info("Reconciliation committed with adjustments: %s", discrepancies)
        else:
            logger.info("Reconciliation complete. All cached totals match authoritative transaction ledgers.")

        return discrepancies
