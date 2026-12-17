package com.magnifier.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScannerTest {

    private PatternRegistry registryWithEmailAndUrl() {
        PatternRegistry r = new PatternRegistry();
        r.add(new DetectionPattern("email", Category.PII,
                "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}", Confidence.MEDIUM, true, true));
        r.add(new DetectionPattern("url", Category.URL,
                "https?://[^\\s\"'<>]+", Confidence.LOW, true, true));
        return r;
    }

    @Test
    void findsEmailAndUrlInDifferentCategories() {
        Scanner s = new Scanner(registryWithEmailAndUrl(), 1_000_000);
        List<Finding> found = s.scan("contact me@site.com or visit https://site.com/x",
                Finding.Source.RESPONSE, "site.com", "GET", "https://site.com/");
        assertTrue(found.stream().anyMatch(f -> f.getCategory() == Category.PII && f.getValue().equals("me@site.com")));
        assertTrue(found.stream().anyMatch(f -> f.getCategory() == Category.URL && f.getValue().startsWith("https://site.com")));
    }

    @Test
    void deduplicatesRepeatedValueWithCount() {
        Scanner s = new Scanner(registryWithEmailAndUrl(), 1_000_000);
        List<Finding> found = s.scan("a@b.com and again a@b.com and a@b.com",
                Finding.Source.RESPONSE, "h", "GET", "u");
        List<Finding> emails = found.stream().filter(f -> f.getCategory() == Category.PII).toList();
        assertEquals(1, emails.size());
        assertEquals(3, emails.get(0).getCount());
    }

    @Test
    void disabledPatternProducesNoFinding() {
        PatternRegistry r = registryWithEmailAndUrl();
        r.setEnabled("email", false);
        Scanner s = new Scanner(r, 1_000_000);
        List<Finding> found = s.scan("me@site.com", Finding.Source.RESPONSE, "h", "GET", "u");
        assertTrue(found.stream().noneMatch(f -> f.getCategory() == Category.PII));
    }

    @Test
    void handlesVeryLargeInputWithoutException() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5_000_000; i++) sb.append('a');
        sb.append(" tail@x.com");
        Scanner s = new Scanner(registryWithEmailAndUrl(), 1_000_000); // cap below input size
        List<Finding> found = assertDoesNotThrow(() ->
                s.scan(sb.toString(), Finding.Source.RESPONSE, "h", "GET", "u"));
        assertNotNull(found);
    }

    @Test
    void nonTextInputReturnsEmpty() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 500; i++) sb.append((char) (i % 7)); // control chars
        Scanner s = new Scanner(registryWithEmailAndUrl(), 1_000_000);
        List<Finding> found = s.scan(sb.toString(), Finding.Source.RESPONSE, "h", "GET", "u");
        assertTrue(found.isEmpty());
    }

    @Test
    void nullOrEmptyInputReturnsEmpty() {
        Scanner s = new Scanner(registryWithEmailAndUrl(), 1_000_000);
        assertTrue(s.scan(null, Finding.Source.RESPONSE, "h", "GET", "u").isEmpty());
        assertTrue(s.scan("", Finding.Source.RESPONSE, "h", "GET", "u").isEmpty());
    }
}
