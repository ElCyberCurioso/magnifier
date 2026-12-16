package com.magnifier.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FindingTest {

    private Finding finding(Category cat, String value, Finding.Source src) {
        return new Finding(cat, value, "pat", Confidence.HIGH, src, "example.com", "GET", "https://example.com/");
    }

    @Test
    void sameCategoryValueSourceHaveEqualDedupKey() {
        Finding a = finding(Category.API_KEY, "AKIA123", Finding.Source.RESPONSE);
        Finding b = finding(Category.API_KEY, "AKIA123", Finding.Source.RESPONSE);
        assertEquals(a.dedupKey(), b.dedupKey());
    }

    @Test
    void differentValueHaveDifferentDedupKey() {
        Finding a = finding(Category.API_KEY, "AKIA123", Finding.Source.RESPONSE);
        Finding b = finding(Category.API_KEY, "AKIA999", Finding.Source.RESPONSE);
        assertNotEquals(a.dedupKey(), b.dedupKey());
    }

    @Test
    void differentSourceHaveDifferentDedupKey() {
        Finding a = finding(Category.API_KEY, "AKIA123", Finding.Source.REQUEST);
        Finding b = finding(Category.API_KEY, "AKIA123", Finding.Source.RESPONSE);
        assertNotEquals(a.dedupKey(), b.dedupKey());
    }

    @Test
    void countDefaultsToOne() {
        Finding a = finding(Category.URL, "https://x/", Finding.Source.RESPONSE);
        assertEquals(1, a.getCount());
    }

    @Test
    void detectionPatternCompilesLazily() {
        DetectionPattern p = new DetectionPattern("email", Category.PII, "\\w+@\\w+", Confidence.MEDIUM, true, true);
        assertTrue(p.pattern().matcher("a@b").find());
        assertEquals(Category.PII, p.getCategory());
        assertTrue(p.isEnabled());
        assertTrue(p.isBuiltIn());
    }
}
