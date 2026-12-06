package dev.fundledger.api;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

@Service
public class ClientRegistry implements ApplicationRunner {
    public record Client(long id, String name) {}
    public record Registration(long id, String name, String apiKey) {}

    private final JdbcClient db;
    private final ClientKeys demoKeys;
    private final SecureRandom random = new SecureRandom();

    public ClientRegistry(JdbcClient db, ClientKeys demoKeys) {
        this.db = db;
        this.demoKeys = demoKeys;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedDemo(1, "Demo Alpha", demoKeys.alpha());
        seedDemo(2, "Demo Beta", demoKeys.beta());
    }

    private void seedDemo(long id, String name, String key) {
        db.sql("""
                INSERT INTO client_account (id, name, api_key_hash)
                SELECT ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM client_account WHERE id = ?)
                """).params(id, name, digest(key), id).update();
    }

    public Registration register(String name) {
        byte[] entropy = new byte[32];
        random.nextBytes(entropy);
        String key = "fl_" + Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
        var generated = new GeneratedKeyHolder();
        db.sql("INSERT INTO client_account (name, api_key_hash) VALUES (?, ?)")
                .params(name.strip(), digest(key)).update(generated, "id");
        long id = Objects.requireNonNull(generated.getKey()).longValue();
        return new Registration(id, name.strip(), key);
    }

    Optional<Client> authenticate(String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        return db.sql("SELECT id, name FROM client_account WHERE api_key_hash = ?")
                .param(digest(key)).query(Client.class).optional();
    }

    private static String digest(String key) {
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", ex);
        }
    }
}
