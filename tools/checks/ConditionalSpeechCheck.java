import com.zhangshuo.magicnotice.ui.model.behavior.ConditionalSpeech;
import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;

public final class ConditionalSpeechCheck {
    private static ConditionalSpeech.Rule rule(boolean title, String keyword, String text) {
        ConditionalSpeech.Rule r = new ConditionalSpeech.Rule();
        r.setMatchTitle(title);
        r.setKeyword(keyword);
        r.setPhrase(text);
        return r;
    }

    private static void expect(Object want, Object got) {
        if (!Objects.equals(want, got)) throw new AssertionError("expected " + want + ", got " + got);
    }

    public static void main(String[] args) {
        ConditionalSpeech.Rule cancel = rule(false, "审批已取消", "有一条审批已取消");
        ConditionalSpeech.Rule pending = rule(false, " 待审批　", "飞书有一条待办，请处理");
        ConditionalSpeech.Rule title = rule(true, "Urgent", "请立即处理");
        ConditionalSpeech.Result both = ConditionalSpeech.render(Arrays.asList(cancel, pending), "",
                "提醒", "原本待审批，审批已取消");
        expect("有一条审批已取消", both.text);
        expect(0, both.matchedIndex);
        expect("飞书有一条待办，请处理", ConditionalSpeech.render(Arrays.asList(pending, cancel), "",
                "提醒", "原本待审批，审批已取消").text);
        expect("请立即处理", ConditionalSpeech.render(Collections.singletonList(title), "",
                "URGENT", "irrelevant").text);
        expect("", ConditionalSpeech.render(Collections.singletonList(title), "", null, "URGENT").text);
        expect("", ConditionalSpeech.render(Arrays.asList(null, rule(false, "　", "不可播报")),
                null, "匹配不应该读标题", "敏感验证码").text);
        expect("新通知", ConditionalSpeech.render(Arrays.asList(cancel, pending), " 新通知　",
                "提醒", "验证码 1234").text);
        expect(-1, ConditionalSpeech.render(Arrays.asList(cancel, pending), "", "审批已取消", null).matchedIndex);
        expect("稍后处理", ConditionalSpeech.render(Arrays.asList(rule(false, "待审批", " "),
                rule(false, "待审批", "稍后处理")), "", "", "待审批").text);
        expect("开头应用,标题,正文结尾", ConditionalSpeech.legacy(7, "开头", "结尾", "应用", "标题", "正文"));
        expect("标题,正文", ConditionalSpeech.legacy(6, null, null, "应用", "标题", "正文"));
        expect("固定句", ConditionalSpeech.legacy(0, "固定句", "", "应用", "标题", "正文"));
        expect("", ConditionalSpeech.legacy(0, null, null, null, null, null));
        System.out.println("ConditionalSpeech passed: matching order, literal phrases, title/body, fallback, empty and legacy.");
    }
}
