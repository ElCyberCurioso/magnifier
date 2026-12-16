package com.magnifier.persist;

import burp.api.montoya.persistence.PersistedObject;

/**
 * Bridges {@link MagnifierState} to Burp's per-project persistence. The state is kept
 * as a single JSON string under {@link #STATE_KEY} in the extension's PersistedObject,
 * so it is saved inside the Burp project file and reloaded when the project is reopened.
 */
public final class Store {

    public static final String STATE_KEY = "magnifier.state";

    private Store() {
    }

    public static void save(PersistedObject persisted, MagnifierState state) {
        persisted.setString(STATE_KEY, StateJson.toJson(state));
    }

    public static MagnifierState load(PersistedObject persisted) {
        return StateJson.fromJson(persisted.getString(STATE_KEY));
    }
}
