import com.google.gson.Gson;
import com.zhangshuo.magicnotice.ui.model.behavior.BroadcastBehaviorModel;
import com.zhangshuo.magicnotice.ui.model.behavior.ConditionalSpeech;

public final class InlineSpeechCheck {
    private static final Gson gson = new Gson();
    private static void expect(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    private static void legacy(String json, String expected) {
        BroadcastBehaviorModel m = gson.fromJson(json, BroadcastBehaviorModel.class);
        expect(expected, m.renderSpeech("App", "Title", "Private body"));
        m.initComposerDraft(true);
        m = gson.fromJson(gson.toJson(m), BroadcastBehaviorModel.class);
        expect(expected, m.renderSpeech("App", "Title", "Private body"));
    }
    public static void main(String[] args) {
        legacy("{\"contentType\":2,\"prefix\":\"Before \",\"suffix\":\" done\"}", "Before Title, done");
        legacy("{\"contentType\":0,\"prefix\":\"Only this\"}", "Only this");
        legacy("{\"conditionalSpeech\":true,\"prefix\":\"Ignored\",\"speechRules\":["
                + "{\"keyword\":\"Cancel\",\"phrase\":\"Cancelled\"}]}", "");
        legacy("{\"conditionalSpeech\":true,\"prefix\":\"Ignored\",\"speechRules\":["
                + "{\"keyword\":\"Private\",\"phrase\":\"Cancelled\"}]}", "Cancelled");
        legacy("{\"conditionalSpeech\":true,\"speechFallback\":\"Fallback\",\"prefix\":\"Ignored\"}", "Fallback");
        for (String literal : new String[]{"", "请查收（重要）", "A+B", "价格 [VIP] {1}",
                "https://example.com/", "/tmp/notice/"}) {
            if (ConditionalSpeech.inlinePattern(literal) != null) throw new AssertionError("literal misclassified: " + literal);
        }
        expect("(\\d+)", ConditionalSpeech.inlinePattern("(\\d+)"));
        expect("金额[：:]\\s*(\\d+)", ConditionalSpeech.inlinePattern("金额[：:]\\s*(\\d+)"));
        expect("[0-9]+", ConditionalSpeech.inlinePattern("[0-9]+"));
        expect("(?i)abc", ConditionalSpeech.inlinePattern("(?i)abc"));
        expect("金额", ConditionalSpeech.inlinePattern("/金额/"));
        expect("地址/(.+)", ConditionalSpeech.inlinePattern("regex:地址/(.+)"));
        expect("", ConditionalSpeech.inlinePattern("regex:"));
        if (ConditionalSpeech.validExtraction(ConditionalSpeech.inlinePattern("(\\d+"), ""))
            throw new AssertionError("malformed inline expression accepted");
        expect("286", ConditionalSpeech.extract(ConditionalSpeech.inlinePattern("金额[：:]\\s*(\\d+)"), "", "金额：286 元"));
        BroadcastBehaviorModel fresh = BroadcastBehaviorModel.getDefault();
        fresh.initComposerDraft(false);
        expect("Title，Body", fresh.renderSpeech("App", "Title", "Body"));
        if (fresh.opensAdvancedSpeech()) throw new AssertionError("new rule defaults to Advanced");
        fresh.setSpeechTab(false, 1 | 4);
        expect("App，Body", fresh.renderSpeech("App", "Title", "Body"));
        fresh.setSpeechTab(false, 0);
        expect("", fresh.renderSpeech("App", "Title", "Body"));
        fresh.setSpeechTab(true, 1 | 4);
        expect("Title，Body", fresh.renderSpeech("App", "Title", "Body"));
        fresh.setPrefix("飞书提醒");
        fresh.setSuffix("请查看");
        fresh.setSpeechMode(ConditionalSpeech.TEXT);
        fresh.setSpeechText("新审批");
        expect("飞书提醒，新审批，请查看", fresh.renderSpeech("App", null, "Private body"));
        fresh.setSpeechMode(ConditionalSpeech.REGEX);
        fresh.setSpeechPattern("(\\d+(?:\\.\\d{1,2})?)\\s*元");
        fresh.setSpeechText("金额 {1} 元");
        expect("飞书提醒，金额 286.25 元，请查看", fresh.renderSpeech("App", "Title", "报销 286.25 元"));
        expect("", fresh.renderSpeech("App", "Title", "金额未填写"));
        fresh.setSpeechPatternTitle(true);
        expect("", fresh.renderSpeech("App", "Title", "报销 286.25 元"));
        expect("飞书提醒，金额 20 元，请查看", fresh.renderSpeech("App", "20 元", "Private body"));
        fresh.setSpeechPatternTitle(false);
        ConditionalSpeech.Rule cancel = new ConditionalSpeech.Rule();
        cancel.setKeyword("审批已取消");
        cancel.setPhrase("这条审批已取消");
        fresh.getSpeechRules().add(cancel);
        expect("飞书提醒，这条审批已取消，请查看", fresh.renderSpeech("App", null, "审批已取消，报销 286 元"));
        fresh.setSpeechTab(false, 1 | 2);
        BroadcastBehaviorModel reopened = gson.fromJson(gson.toJson(fresh), BroadcastBehaviorModel.class);
        expect("飞书提醒，App，Title，请查看", reopened.renderSpeech("App", "Title", "审批已取消，报销 286 元"));
        if (reopened.opensAdvancedSpeech() || reopened.getSpeechRules().size() != 1) {
            throw new AssertionError("normal mode discarded advanced rules or restored the wrong tab");
        }
        reopened.setSpeechTab(true, 1 | 2);
        expect("飞书提醒，这条审批已取消，请查看", reopened.renderSpeech("App", null, "审批已取消"));
        BroadcastBehaviorModel old = gson.fromJson("{\"contentType\":0,\"prefix\":\"Only this\"}", BroadcastBehaviorModel.class);
        old.initComposerDraft(true);
        old.setSpeechTab(false, old.getSpeechFields());
        expect("Only this", old.renderSpeech("App", "Title", "Body"));
        expect("286", ConditionalSpeech.extract("(\\d+) 元", "", "金额 286 元"));
        expect("", ConditionalSpeech.extract("(\\d+)? 元", "金额 {1} 元", "无金额 元"));
        expect("", ConditionalSpeech.extract("()", "前 {1} 后", "无值"));
        if (ConditionalSpeech.validExtraction("(?<=金额)\\d+", "{1}")) throw new AssertionError("lookbehind accepted");
        if (ConditionalSpeech.validExtraction("(\\d+)", "{2}")) throw new AssertionError("missing slot accepted");
        if (!ConditionalSpeech.validExtraction("(\\d+)", "共 {1} 元")) throw new AssertionError("valid expression rejected");
        BroadcastBehaviorModel dual = BroadcastBehaviorModel.getDefault();
        dual.initComposerDraft(false);
        dual.setSpeechTab(true, 6);
        dual.setPrefix("快递");
        dual.setSpeechMode(ConditionalSpeech.TEXT);
        dual.setSpeechText("未触发");
        ConditionalSpeech.Rule parcel = new ConditionalSpeech.Rule();
        parcel.setMatchRegex(true);
        parcel.setKeyword("已(?:存放|签收)");
        parcel.setPhraseInput("regex:取件码[：:]\\s*(\\d{6})");
        dual.getSpeechRules().add(parcel);
        expect("快递，123456", dual.renderSpeech("App", "标题", "包裹已存放，取件码：123456"));
        expect("", dual.renderSpeech("App", "标题", "已签收但没有取件码"));
        expect("快递，未触发", dual.renderSpeech("App", "已存放", "取件码：123456"));
        parcel.setMatchTitle(true);
        parcel.setKeyword("包裹[0-9]");
        parcel.setPhraseInput("(\\d+)");
        dual = gson.fromJson(gson.toJson(dual), BroadcastBehaviorModel.class);
        expect("快递，17", dual.renderSpeech("App", "包裹17", "不提取 88"));
        parcel = dual.getSpeechRules().get(0);
        parcel.setKeyword("[");
        expect("快递，未触发", dual.renderSpeech("App", "[", "正文"));
        parcel.setMatchRegex(false);
        parcel.setKeyword("A+B");
        parcel.setPhrase("regex:(\\d+)");
        expect("快递，regex:(\\d+)", dual.renderSpeech("App", "a+b", "正文"));
        expect("快递，未触发", dual.renderSpeech("App", "AAAB", "正文"));
        System.out.println("InlineSpeech passed: old JSON upgrades, plain and regex, no leak on missing match, conditional priority");
    }
}
