package com.magnifier.persist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.magnifier.engine.DefaultPatterns;

import java.util.ArrayList;

/** Serializes {@link MagnifierState} to/from JSON, tolerant of missing or corrupt input. */
public final class StateJson {

    private static final Gson GSON = new GsonBuilder().create();

    private StateJson() {
    }

    public static String toJson(MagnifierState state) {
        return GSON.toJson(state);
    }

    /**
     * Parses a persisted state. Null, empty, or malformed input yields a fresh state
     * seeded with the built-in patterns. A state whose persisted pattern list is empty
     * is likewise seeded with the built-ins so the analyst is never left with no rules.
     */
    public static MagnifierState fromJson(String json) {
        MagnifierState state = null;
        if (json != null && !json.isBlank()) {
            try {
                state = GSON.fromJson(json, MagnifierState.class);
            } catch (RuntimeException ignored) {
                state = null;
            }
        }
        if (state == null) {
            state = new MagnifierState();
        }
        if (state.getPatterns() == null) {
            state.setPatterns(new ArrayList<>());
        }
        if (state.getFindings() == null) {
            state.setFindings(new ArrayList<>());
        }
        if (state.getConfig() == null) {
            state.setConfig(new com.magnifier.engine.ScanConfig());
        }
        if (state.getPatterns().isEmpty()) {
            state.getPatterns().addAll(DefaultPatterns.load());
        }
        return state;
    }
}
