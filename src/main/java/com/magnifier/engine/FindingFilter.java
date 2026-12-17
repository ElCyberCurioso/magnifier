package com.magnifier.engine;

import java.util.function.Predicate;

/** Pure, UI-free filtering of findings by search query and by Burp scope. */
public final class FindingFilter {

    public enum ScopeMode { ALL, IN_SCOPE, OUT_OF_SCOPE }

    private FindingFilter() {
    }

    /** True if the matcher hits any of the finding's value, URL, host, or pattern name. */
    public static boolean matchesSearch(Finding f, SearchMatcher m) {
        return m.matches(f.getValue())
                || m.matches(f.getUrl())
                || m.matches(f.getHost())
                || m.matches(f.getPatternName());
    }

    /**
     * Applies the scope mode. ALL keeps everything. Otherwise scope is evaluated on the
     * finding's URL, or — when that is blank — on {@code https://<host>/} as a fallback.
     */
    public static boolean matchesScope(Finding f, ScopeMode mode, Predicate<String> inScope) {
        if (mode == ScopeMode.ALL) {
            return true;
        }
        String target = f.getUrl();
        if (target == null || target.isBlank()) {
            String host = f.getHost();
            target = (host == null || host.isBlank()) ? null : "https://" + host + "/";
        }
        boolean in = target != null && inScope.test(target);
        return mode == ScopeMode.IN_SCOPE ? in : !in;
    }
}
