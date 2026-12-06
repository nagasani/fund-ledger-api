package dev.fundledger.ledger;

import dev.fundledger.directory.DirectoryKind;
import dev.fundledger.directory.DirectoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.UUID;

@Service
public class ReportingService {
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private final DirectoryService directory;
    private final LedgerStore ledger;

    public ReportingService(DirectoryService directory, LedgerStore ledger) {
        this.directory = directory;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ActivityReport report(DirectoryKind kind, long client, UUID id, LocalDate from, LocalDate to) {
        var filter = switch (kind) {
            case FUND -> new LedgerFilter(id, null, from, to);
            case INVESTOR -> new LedgerFilter(null, id, from, to);
        };
        var subject = directory.find(kind, client, id);
        var totals = new EnumMap<TransactionType, LedgerStore.TypeTotal>(TransactionType.class);
        ledger.totals(client, filter).forEach(row -> totals.put(row.type(), row));

        long count = 0;
        BigDecimal credits = ZERO;
        BigDecimal debits = ZERO;
        var breakdown = new ArrayList<ActivityReport.Breakdown>();
        for (var type : TransactionType.values()) {
            var row = totals.getOrDefault(type, new LedgerStore.TypeTotal(type, 0, ZERO));
            count += row.count();
            switch (type.direction()) {
                case CREDIT -> credits = credits.add(row.amount());
                case DEBIT -> debits = debits.add(row.amount());
            }
            breakdown.add(new ActivityReport.Breakdown(type, type.direction(), row.count(), row.amount()));
        }
        return new ActivityReport(kind, id, subject.name(), from, to, "USD", count, credits, debits,
                credits.subtract(debits), breakdown);
    }
}
