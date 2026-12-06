package dev.fundledger.ledger;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record LedgerTransaction(
        UUID id, String externalReference, UUID fundId, UUID investorId,
        LocalDate transactionDate, TransactionType type, TransactionType.Direction direction,
        @JsonFormat(shape = JsonFormat.Shape.STRING) @Schema(type = "string", example = "1000.25") BigDecimal amount,
        long version, boolean voided, Instant recordedAt) {

    TransactionInput input() {
        return new TransactionInput(externalReference, fundId, investorId, transactionDate, type, amount);
    }

    boolean matchesOriginalPosting(TransactionInput input) {
        return externalReference.equals(input.externalReference()) && fundId.equals(input.fundId()) && investorId.equals(input.investorId())
                && transactionDate.equals(input.transactionDate()) && type == input.type()
                && amount.compareTo(input.amount()) == 0;
    }
}
