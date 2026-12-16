package com.magnifier;

import com.magnifier.engine.Finding;
import com.magnifier.engine.PatternRegistry;
import com.magnifier.engine.ScanConfig;
import com.magnifier.engine.Scanner;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Montoya-free analysis core. Scans request and response text with the shared
 * {@link PatternRegistry}, accumulating deduplicated {@link Finding}s keyed by their
 * {@link Finding#dedupKey()}. Thread-safe so the context menu and the passive handler
 * can submit work from background threads.
 */
public class AnalysisService {

    private final PatternRegistry registry;
    private final ScanConfig config;
    private final Map<String, Finding> findings = new LinkedHashMap<>();

    public AnalysisService(PatternRegistry registry, ScanConfig config) {
        this.registry = registry;
        this.config = config;
    }

    /**
     * Scans {@code requestText} (as REQUEST) and {@code responseText} (as RESPONSE),
     * merges the hits into the accumulated set, and returns a snapshot of all findings.
     */
    public synchronized List<Finding> analyze(String requestText, String responseText,
                                              String host, String method, String url) {
        Scanner scanner = new Scanner(registry, config.getMaxInputChars());
        merge(scanner.scan(requestText, Finding.Source.REQUEST, host, method, url));
        merge(scanner.scan(responseText, Finding.Source.RESPONSE, host, method, url));
        return snapshot();
    }

    private void merge(List<Finding> fresh) {
        for (Finding f : fresh) {
            Finding existing = findings.get(f.dedupKey());
            if (existing == null) {
                findings.put(f.dedupKey(), f);
            } else {
                existing.setCount(existing.getCount() + f.getCount());
            }
        }
    }

    public synchronized List<Finding> getFindings() {
        return snapshot();
    }

    /** Replaces the accumulated findings (used when loading persisted state). */
    public synchronized void setFindings(List<Finding> loaded) {
        findings.clear();
        if (loaded != null) {
            for (Finding f : loaded) {
                findings.put(f.dedupKey(), f);
            }
        }
    }

    public synchronized void clear() {
        findings.clear();
    }

    private List<Finding> snapshot() {
        return new ArrayList<>(findings.values());
    }
}
