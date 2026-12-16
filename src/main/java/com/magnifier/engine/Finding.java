package com.magnifier.engine;

/** A single sensitive-information hit extracted from a request or response. */
public class Finding {

    public enum Source {
        REQUEST,
        RESPONSE
    }

    private final Category category;
    private final String value;
    private final String patternName;
    private final Confidence confidence;
    private final Source source;
    private final String host;
    private final String method;
    private final String url;
    private int count;

    public Finding(Category category, String value, String patternName, Confidence confidence,
                   Source source, String host, String method, String url) {
        this.category = category;
        this.value = value;
        this.patternName = patternName;
        this.confidence = confidence;
        this.source = source;
        this.host = host;
        this.method = method;
        this.url = url;
        this.count = 1;
    }

    public Category getCategory() {
        return category;
    }

    public String getValue() {
        return value;
    }

    public String getPatternName() {
        return patternName;
    }

    public Confidence getConfidence() {
        return confidence;
    }

    public Source getSource() {
        return source;
    }

    public String getHost() {
        return host;
    }

    public String getMethod() {
        return method;
    }

    public String getUrl() {
        return url;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public void incrementCount() {
        this.count++;
    }

    /** Identity for deduplication: category + value + source. */
    public String dedupKey() {
        return category + "|" + value + "|" + source;
    }
}
