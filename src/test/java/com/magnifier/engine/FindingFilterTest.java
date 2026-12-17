package com.magnifier.engine;

import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class FindingFilterTest {

    private Finding finding(String value, String host, String url) {
        return new Finding(Category.URL, value, "pat", Confidence.LOW,
                Finding.Source.RESPONSE, host, "GET", url);
    }

    @Test
    void searchMatchesByHost() {
        Finding f = finding("v", "api.ejemplo.com", "https://api.ejemplo.com/x");
        SearchMatcher m = SearchMatcher.compile("*.ejemplo.com", false);
        assertTrue(FindingFilter.matchesSearch(f, m));
    }

    @Test
    void scopeAllKeepsEverything() {
        Finding f = finding("v", "h", "https://h/x");
        assertTrue(FindingFilter.matchesScope(f, FindingFilter.ScopeMode.ALL, s -> false));
    }

    @Test
    void scopeInKeepsInScope() {
        Finding f = finding("v", "a.ejemplo.com", "https://a.ejemplo.com/x");
        Predicate<String> inScope = url -> url.equals("https://a.ejemplo.com/x");
        assertTrue(FindingFilter.matchesScope(f, FindingFilter.ScopeMode.IN_SCOPE, inScope));
        assertFalse(FindingFilter.matchesScope(f, FindingFilter.ScopeMode.OUT_OF_SCOPE, inScope));
    }

    @Test
    void scopeOutKeepsOutOfScope() {
        Finding f = finding("v", "a.ejemplo.com", "https://a.ejemplo.com/x");
        Predicate<String> inScope = url -> false;
        assertFalse(FindingFilter.matchesScope(f, FindingFilter.ScopeMode.IN_SCOPE, inScope));
        assertTrue(FindingFilter.matchesScope(f, FindingFilter.ScopeMode.OUT_OF_SCOPE, inScope));
    }

    @Test
    void scopeFallsBackToHostWhenUrlBlank() {
        Finding f = finding("v", "a.ejemplo.com", "");
        Predicate<String> inScope = url -> url.equals("https://a.ejemplo.com/");
        assertTrue(FindingFilter.matchesScope(f, FindingFilter.ScopeMode.IN_SCOPE, inScope));
    }
}
