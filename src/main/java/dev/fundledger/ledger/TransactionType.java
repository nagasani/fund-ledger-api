package dev.fundledger.ledger;

import static dev.fundledger.ledger.TransactionType.Direction.CREDIT;
import static dev.fundledger.ledger.TransactionType.Direction.DEBIT;

public enum TransactionType {
    CONTRIBUTION(CREDIT),
    INTEREST_INCOME(CREDIT),
    DISTRIBUTION(DEBIT),
    GENERAL_EXPENSE(DEBIT),
    MANAGEMENT_FEE(DEBIT);

    public enum Direction { CREDIT, DEBIT }

    private final Direction direction;

    TransactionType(Direction direction) {
        this.direction = direction;
    }

    public Direction direction() {
        return direction;
    }
}
