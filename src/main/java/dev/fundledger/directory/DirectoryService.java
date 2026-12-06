package dev.fundledger.directory;

import dev.fundledger.api.Preconditions;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class DirectoryService {
    private final JdbcClient db;

    public DirectoryService(JdbcClient db) {
        this.db = db;
    }

    public NamedResource find(DirectoryKind kind, long client, UUID id) {
        return db.sql("SELECT id, name, version FROM " + kind.table + " WHERE client_id = ? AND id = ?")
                .params(client, id).query(NamedResource.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found."));
    }

    public List<NamedResource> list(DirectoryKind kind, long client, int limit, int offset) {
        return db.sql("SELECT id, name, version FROM " + kind.table
                        + " WHERE client_id = ? ORDER BY name, id LIMIT ? OFFSET ?")
                .params(client, limit, offset).query(NamedResource.class).list();
    }

    public NamedResource create(DirectoryKind kind, long client, String name) {
        var item = new NamedResource(UUID.randomUUID(), name.strip(), 1);
        db.sql("INSERT INTO " + kind.table + " (client_id, id, name) VALUES (?, ?, ?)")
                .params(client, item.id(), item.name()).update();
        return item;
    }

    @Transactional
    public NamedResource rename(DirectoryKind kind, long client, UUID id, String name, long expected) {
        int changed = db.sql("UPDATE " + kind.table
                        + " SET name = ?, version = version + 1 WHERE client_id = ? AND id = ? AND version = ?")
                .params(name.strip(), client, id, expected).update();
        requireChange(kind, client, id, changed);
        return new NamedResource(id, name.strip(), expected + 1);
    }

    @Transactional
    public void delete(DirectoryKind kind, long client, UUID id, long expected) {
        try {
            int changed = db.sql("DELETE FROM " + kind.table + " WHERE client_id = ? AND id = ? AND version = ?")
                    .params(client, id, expected).update();
            requireChange(kind, client, id, changed);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transaction history references this resource.", ex);
        }
    }

    private void requireChange(DirectoryKind kind, long client, UUID id, int changed) {
        if (changed == 0) {
            find(kind, client, id);
            throw Preconditions.staleVersion();
        }
    }
}
