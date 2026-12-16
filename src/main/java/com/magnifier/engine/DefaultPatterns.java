package com.magnifier.engine;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Loads the curated set of built-in detection patterns from the bundled resource. */
public final class DefaultPatterns {

    private static final String RESOURCE = "/default-patterns.json";

    private DefaultPatterns() {
    }

    /** Raw shape of an entry in default-patterns.json. */
    private static final class Entry {
        String name;
        Category category;
        String regex;
        Confidence confidence;
        boolean enabled;
    }

    public static List<DetectionPattern> load() {
        try (InputStream in = DefaultPatterns.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + RESOURCE);
            }
            Type listType = new TypeToken<List<Entry>>() {}.getType();
            List<Entry> entries = new Gson().fromJson(
                    new InputStreamReader(in, StandardCharsets.UTF_8), listType);
            List<DetectionPattern> patterns = new ArrayList<>();
            for (Entry e : entries) {
                patterns.add(new DetectionPattern(e.name, e.category, e.regex, e.confidence, e.enabled, true));
            }
            return patterns;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load default patterns", e);
        }
    }
}
