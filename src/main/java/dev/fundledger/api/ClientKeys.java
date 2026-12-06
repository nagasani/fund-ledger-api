package dev.fundledger.api;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("ledger.keys")
public record ClientKeys(String alpha, String beta) {
    public ClientKeys {
        if (alpha == null || alpha.isBlank() || beta == null || beta.isBlank() || alpha.equals(beta)) {
            throw new IllegalArgumentException("Configure two distinct, nonblank client keys");
        }
    }
}
