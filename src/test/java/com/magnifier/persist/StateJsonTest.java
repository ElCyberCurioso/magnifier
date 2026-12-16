package com.magnifier.persist;

import com.magnifier.engine.Category;
import com.magnifier.engine.Confidence;
import com.magnifier.engine.DetectionPattern;
import com.magnifier.engine.Finding;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StateJsonTest {

    private MagnifierState sampleState() {
        MagnifierState s = new MagnifierState();
        s.getPatterns().add(new DetectionPattern("my-rule", Category.CUSTOM, "foo\\d+", Confidence.HIGH, true, false));
        Finding f1 = new Finding(Category.URL, "https://a/", "Absolute URL", Confidence.LOW,
                Finding.Source.RESPONSE, "a", "GET", "https://a/");
        Finding f2 = new Finding(Category.PII, "x@y.com", "Email Address", Confidence.MEDIUM,
                Finding.Source.REQUEST, "a", "POST", "https://a/login");
        f2.setCount(3);
        s.getFindings().add(f1);
        s.getFindings().add(f2);
        s.getConfig().setPassiveEnabled(true);
        s.getConfig().setMaxInputChars(12345);
        s.getConfig().setMinConfidence(Confidence.MEDIUM);
        return s;
    }

    @Test
    void roundTripPreservesPatternsFindingsAndConfig() {
        MagnifierState back = StateJson.fromJson(StateJson.toJson(sampleState()));

        assertEquals(1, back.getPatterns().size());
        DetectionPattern p = back.getPatterns().get(0);
        assertEquals("my-rule", p.getName());
        assertEquals(Category.CUSTOM, p.getCategory());
        assertEquals("foo\\d+", p.getRegex());
        assertTrue(p.pattern().matcher("foo42").find()); // compiled lazily after deserialization

        assertEquals(2, back.getFindings().size());
        Finding email = back.getFindings().stream()
                .filter(f -> f.getCategory() == Category.PII).findFirst().orElseThrow();
        assertEquals("x@y.com", email.getValue());
        assertEquals(3, email.getCount());
        assertEquals(Finding.Source.REQUEST, email.getSource());

        assertTrue(back.getConfig().isPassiveEnabled());
        assertEquals(12345, back.getConfig().getMaxInputChars());
        assertEquals(Confidence.MEDIUM, back.getConfig().getMinConfidence());
    }

    @Test
    void fromNullReturnsStateWithBuiltInPatterns() {
        MagnifierState s = StateJson.fromJson(null);
        assertNotNull(s);
        assertFalse(s.getPatterns().isEmpty());
        assertTrue(s.getPatterns().stream().anyMatch(DetectionPattern::isBuiltIn));
    }

    @Test
    void fromMalformedReturnsStateWithBuiltInPatterns() {
        MagnifierState s = StateJson.fromJson("{not valid json");
        assertNotNull(s);
        assertFalse(s.getPatterns().isEmpty());
        assertTrue(s.getFindings().isEmpty());
    }

    @Test
    void emptyPersistedPatternsFallBackToBuiltIns() {
        // A state serialized with no patterns should load the built-ins, not stay empty.
        MagnifierState empty = new MagnifierState();
        empty.getPatterns().clear();
        MagnifierState back = StateJson.fromJson(StateJson.toJson(empty));
        assertFalse(back.getPatterns().isEmpty());
    }
}
