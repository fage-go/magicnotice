package com.zhangshuo.magicnotice.ui.rule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses the whole sentence. Unknown words outside quoted literals are never ignored. */
public final class OneLineRuleParser {
    private static final String CLOCK = "([01]?[0-9]|2[0-3]):([0-5][0-9])";
    private static final String SEPARATOR = "[,，]\\s*";
    private static final Pattern WINDOW = Pattern.compile("^" + CLOCK
            + "\\s*(?:到|至|(?i:to)|[-–])\\s*((?:次日|翌日|(?i:next day))\\s*)?"
            + CLOCK + "\\s*" + SEPARATOR);
    private static final Pattern NOTIFICATION = Pattern.compile(
            "^([\\p{L}\\p{N}][\\p{L}\\p{N} ._+&-]{0,59}?)\\s*(?:的?通知|(?i: notifications?))\\s*");
    private static final String QUOTED = "(?:「([^」]+)」|“([^”]+)”|\"([^\"]+)\")";
    private static final Pattern TEXT = Pattern.compile(
            "^(?:(正文|标题|(?i:body|title))\\s*(?:里|中)?\\s*)?"
            + "(包含|含有|排除|不含|(?i:contains|excludes))\\s*" + QUOTED);
    private static final Pattern COMMON = Pattern.compile("^(?:收到\\s*|只要\\s*)?"
            + "([\\p{L}\\p{N}][\\p{L}\\p{N} ._+&-]{0,42}?)\\s*(?:的?通知)?\\s*[，,]?"
            + "\\s*(?:(正文|标题)\\s*)?(?:里|中)?\\s*(包含|含有|有|不包含|不含|没有|排除)\\s*"
            + "([\\p{L}\\p{N}_ -]{1,36}?)\\s*(?:[，,]\\s*)?(?:就|则)\\s*(.+)$");
    private static final Pattern AND = Pattern.compile("^\\s*(?:并且|并|且|(?i:and\\s+))\\s*");
    private static final Pattern THEN = Pattern.compile("^\\s*(?:[,，]\\s*)?(?:就|则|(?i:then\\s+))\\s*");
    private static final Pattern ACTION_JOIN = Pattern.compile("\\s*(?:[,，]\\s*(?:再|并|然后|(?i:then\\s+))?|"
            + "然后|再|并且|并|(?i:and\\s+))\\s*");
    private static final Pattern SHOCK = Pattern.compile("(?:震动|振动|震)\\s*([一二两三四五六1-6])\\s*(?:下|次)"
            + "|(?i:vibrate)(?:\\s+([1-6])\\s+(?i:times?)|\\s+(?i:once|twice))?");
    private static final Pattern SPEECH = Pattern.compile("(?:播报|念出|读出)(?:通知)?(标题|正文)"
            + "|把(?:通知)?(标题|正文)(?:念出来|读出来)"
            + "|(?i:read (?:the )?(title|body)(?: aloud)?)");
    private static final Pattern SMS_CODE = Pattern.compile("^短信(?:包含)?验证码(?=\\s*[,，就则])"
            + "|^(?i:SMS (?:verification code|OTP))(?=\\s*[,，]|\\s+(?i:then))");
    private static final Pattern DELIVERY = Pattern.compile("^(?:物流通知|快递通知|(?i:delivery notification))"
            + "\\s*(?:包含|含有|(?i:contains))\\s*" + QUOTED);
    private static final Pattern APP_LABEL = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} ._+&-]{0,59}");
    private static final Pattern JOINED_APPS = Pattern.compile("不|或者|和|以及|(?i:\\b(?:and|or|not)\\b)");

    private OneLineRuleParser() { }

    public enum Issue { CONDITIONS, ACTIONS, CONFLICT, RANGE }
    public enum Source { NAMED_APP, SMS, DELIVERY }
    public enum ActionKind { VIBRATE, READ_TITLE, READ_BODY, COPY_BODY }

    public static final class Rejected extends Exception {
        public final Issue issue;

        Rejected(Issue issue) {
            this.issue = issue;
        }
    }

    public static final class TextCondition {
        public final boolean contains;
        public final String literal, scope;

        TextCondition(boolean contains, String literal) { this(contains, literal, "A"); }

        TextCondition(boolean contains, String literal, String scope) {
            this.contains = contains; this.literal = literal; this.scope = scope;
        }
    }

    public static final class Action {
        public final ActionKind kind;
        public final int count;

        Action(ActionKind kind, int count) {
            this.kind = kind;
            this.count = count;
        }
    }

    public static final class Draft {
        public final Source source;
        public final String appLabel;
        public final List<TextCondition> text;
        public final List<Action> actions;
        public final int start;
        public final int end;

        Draft(Source source, String appLabel, List<TextCondition> text, List<Action> actions,
                      int start, int end) {
            this.source = source;
            this.appLabel = appLabel;
            this.text = Collections.unmodifiableList(text);
            this.actions = Collections.unmodifiableList(actions);
            this.start = start;
            this.end = end;
        }
    }

    public static Draft parse(String input) throws Rejected {
        String remaining = input.trim();
        if (remaining.length() > 350) throw new Rejected(Issue.RANGE);
        remaining = remaining.replaceFirst("[。.!！]$", "").trim()
                .replaceFirst("^(?:收到|只要)\\s*", "")
                .replaceFirst("通知\\s*[,，]\\s*(?=(正文|标题|包含|含有|排除|不含))", "通知 ");
        Matcher common = COMMON.matcher(remaining);
        if (common.matches() && !JOINED_APPS.matcher(common.group(1)).find()
                && !common.group(4).matches(".*(?:或|而且|并且|同时|不含|排除|没有|全部|否则|但是|才|以及).*")) {
            String app = common.group(1).trim();
            String op = common.group(3);
            String lit = common.group(4).trim();
            if (lit.isEmpty() || app.isEmpty()) throw new Rejected(Issue.CONDITIONS);
            boolean positive = op.matches("包含|含有|有");
            return new Draft(Source.NAMED_APP, app,
                    Collections.singletonList(new TextCondition(positive, lit, scope(common.group(2)))),
                    parseActions(common.group(5)), -1, -1);
        }
        int start = -1;
        int end = -1;
        Matcher time = WINDOW.matcher(remaining);
        if (time.find()) {
            start = minute(time, 1, 2);
            end = minute(time, 4, 5);
            if (start == 0 || start == end || start == end + 1
                    || (time.group(3) != null && start < end)) {
                throw new Rejected(Issue.RANGE);
            }
            remaining = remaining.substring(time.end());
        }

        Source source;
        String label = "";
        List<TextCondition> conditions = new ArrayList<>();
        Matcher sms = SMS_CODE.matcher(remaining);
        Matcher delivery = DELIVERY.matcher(remaining);
        if (sms.find()) {
            source = Source.SMS;
            conditions.add(new TextCondition(true, remaining.startsWith("短信") ? "验证码"
                    : sms.group().regionMatches(true, 4, "OTP", 0, 3) ? "OTP" : "verification code"));
            remaining = remaining.substring(sms.end());
        } else if (delivery.find()) {
            source = Source.DELIVERY;
            conditions.add(new TextCondition(true, literal(delivery, 1)));
            remaining = remaining.substring(delivery.end());
        } else {
            Matcher app = NOTIFICATION.matcher(remaining);
            if (!app.find() || !APP_LABEL.matcher(app.group(1)).matches()
                    || JOINED_APPS.matcher(app.group(1)).find()) {
                throw new Rejected(Issue.CONDITIONS);
            }
            label = app.group(1).trim();
            source = label.matches("短信|(?i:SMS)") ? Source.SMS : Source.NAMED_APP;
            remaining = remaining.substring(app.end());
        }

        Matcher text = TEXT.matcher(remaining);
        while (text.lookingAt()) {
            boolean contains = !text.group(2).matches("排除|不含|(?i:excludes)");
            String literal = literal(text, 3);
            String field = text.group(1) == null && !conditions.isEmpty()
                    ? conditions.get(conditions.size() - 1).scope : scope(text.group(1));
            for (TextCondition previous : conditions) {
                if (previous.scope.equals(field) && previous.contains != contains
                        && (contains ? literal.contains(previous.literal) : previous.literal.contains(literal))) {
                    throw new Rejected(Issue.CONFLICT);
                }
            }
            conditions.add(new TextCondition(contains, literal, field));
            remaining = remaining.substring(text.end());
            Matcher and = AND.matcher(remaining);
            if (!and.find()) break;
            remaining = remaining.substring(and.end());
            text = TEXT.matcher(remaining);
            if (!text.lookingAt()) throw new Rejected(Issue.CONDITIONS);
        }
        if (conditions.isEmpty()) throw new Rejected(Issue.CONDITIONS);

        Matcher then = THEN.matcher(remaining);
        if (!then.find()) {
            throw new Rejected(remaining.trim().isEmpty() ? Issue.ACTIONS : Issue.CONDITIONS);
        }
        return new Draft(source, label, conditions, parseActions(remaining.substring(then.end())), start, end);
    }

    static List<Action> parseActions(String text) throws Rejected {
        String[] actionTexts = ACTION_JOIN.split(text.trim(), -1);
        List<Action> actions = new ArrayList<>();
        for (String actionText : actionTexts) {
            Action action = parseAction(actionText.trim());
            for (Action previous : actions) {
                boolean bothSpeech = isSpeech(previous.kind) && isSpeech(action.kind);
                if (previous.kind == action.kind || bothSpeech) throw new Rejected(Issue.CONFLICT);
            }
            actions.add(action);
        }
        return actions;
    }

    static String scope(String s) {
        return "正文".equals(s) || "body".equalsIgnoreCase(s) ? "C"
                : "标题".equals(s) || "title".equalsIgnoreCase(s) ? "T" : "A";
    }

    static Action parseAction(String input) throws Rejected {
        if (input.matches("震一下|震动一下|振动一下|震动|振动")) return new Action(ActionKind.VIBRATE, 1);
        Matcher shock = SHOCK.matcher(input);
        if (shock.matches()) {
            String count = shock.group(1);
            int repeats = 1;
            if (count != null) {
                int chinese = "一二三四五六".indexOf(count);
                repeats = chinese >= 0 ? chinese + 1 : "两".equals(count) ? 2 : Integer.parseInt(count);
            } else if (shock.group(2) != null) {
                repeats = Integer.parseInt(shock.group(2));
            } else if (input.toLowerCase(java.util.Locale.ROOT).endsWith("twice")) {
                repeats = 2;
            }
            return new Action(ActionKind.VIBRATE, repeats);
        }
        Matcher speech = SPEECH.matcher(input);
        if (speech.matches()) {
            String field = literal(speech, 1);
            return new Action(field.matches("标题|(?i:title)") ? ActionKind.READ_TITLE : ActionKind.READ_BODY, 0);
        }
        if (input.matches("复制(?:通知)?正文|(?i:copy (?:the )?body)")) {
            return new Action(ActionKind.COPY_BODY, 0);
        }
        throw new Rejected(Issue.ACTIONS);
    }

    private static boolean isSpeech(ActionKind kind) {
        return kind == ActionKind.READ_TITLE || kind == ActionKind.READ_BODY;
    }

    private static int minute(Matcher matcher, int hour, int minute) {
        return Integer.parseInt(matcher.group(hour)) * 60 + Integer.parseInt(matcher.group(minute));
    }

    private static String literal(Matcher match, int group) throws Rejected {
        for (int index = group; index < group + 3; index++) {
            String value = match.group(index);
            if (value != null && !value.trim().isEmpty() && !value.matches("(?s).*\\p{Cntrl}.*")) return value;
        }
        throw new Rejected(Issue.CONDITIONS);
    }
}
