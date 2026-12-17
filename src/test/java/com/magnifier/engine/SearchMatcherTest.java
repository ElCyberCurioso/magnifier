package com.magnifier.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SearchMatcherTest {

    @Test
    void globEndsWith() {
        SearchMatcher m = SearchMatcher.compile("*.ejemplo.com", false);
        assertTrue(m.matches("a.ejemplo.com"));
        assertTrue(m.matches("x.y.ejemplo.com"));
        assertFalse(m.matches("ejemplo.com.evil.net"));
    }

    @Test
    void globStartsWith() {
        SearchMatcher m = SearchMatcher.compile("ejemplo*", false);
        assertTrue(m.matches("ejemplo.com"));
        assertFalse(m.matches("www.ejemplo.com"));
    }

    @Test
    void globContainsWhenNoWildcard() {
        SearchMatcher m = SearchMatcher.compile("ejemplo", false);
        assertTrue(m.matches("www.ejemplo.com"));
    }

    @Test
    void globDotIsLiteral() {
        SearchMatcher m = SearchMatcher.compile("*.ejemplo.com", false);
        assertFalse(m.matches("aXejemploYcom"));
    }

    @Test
    void caseInsensitive() {
        SearchMatcher m = SearchMatcher.compile("EJEMPLO", false);
        assertTrue(m.matches("ejemplo.com"));
    }

    @Test
    void regexAnchors() {
        SearchMatcher m = SearchMatcher.compile("^ejemplo\\.com", true);
        assertTrue(m.matches("ejemplo.com/x"));
        assertFalse(m.matches("www.ejemplo.com"));
    }

    @Test
    void regexContains() {
        SearchMatcher m = SearchMatcher.compile("ejemplo\\.com", true);
        assertTrue(m.matches("www.ejemplo.com"));
    }

    @Test
    void invalidRegex() {
        SearchMatcher m = SearchMatcher.compile("(", true);
        assertFalse(m.isValid());
        assertFalse(m.matches("anything"));
    }

    @Test
    void emptyMatchesEverything() {
        SearchMatcher m = SearchMatcher.compile("  ", false);
        assertTrue(m.isValid());
        assertTrue(m.matches("whatever"));
    }

    @Test
    void nullFieldNeverMatches() {
        SearchMatcher m = SearchMatcher.compile("ejemplo", false);
        assertFalse(m.matches(null));
    }
}
