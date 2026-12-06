package dev.fundledger.ledger;

import com.fasterxml.jackson.annotation.JsonFormat;
import dev.fundledger.directory.DirectoryKind;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ActivityReport(
        DirectoryKind scope, UUID resourceId, String name, LocalDate from, LocalDate to, String currency,
        long transactionCount,
        @JsonFormat(shape = JsonFormat.Shape.STRING) @Schema(type = "string") BigDecimal credits,
        @JsonFormat(shape = JsonFormat.Shape.STRING) @Schema(type = "string") BigDecimal debits,
        @JsonFormat(shape = JsonFormat.Shape.STRING) @Schema(type = "string") BigDecimal netCashFlow,
        List<Breakdown> byType) {

    public record Breakdown(TransactionType type, TransactionType.Direction direction, long count,
                            @JsonFormat(shape = JsonFormat.Shape.STRING) @Schema(type = "string") BigDecimal amount) {}
}
