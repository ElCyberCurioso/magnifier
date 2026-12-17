package com.magnifier.engine;

/** User-tunable scanning configuration, persisted with the project. */
public class ScanConfig {

    /** Hard cap on characters scanned per message, to bound time/memory on huge JS/HTML. */
    private int maxInputChars = 2_000_000;

    /** When true, every proxy response is scanned automatically (off by default). */
    private boolean passiveEnabled = false;

    /** Minimum confidence shown in the panel (LOW = show everything). */
    private Confidence minConfidence = Confidence.LOW;

    public int getMaxInputChars() {
        return maxInputChars;
    }

    public void setMaxInputChars(int maxInputChars) {
        this.maxInputChars = maxInputChars;
    }

    public boolean isPassiveEnabled() {
        return passiveEnabled;
    }

    public void setPassiveEnabled(boolean passiveEnabled) {
        this.passiveEnabled = passiveEnabled;
    }

    public Confidence getMinConfidence() {
        return minConfidence;
    }

    public void setMinConfidence(Confidence minConfidence) {
        this.minConfidence = minConfidence;
    }
}
