package com.magnifier.engine;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DefaultPatternsTest {

    @Test
    void loadsAtLeastTwelvePatterns() {
        assertTrue(DefaultPatterns.load().size() >= 12);
    }

    @Test
    void everyPatternRegexCompiles() {
        for (DetectionPattern p : DefaultPatterns.load()) {
            assertTrue(PatternRegistry.validateRegex(p.getRegex()).isEmpty(),
                    "regex should compile: " + p.getName());
        }
    }

    @Test
    void everyPatternIsBuiltIn() {
        for (DetectionPattern p : DefaultPatterns.load()) {
            assertTrue(p.isBuiltIn(), p.getName() + " should be built-in");
        }
    }

    @Test
    void coversEveryCategoryExceptCustom() {
        Set<Category> seen = EnumSet.noneOf(Category.class);
        for (DetectionPattern p : DefaultPatterns.load()) {
            seen.add(p.getCategory());
        }
        for (Category c : Category.values()) {
            if (c == Category.CUSTOM) {
                continue;
            }
            assertTrue(seen.contains(c), "missing default pattern for category " + c);
        }
    }

    @Test
    void matchesHeadlineSecretTypes() {
        PatternRegistry r = new PatternRegistry(DefaultPatterns.load());
        Scanner s = new Scanner(r, 1_000_000);

        String awsKey = "AKIAIOSFODNN7EXAMPLE";
        String googleKey = "AIzaSyA1234567890abcdefghijklmnopqrstuv";
        String jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.c2lnbmF0dXJlX2hlcmU";
        String pem = "-----BEGIN RSA PRIVATE KEY-----";

        assertFindsValueContaining(s, awsKey, Category.API_KEY);
        assertFindsValueContaining(s, googleKey, Category.API_KEY);
        assertFindsValueContaining(s, jwt, Category.API_KEY);
        assertFindsValueContaining(s, pem, Category.SECRET);
    }

    private void assertFindsValueContaining(Scanner s, String sample, Category expected) {
        List<Finding> found = s.scan("prefix " + sample + " suffix", Finding.Source.RESPONSE, "h", "GET", "u");
        boolean ok = found.stream().anyMatch(f ->
                f.getCategory() == expected
                        && f.getValue().length() >= 8
                        && sample.contains(f.getValue()));
        assertTrue(ok, "expected a " + expected + " finding for sample: " + sample + " -> got " + found);
    }
}
