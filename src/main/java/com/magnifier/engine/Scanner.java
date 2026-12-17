package com.magnifier.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/**
 * Applies the enabled patterns of a {@link PatternRegistry} to a piece of text and
 * produces deduplicated {@link Finding}s.
 *
 * <p>Robustness guarantees (see design "anti-objetivos"):
 * <ul>
 *   <li>Input longer than {@code maxInputChars} is truncated before scanning.</li>
 *   <li>Non-text (binary) input is skipped and yields no findings.</li>
 *   <li>A per-pattern time budget guards against catastrophic regex backtracking;
 *       a pattern that exceeds it is skipped rather than hanging the whole scan.</li>
 * </ul>
 */
public class Scanner {

    private static final double MIN_PRINTABLE_RATIO = 0.85;
    private static final long DEFAULT_PATTERN_TIMEOUT_MS = 2000;

    private final PatternRegistry registry;
    private final int maxInputChars;
    private final long patternTimeoutMs;

    public Scanner(PatternRegistry registry, int maxInputChars) {
        this(registry, maxInputChars, DEFAULT_PATTERN_TIMEOUT_MS);
    }

    public Scanner(PatternRegistry registry, int maxInputChars, long patternTimeoutMs) {
        this.registry = registry;
        this.maxInputChars = maxInputChars;
        this.patternTimeoutMs = patternTimeoutMs;
    }

    public List<Finding> scan(String text, Finding.Source source, String host, String method, String url) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }
        if (!looksLikeText(text)) {
            return new ArrayList<>();
        }
        CharSequence input = text.length() > maxInputChars ? text.substring(0, maxInputChars) : text;

        Map<String, Finding> byKey = new LinkedHashMap<>();
        for (DetectionPattern pattern : registry.enabled()) {
            CharSequence guarded = new InterruptibleCharSequence(input, System.currentTimeMillis() + patternTimeoutMs);
            try {
                Matcher m = pattern.pattern().matcher(guarded);
                while (m.find()) {
                    String value = m.group();
                    if (value == null || value.isEmpty()) {
                        continue;
                    }
                    Finding f = new Finding(pattern.getCategory(), value, pattern.getName(),
                            pattern.getConfidence(), source, host, method, url);
                    Finding existing = byKey.get(f.dedupKey());
                    if (existing == null) {
                        byKey.put(f.dedupKey(), f);
                    } else {
                        existing.incrementCount();
                    }
                }
            } catch (RuntimeException timeoutOrError) {
                // Catastrophic backtracking or a pattern error: skip this pattern, keep the rest.
            }
        }
        return new ArrayList<>(byKey.values());
    }

    /** Heuristic: text if the vast majority of chars are printable or common whitespace. */
    static boolean looksLikeText(String s) {
        int sample = Math.min(s.length(), 4096);
        if (sample == 0) {
            return false;
        }
        int printable = 0;
        for (int i = 0; i < sample; i++) {
            char c = s.charAt(i);
            if (c == '\t' || c == '\n' || c == '\r' || c == '\f' || c >= 0x20) {
                printable++;
            }
        }
        return ((double) printable / sample) >= MIN_PRINTABLE_RATIO;
    }

    /** A CharSequence that throws once a deadline passes, interrupting runaway regex matching. */
    private static final class InterruptibleCharSequence implements CharSequence {
        private final CharSequence delegate;
        private final long deadlineMs;

        InterruptibleCharSequence(CharSequence delegate, long deadlineMs) {
            this.delegate = delegate;
            this.deadlineMs = deadlineMs;
        }

        @Override
        public char charAt(int index) {
            if (System.currentTimeMillis() > deadlineMs) {
                throw new RuntimeException("pattern scan timed out");
            }
            return delegate.charAt(index);
        }

        @Override
        public int length() {
            return delegate.length();
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return new InterruptibleCharSequence(delegate.subSequence(start, end), deadlineMs);
        }

        @Override
        public String toString() {
            return delegate.toString();
        }
    }
}
