package dev.fundledger.ledger;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

record LedgerFilter(UUID fundId, UUID investorId, LocalDate from, LocalDate to) {
    LedgerFilter {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "from must be on or before to.");
        }
    }

    /** Each condition is paired with its bound value. Only present filters enter the query. */
    Map<String, Object> conditions() {
        Map<String, Object> predicates = new LinkedHashMap<>();
        if (fundId != null) predicates.put("r.fund_id = ?", fundId);
        if (investorId != null) predicates.put("r.investor_id = ?", investorId);
        if (from != null) predicates.put("r.transaction_date >= ?", from);
        if (to != null) predicates.put("r.transaction_date <= ?", to);
        return predicates;
    }
}
