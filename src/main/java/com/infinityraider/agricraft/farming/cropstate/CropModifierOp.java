package com.infinityraider.agricraft.farming.cropstate;

import java.util.Locale;

public enum CropModifierOp {
    SET,
    ADD,
    MULTIPLY;

    public static CropModifierOp parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("Modifier operation must not be empty");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case "SET":
            case "OVERRIDE":
                return SET;
            case "ADD":
            case "ADDITION":
                return ADD;
            case "MUL":
            case "MULT":
            case "MULTIPLY":
            case "MULTIPLICATION":
                return MULTIPLY;
            default:
                throw new IllegalArgumentException("Unknown modifier operation: " + raw + " (expected SET, ADD, or MULTIPLY)");
        }
    }
}
