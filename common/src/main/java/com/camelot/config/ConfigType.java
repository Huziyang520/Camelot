package com.camelot.config;

public enum ConfigType {

    BOOLEAN,

    SWITCH,

    /** Whole number with an inclusive range; rendered as a slider. */
    INT,

    /** Decimal number with an inclusive range; rendered as a slider. */
    DOUBLE,

    SELECT,

    STRING_LIST
}
