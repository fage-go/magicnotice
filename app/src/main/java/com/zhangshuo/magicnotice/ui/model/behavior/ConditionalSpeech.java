package com.zhangshuo.magicnotice.ui.model.behavior;

import java.util.List;
import java.util.Locale;

/** Pure text selection shared by the editor preview and delivery. */
public final class ConditionalSpeech {
    private ConditionalSpeech() {}

    public static final class Rule {
        private boolean matchTitle;
        private String keyword = "";
        private String phrase = "";

        public boolean isMatchTitle() { return matchTitle; }
        public void setMatchTitle(boolean value) { matchTitle = value; }
        public String getKeyword() { return clean(keyword); }
        public void setKeyword(String value) { keyword = value; }
        public String getPhrase() { return clean(phrase); }
        public void setPhrase(String value) { phrase = value; }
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
                String source = rule.isMatchTitle() ? titleLower : bodyLower;
                if (source.contains(rule.getKeyword().toLowerCase(Locale.ROOT))) {
                    return new Result(i, rule.getPhrase());
                }
            }
        }
        return new Result(-1, clean(fallback));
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
