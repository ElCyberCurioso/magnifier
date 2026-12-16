package com.magnifier.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Holds the detection patterns (built-in + user) and answers which are enabled. */
public class PatternRegistry {

    private final List<DetectionPattern> patterns = new ArrayList<>();

    public PatternRegistry() {
    }

    public PatternRegistry(List<DetectionPattern> initial) {
        if (initial != null) {
            patterns.addAll(initial);
        }
    }

    public synchronized void add(DetectionPattern pattern) {
        patterns.add(pattern);
    }

    public synchronized void remove(String name) {
        patterns.removeIf(p -> p.getName().equals(name));
    }

    public synchronized void setEnabled(String name, boolean enabled) {
        for (DetectionPattern p : patterns) {
            if (p.getName().equals(name)) {
                p.setEnabled(enabled);
            }
        }
    }

    public synchronized boolean contains(String name) {
        return patterns.stream().anyMatch(p -> p.getName().equals(name));
    }

    public synchronized List<DetectionPattern> all() {
        return new ArrayList<>(patterns);
    }

    public synchronized List<DetectionPattern> enabled() {
        List<DetectionPattern> out = new ArrayList<>();
        for (DetectionPattern p : patterns) {
            if (p.isEnabled()) {
                out.add(p);
            }
        }
        return out;
    }

    /** Returns an error message if the regex does not compile, or empty if it is valid. */
    public static Optional<String> validateRegex(String regex) {
        if (regex == null || regex.isEmpty()) {
            return Optional.of("Empty regex");
        }
        try {
            Pattern.compile(regex);
            return Optional.empty();
        } catch (PatternSyntaxException e) {
            return Optional.of(e.getMessage());
        }
    }
}
