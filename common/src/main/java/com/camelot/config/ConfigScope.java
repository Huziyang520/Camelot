package com.camelot.config;

public enum ConfigScope {
    /** One file shared by both sides; the server value wins and is pushed to clients. */
    COMMON("common"),
    /**
     * Server authoritative gameplay values. Kept in its own file so a mod can ship a common file that
     * both sides may edit next to one that only the server owns; synced to clients like {@link #COMMON}.
     */
    SERVER("server"),
    CLIENT("client");

    private final String suffix;

    ConfigScope(String suffix) {
        this.suffix = suffix;
    }

    public String suffix() {
        return suffix;
    }
}
