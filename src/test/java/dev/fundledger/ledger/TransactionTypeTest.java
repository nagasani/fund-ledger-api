package dev.fundledger.ledger;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionTypeTest {
    @ParameterizedTest
    @CsvSource({
            "CONTRIBUTION,CREDIT", "INTEREST_INCOME,CREDIT",
            "DISTRIBUTION,DEBIT", "GENERAL_EXPENSE,DEBIT", "MANAGEMENT_FEE,DEBIT"
    })
    void assignsDirectionFromTheFundsPerspective(TransactionType type, TransactionType.Direction expected) {
        assertThat(type.direction()).isEqualTo(expected);
    }
}
