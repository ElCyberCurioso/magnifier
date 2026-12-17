package com.magnifier;

import com.magnifier.engine.Category;
import com.magnifier.engine.DefaultPatterns;
import com.magnifier.engine.Finding;
import com.magnifier.engine.PatternRegistry;
import com.magnifier.engine.ScanConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MagnifierServiceTest {

    private static final String AWS = "AKIAIOSFODNN7EXAMPLE";
    private static final String JWT = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.c2lnbmF0dXJlX2hlcmU";

    private AnalysisService service() {
        return new AnalysisService(new PatternRegistry(DefaultPatterns.load()), new ScanConfig());
    }

    @Test
    void tagsRequestAndResponseFindingsBySource() {
        AnalysisService svc = service();
        String req = "GET /app?token=" + AWS + " HTTP/1.1\r\nHost: h\r\n\r\n";
        String resp = "HTTP/1.1 200 OK\r\n\r\nvar t = \"" + JWT + "\";";

        List<Finding> found = svc.analyze(req, resp, "h", "GET", "https://h/app");

        assertTrue(found.stream().anyMatch(f ->
                f.getSource() == Finding.Source.REQUEST && f.getCategory() == Category.API_KEY
                        && f.getValue().equals(AWS)), "AWS key not found in request");
        assertTrue(found.stream().anyMatch(f ->
                f.getSource() == Finding.Source.RESPONSE && f.getCategory() == Category.API_KEY
                        && f.getValue().equals(JWT)), "JWT not found in response");
    }

    @Test
    void repeatedAnalysisDeduplicatesAndCounts() {
        AnalysisService svc = service();
        String resp = "HTTP/1.1 200 OK\r\n\r\n" + AWS;

        svc.analyze("", resp, "h", "GET", "u");
        List<Finding> after = svc.analyze("", resp, "h", "GET", "u");

        List<Finding> awsHits = after.stream()
                .filter(f -> f.getValue().equals(AWS) && f.getSource() == Finding.Source.RESPONSE)
                .toList();
        assertEquals(1, awsHits.size(), "should be deduplicated to a single finding");
        assertTrue(awsHits.get(0).getCount() >= 2, "count should accumulate across analyses");
    }

    @Test
    void clearEmptiesFindings() {
        AnalysisService svc = service();
        svc.analyze("", "resp " + AWS, "h", "GET", "u");
        assertFalse(svc.getFindings().isEmpty());
        svc.clear();
        assertTrue(svc.getFindings().isEmpty());
    }

    @Test
    void setFindingsSeedsFromPersistedState() {
        AnalysisService svc = service();
        Finding f = new Finding(Category.URL, "https://x/", "Absolute URL",
                com.magnifier.engine.Confidence.LOW, Finding.Source.RESPONSE, "x", "GET", "u");
        svc.setFindings(List.of(f));
        assertEquals(1, svc.getFindings().size());
        // a new identical hit merges instead of duplicating
        svc.analyze("", "see https://x/", "x", "GET", "u");
        long urlCount = svc.getFindings().stream().filter(x -> x.getValue().equals("https://x/")).count();
        assertEquals(1, urlCount);
    }
}
