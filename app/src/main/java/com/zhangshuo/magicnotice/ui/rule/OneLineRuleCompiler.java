package com.zhangshuo.magicnotice.ui.rule;

import android.content.res.AssetManager;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts supported semantic slots, without silently discarding out-of-scope clauses. */
final class OneLineRuleCompiler {
    private static final Pattern JOIN = Pattern.compile("^[\\s，,]*(?:就|则|便|的话，就|时就)\\s*");
    private static final Pattern APP_TEXT_PREFIX = Pattern.compile("^[\\s，,]*(?:的?通知|消息)?[\\s，,]*(标题|正文)?(?:里|中)?[\\s，,]*(包含|含有|不包含|不含|没有|有|排除)[\\s「“\"]*$");
    private static final Pattern TERMINAL = Pattern.compile("[。.!！]$");
    private OneLineRuleCompiler() {}

    static OneLineRuleParser.Draft compile(AssetManager assets, String input) throws OneLineRuleParser.Rejected {
        String text = TERMINAL.matcher(input.trim()).replaceFirst("");
        OneLineRuleParser.Rejected original;
        try { return OneLineRuleParser.parse(text); }
        catch (OneLineRuleParser.Rejected bad) { original = bad; }
        if (text.isEmpty() || text.length() > 350 || original.issue == OneLineRuleParser.Issue.CONFLICT
                || original.issue == OneLineRuleParser.Issue.RANGE) throw original;
        OneLineCrf.Pair slots;
        try { slots = OneLineCrf.analyze(assets, text); }
        catch (Exception bad) { throw original; }
        OneLineRuleParser.Draft draft = map(text, slots);
        if (draft == null) throw original;
        return draft;
    }

    // Pass only alternatives whose significant gaps are completely accounted for.
    private static OneLineRuleParser.Draft map(String text, OneLineCrf.Pair slots) throws OneLineRuleParser.Rejected {
        OneLineCrf.Span app = one(slots.triggers, "C_APP");
        OneLineCrf.Span term = one(slots.triggers, "C_TERM");
        if (app == null || term == null || app.end >= term.start) return null;
        if (!text.substring(0, app.start).matches("\\s*(?:收到|只要|当|如果|每当)?\\s*")
                || !app.value.matches("[\\p{L}\\p{N} ._+-]{1,42}")
                || app.value.matches(".*(?:或者|或者是|或是|以及|都|和|除了).*")
                || !term.value.matches("[\\p{L}\\p{N} _-]{1,36}")) return null;
        for (OneLineCrf.Span s : slots.triggers) {
            if (!s.label.matches("C_APP|C_TERM|C_SCOPE|C_CONTAINS|C_NOT|C_AND")) return null;
        }
        Matcher prefix = APP_TEXT_PREFIX.matcher(text.substring(app.end, term.start));
        if (!prefix.matches()) return null;
        String rest = text.substring(term.end).replaceFirst("^[」”\"]", "");
        Matcher join = JOIN.matcher(rest);
        if (!join.find()) return null;
        String actionText = rest.substring(join.end());
        List<OneLineRuleParser.Action> actions = OneLineRuleParser.parseActions(actionText);
        // The predicted action types must agree; textual action validation also retains repeats.
        for (OneLineRuleParser.Action action : actions) {
            String key = action.kind == OneLineRuleParser.ActionKind.VIBRATE ? "A_SHAKE"
                    : action.kind == OneLineRuleParser.ActionKind.COPY_BODY ? "A_COPY" : "A_SPEECH";
            if (one(slots.actions, key) == null) return null;
        }
        boolean positive = prefix.group(2).matches("包含|含有|有");
        return new OneLineRuleParser.Draft(OneLineRuleParser.Source.NAMED_APP, app.value,
                Collections.singletonList(new OneLineRuleParser.TextCondition(positive, term.value,
                        OneLineRuleParser.scope(prefix.group(1)))), actions, -1, -1);
    }

    private static OneLineCrf.Span one(List<OneLineCrf.Span> spans, String label) {
        OneLineCrf.Span only = null;
        for (OneLineCrf.Span span : spans) if (label.equals(span.label)) {
            if (only != null) return null;
            only = span;
        }
        return only;
    }
}
