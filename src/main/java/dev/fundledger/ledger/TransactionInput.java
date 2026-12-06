package dev.fundledger.ledger;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionInput(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{0,79}")
        @Schema(example = "subscription-001") String externalReference,
        @NotNull UUID fundId,
        @NotNull UUID investorId,
        @NotNull LocalDate transactionDate,
        @NotNull TransactionType type,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 16, fraction = 2)
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @Schema(type = "string", example = "1000.25", description = "Positive USD amount with up to two decimal places.")
        BigDecimal amount) {
}
