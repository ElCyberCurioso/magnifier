package com.magnifier.persist;

import com.magnifier.engine.DetectionPattern;
import com.magnifier.engine.Finding;
import com.magnifier.engine.ScanConfig;

import java.util.ArrayList;
import java.util.List;

/** The full persisted state of the extension: patterns, findings, and config. */
public class MagnifierState {

    private List<DetectionPattern> patterns = new ArrayList<>();
    private List<Finding> findings = new ArrayList<>();
    private ScanConfig config = new ScanConfig();

    public List<DetectionPattern> getPatterns() {
        return patterns;
    }

    public List<Finding> getFindings() {
        return findings;
    }

    public ScanConfig getConfig() {
        return config;
    }

    public void setPatterns(List<DetectionPattern> patterns) {
        this.patterns = patterns;
    }

    public void setFindings(List<Finding> findings) {
        this.findings = findings;
    }

    public void setConfig(ScanConfig config) {
        this.config = config;
    }
}
