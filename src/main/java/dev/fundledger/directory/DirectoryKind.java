package dev.fundledger.directory;

/** These two fixed identifiers are the only table names interpolated into directory SQL. */
public enum DirectoryKind {
    FUND("fund"), INVESTOR("investor");

    final String table;

    DirectoryKind(String table) {
        this.table = table;
    }
}
