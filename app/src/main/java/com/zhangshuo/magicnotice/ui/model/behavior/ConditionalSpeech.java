package com.zhangshuo.magicnotice.ui.model.behavior;

import com.google.re2j.Matcher;
import com.google.re2j.Pattern;
import com.google.re2j.PatternSyntaxException;

import java.util.List;
import java.util.Locale;

/** Pure text selection shared by the editor preview and delivery. */
public final class ConditionalSpeech {
    public static final String FULL = "full";
    public static final String TEXT = "text";
    public static final String REGEX = "regex";
    public static final String SILENT = "silent";
    public static final String LEGACY = "legacy";
    private static final int MAX_PATTERN = 256;
    private static final int MAX_SOURCE = 16_384;
    private static final Pattern SLOT = Pattern.compile("\\{([0-9]{1,2})\\}");

    private ConditionalSpeech() {}

    public static final class Rule {
        private boolean matchTitle;
        private String keyword = "";
        private String phrase = "";
        private Boolean matchRegex;
        private Boolean phraseRegex;

        public boolean isMatchTitle() { return matchTitle; }
        public void setMatchTitle(boolean value) { matchTitle = value; }
        public String getKeyword() { return clean(keyword); }
        public void setKeyword(String value) { keyword = value; }
        public String getPhrase() { return clean(phrase); }
        public void setPhrase(String value) { phrase = value; phraseRegex = null; }
        public boolean isMatchRegex() { return Boolean.TRUE.equals(matchRegex); }
        public void setMatchRegex(boolean value) { matchRegex = value ? Boolean.TRUE : null; }
        public String getPhrasePattern() {
            return Boolean.TRUE.equals(phraseRegex) ? inlinePattern(getPhrase()) : null;
        }
        public void setPhraseInput(String value) {
            phrase = value;
            phraseRegex = inlinePattern(value) != null ? Boolean.TRUE : null;
        }
    }

    public static final class Result {
        public final int matchedIndex;
        public final String text;

        Result(int matchedIndex, String text) {
            this.matchedIndex = matchedIndex;
            this.text = text;
        }
    }

    public static Result render(List<Rule> rules, String fallback, String title, String body) {
        String titleLower = clean(title).toLowerCase(Locale.ROOT);
        String bodyLower = clean(body).toLowerCase(Locale.ROOT);
        if (rules != null) {
            for (int i = 0; i < rules.size(); i++) {
                Rule rule = rules.get(i);
                if (rule == null || rule.getKeyword().isEmpty() || rule.getPhrase().isEmpty()) continue;
                String source = rule.isMatchTitle() ? title : body;
                boolean matches = rule.isMatchRegex()
                        ? matchesRegex(rule.getKeyword(), source)
                        : (rule.isMatchTitle() ? titleLower : bodyLower).contains(rule.getKeyword().toLowerCase(Locale.ROOT));
                if (matches) {
                    String pattern = rule.getPhrasePattern();
                    return new Result(i, pattern == null ? rule.getPhrase() : extract(pattern, "", source));
                }
            }
        }
        return new Result(-1, clean(fallback));
    }

    /** Ordinary sentences stay literal. An explicit regex: prefix resolves ambiguous patterns. */
    public static String inlinePattern(String input) {
        String value = clean(input);
        if (value.startsWith("regex:")) return value.substring(6);
        if (value.length() > 2 && value.charAt(0) == '/' && value.endsWith("/")
                && value.indexOf('/', 1) == value.length() - 1) {
            return value.substring(1, value.length() - 1);
        }
        // Pick only clear regex forms. Parentheses, braces, dots and + are common in prose.
        if (SPEECH_REGEX_ESCAPE.matcher(value).find() || SPEECH_REGEX_STRUCTURE.matcher(value).find()) {
            return value;
        }
        return null;
    }

    private static final Pattern SPEECH_REGEX_ESCAPE = Pattern.compile(
            "\\\\[dDsSwWbB][+*?{)]|\\(\\?[iUsm:-]|\\\\[dDsSwW][+*?]?$");
    private static final Pattern SPEECH_REGEX_STRUCTURE = Pattern.compile(
            "\\[(?:[0-9a-zA-Z]-[0-9a-zA-Z]|\\^[^\\]\\r\\n]+)\\][+*?{)]?|\\(\\.([+*])\\)|^\\^.+\\$$");

    private static boolean matchesRegex(String pattern, String source) {
        if (pattern.length() > MAX_PATTERN || source == null || source.isEmpty() || source.length() > MAX_SOURCE) {
            return false;
        }
        try {
            return Pattern.compile(pattern).matcher(source).find();
        } catch (PatternSyntaxException error) {
            return false;
        }
    }

    public static boolean validExtraction(String pattern, String template) {
        if (clean(pattern).isEmpty() || pattern.length() > MAX_PATTERN) return false;
        try {
            int groups = Pattern.compile(pattern).matcher("").groupCount();
            Matcher slots = SLOT.matcher(clean(template));
            while (slots.find()) if (Integer.parseInt(slots.group(1)) > groups) return false;
            return true;
        } catch (PatternSyntaxException error) {
            return false;
        }
    }

    public static String extract(String pattern, String template, String source) {
        if (pattern == null || pattern.isEmpty() || pattern.length() > MAX_PATTERN
                || source == null || source.isEmpty() || source.length() > MAX_SOURCE) return "";
        try {
            Matcher found = Pattern.compile(pattern).matcher(source);
            if (!found.find() || clean(found.group(0)).isEmpty()) return "";
            String format = clean(template);
            if (format.isEmpty()) {
                return clean(found.group(found.groupCount() > 0 ? 1 : 0));
            }
            Matcher slots = SLOT.matcher(format);
            StringBuilder result = new StringBuilder();
            int cursor = 0;
            while (slots.find()) {
                int n = Integer.parseInt(slots.group(1));
                if (n > found.groupCount()) return "";
                String piece = clean(found.group(n));
                if (piece.isEmpty()) return "";
                result.append(format, cursor, slots.start()).append(piece);
                cursor = slots.end();
            }
            return clean(result.append(format.substring(cursor)).toString());
        } catch (PatternSyntaxException error) {
            return "";
        }
    }

    public static String join(String delimiter, String... parts) {
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            String text = clean(part);
            if (text.isEmpty()) continue;
            if (result.length() != 0) result.append(delimiter);
            result.append(text);
        }
        return result.toString();
    }

    public static String legacy(int fields, String prefix, String suffix, String app, String title, String body) {
        StringBuilder text = new StringBuilder();
        if (prefix != null) text.append(prefix);
        if ((fields & 1) != 0) text.append(app).append(',');
        if ((fields & 2) != 0) text.append(title).append(',');
        if ((fields & 4) != 0) text.append(body);
        if (suffix != null) text.append(suffix);
        return text.toString();
    }

    public static String clean(String text) {
        if (text == null) return "";
        int first = 0, last = text.length();
        while (first < last && (Character.isWhitespace(text.charAt(first)) || Character.isSpaceChar(text.charAt(first)))) first++;
        while (last > first && (Character.isWhitespace(text.charAt(last - 1)) || Character.isSpaceChar(text.charAt(last - 1)))) last--;
        return text.substring(first, last);
    }
}
