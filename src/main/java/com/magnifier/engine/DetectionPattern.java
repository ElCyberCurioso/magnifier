package com.magnifier.engine;

import java.util.regex.Pattern;

/** A named regex with a category and confidence. The compiled {@link Pattern} is built lazily. */
public class DetectionPattern {

    private final String name;
    private final Category category;
    private final String regex;
    private final Confidence confidence;
    private boolean enabled;
    private final boolean builtIn;

    private transient Pattern compiled;

    public DetectionPattern(String name, Category category, String regex,
                            Confidence confidence, boolean enabled, boolean builtIn) {
        this.name = name;
        this.category = category;
        this.regex = regex;
        this.confidence = confidence;
        this.enabled = enabled;
        this.builtIn = builtIn;
    }

    public String getName() {
        return name;
    }

    public Category getCategory() {
        return category;
    }

    public String getRegex() {
        return regex;
    }

    public Confidence getConfidence() {
        return confidence;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    /** Lazily compiles the regex. Assumes the regex is valid (validate before adding). */
    public Pattern pattern() {
        if (compiled == null) {
            compiled = Pattern.compile(regex);
        }
        return compiled;
    }
}
