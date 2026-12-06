package dev.fundledger.ledger;

import dev.fundledger.api.Preconditions;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class LedgerStore {
    private static final String FIELDS = """
            SELECT e.id, e.external_reference, r.fund_id, r.investor_id, r.transaction_date,
                   r.transaction_type, r.amount, r.version, r.voided, r.recorded_at
            """;
    private static final String JOIN = """
             FROM ledger_entry e
             JOIN ledger_revision r ON r.client_id = e.client_id AND r.entry_id = e.id
            """;
    private static final String CURRENT = JOIN + """
             WHERE e.client_id = ? AND r.version = e.current_version AND r.voided = FALSE
            """;
    private static final RowMapper<LedgerTransaction> ROW = (rs, i) -> {
        var type = TransactionType.valueOf(rs.getString("transaction_type"));
        return new LedgerTransaction(rs.getObject("id", UUID.class), rs.getString("external_reference"),
                rs.getObject("fund_id", UUID.class), rs.getObject("investor_id", UUID.class),
                rs.getObject("transaction_date", LocalDate.class), type, type.direction(), rs.getBigDecimal("amount"),
                rs.getLong("version"), rs.getBoolean("voided"), rs.getObject("recorded_at", OffsetDateTime.class).toInstant());
    };

    private final JdbcClient db;

    public LedgerStore(JdbcClient db) {
        this.db = db;
    }

    public LedgerTransaction current(long client, UUID id) {
        return db.sql(FIELDS + CURRENT + " AND e.id = ?").params(client, id).query(ROW).optional()
                .orElseThrow(LedgerStore::notFound);
    }

    Optional<LedgerTransaction> original(long client, String reference) {
        return db.sql(FIELDS + JOIN + " WHERE e.client_id = ? AND e.external_reference = ? AND r.version = 1")
                .params(client, reference).query(ROW).optional();
    }

    List<LedgerTransaction> history(long client, UUID id, int limit, int offset) {
        boolean exists = db.sql("SELECT COUNT(*) FROM ledger_entry WHERE client_id = ? AND id = ?")
                .params(client, id).query(Long.class).single() > 0;
        if (!exists) throw notFound();
        return db.sql(FIELDS + JOIN + " WHERE e.client_id = ? AND e.id = ? ORDER BY r.version LIMIT ? OFFSET ?")
                .params(client, id, limit, offset).query(ROW).list();
    }

    void open(long client, UUID id, String reference) {
        db.sql("INSERT INTO ledger_entry (client_id, id, external_reference, current_version) VALUES (?, ?, ?, 1)")
                .params(client, id, reference).update();
    }

    void advance(long client, UUID id, long expected) {
        int changed = db.sql("""
                UPDATE ledger_entry SET current_version = current_version + 1
                WHERE client_id = ? AND id = ? AND current_version = ?
                """).params(client, id, expected).update();
        if (changed == 0) throw Preconditions.staleVersion();
    }

    void append(long client, UUID id, long version, TransactionInput input, boolean voided) {
        try {
            db.sql("""
                    INSERT INTO ledger_revision
                    (client_id, entry_id, version, fund_id, investor_id, transaction_date, transaction_type, amount, voided)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """).params(client, id, version, input.fundId(), input.investorId(),
                            input.transactionDate(), input.type().name(), input.amount(), voided).update();
        } catch (DataIntegrityViolationException ex) {
            // H2 uses 23506 for a missing parent. 23503 is the standard foreign-key violation.
            if (ex.getMostSpecificCause() instanceof SQLException sql
                    && ("23506".equals(sql.getSQLState()) || "23503".equals(sql.getSQLState()))) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fund or investor not found.", ex);
            }
            throw ex;
        }
    }

    List<LedgerTransaction> list(long client, LedgerFilter filter, int limit, int offset) {
        return queryCurrent(FIELDS, client, filter, " ORDER BY r.transaction_date DESC, e.id LIMIT ? OFFSET ?",
                List.of(limit, offset)).query(ROW).list();
    }

    record TypeTotal(TransactionType type, long count, BigDecimal amount) {}

    List<TypeTotal> totals(long client, LedgerFilter filter) {
        return queryCurrent("SELECT r.transaction_type, COUNT(*) AS n, SUM(r.amount) AS total ",
                client, filter, " GROUP BY r.transaction_type", List.of())
                .query((rs, i) -> new TypeTotal(TransactionType.valueOf(rs.getString("transaction_type")),
                        rs.getLong("n"), rs.getBigDecimal("total"))).list();
    }

    private JdbcClient.StatementSpec queryCurrent(String select, long client, LedgerFilter filter,
                                                  String suffix, List<?> tail) {
        var sql = new StringBuilder(select).append(CURRENT);
        var values = new ArrayList<Object>();
        values.add(client);
        filter.conditions().forEach((predicate, value) -> {
            sql.append(" AND ").append(predicate);
            values.add(value);
        });
        values.addAll(tail);
        return db.sql(sql.append(suffix).toString()).params(values);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found.");
    }
}
