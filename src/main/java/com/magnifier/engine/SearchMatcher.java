package com.magnifier.engine;

import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Compiles a search-bar query into a reusable, case-insensitive predicate over strings.
 *
 * <ul>
 *   <li>Empty / blank query: valid, matches everything.</li>
 *   <li>Glob mode ({@code regexMode == false}): if the query contains {@code *} or {@code ?},
 *       it is treated as a whole-field glob ({@code *}→any run, {@code ?}→one char, every other
 *       character literal); otherwise it is a plain substring ("contains") match.</li>
 *   <li>Regex mode ({@code regexMode == true}): the query is compiled as a regular expression
 *       and matched partially ({@code find}). An invalid regex makes {@link #isValid()} false
 *       and {@link #matches(String)} always false.</li>
 * </ul>
 */
public final class SearchMatcher {

    private enum Kind { EVERYTHING, CONTAINS, REGEX, INVALID }

    private final Kind kind;
    private final String needleLower; // for CONTAINS
    private final Pattern pattern;     // for REGEX (and compiled glob)

    private SearchMatcher(Kind kind, String needleLower, Pattern pattern) {
        this.kind = kind;
        this.needleLower = needleLower;
        this.pattern = pattern;
    }

    public static SearchMatcher compile(String query, boolean regexMode) {
        if (query == null || query.isBlank()) {
            return new SearchMatcher(Kind.EVERYTHING, null, null);
        }
        if (regexMode) {
            try {
                Pattern p = Pattern.compile(query, Pattern.CASE_INSENSITIVE);
                return new SearchMatcher(Kind.REGEX, null, p);
            } catch (PatternSyntaxException e) {
                return new SearchMatcher(Kind.INVALID, null, null);
            }
        }
        if (query.indexOf('*') >= 0 || query.indexOf('?') >= 0) {
            Pattern p = Pattern.compile("^" + globToRegex(query) + "$",
                    Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
            return new SearchMatcher(Kind.REGEX, null, p);
        }
        return new SearchMatcher(Kind.CONTAINS, query.toLowerCase(Locale.ROOT), null);
    }

    public boolean isValid() {
        return kind != Kind.INVALID;
    }

    public boolean matches(String field) {
        if (field == null) {
            return false;
        }
        return switch (kind) {
            case EVERYTHING -> true;
            case INVALID -> false;
            case CONTAINS -> field.toLowerCase(Locale.ROOT).contains(needleLower);
            case REGEX -> pattern.matcher(field).find();
        };
    }

    /** Translates a glob (only {@code *} and {@code ?} are special) into a regex body. */
    private static String globToRegex(String glob) {
        StringBuilder sb = new StringBuilder();
        StringBuilder literal = new StringBuilder();
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            if (c == '*' || c == '?') {
                if (literal.length() > 0) {
                    sb.append(Pattern.quote(literal.toString()));
                    literal.setLength(0);
                }
                sb.append(c == '*' ? ".*" : ".");
            } else {
                literal.append(c);
            }
        }
        if (literal.length() > 0) {
            sb.append(Pattern.quote(literal.toString()));
        }
        return sb.toString();
    }
}
