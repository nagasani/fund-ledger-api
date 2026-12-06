package dev.fundledger.ledger;

import dev.fundledger.api.Preconditions;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class LedgerService {
    private final LedgerStore store;
    private final TransactionTemplate transactions;

    public LedgerService(LedgerStore store, TransactionTemplate transactions) {
        this.store = store;
        this.transactions = transactions;
    }

    public record PostResult(LedgerTransaction transaction, boolean created) {}

    public PostResult post(long client, TransactionInput input) {
        var id = UUID.randomUUID();
        try {
            return transactions.execute(status -> {
                store.open(client, id, input.externalReference());
                store.append(client, id, 1, input, false);
                return new PostResult(store.current(client, id), true);
            });
        } catch (DuplicateKeyException collision) {
            // Read the winner after the failed transaction has rolled back.
            var original = store.original(client, input.externalReference()).orElseThrow(() -> collision);
            if (!original.matchesOriginalPosting(input)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This reference belongs to a different posting.");
            }
            return new PostResult(original, false);
        }
    }

    @Transactional
    public LedgerTransaction amend(long client, UUID id, long expected, TransactionInput input) {
        var current = atVersion(client, id, expected);
        if (!current.externalReference().equals(input.externalReference())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The external reference is immutable.");
        }
        store.advance(client, id, expected);
        store.append(client, id, expected + 1, input, false);
        return store.current(client, id);
    }

    @Transactional
    public void voidEntry(long client, UUID id, long expected) {
        var current = atVersion(client, id, expected);
        store.advance(client, id, expected);
        store.append(client, id, expected + 1, current.input(), true);
    }

    private LedgerTransaction atVersion(long client, UUID id, long expected) {
        var current = store.current(client, id);
        if (current.version() != expected) throw Preconditions.staleVersion();
        return current;
    }
}
