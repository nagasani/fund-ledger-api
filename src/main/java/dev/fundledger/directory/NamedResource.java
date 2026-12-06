package dev.fundledger.directory;

import java.util.UUID;

public record NamedResource(UUID id, String name, long version) {}
