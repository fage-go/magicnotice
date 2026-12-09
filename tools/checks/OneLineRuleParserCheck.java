package com.zhangshuo.magicnotice.ui.rule;

public final class OneLineRuleParserCheck {
    private static void check(boolean v) { if (!v) throw new AssertionError("Rule parser contract"); }
    public static void main(String[] args) throws Exception {
        OneLineRuleParser.Draft standard = OneLineRuleParser.parse("收到飞书通知，正文包含待审批就震一下");
        check(standard.appLabel.equals("飞书") && standard.text.size()==1);
        check(standard.text.get(0).scope.equals("C") && standard.text.get(0).contains
                && standard.text.get(0).literal.equals("待审批") && standard.actions.get(0).count==1);
        OneLineRuleParser.Draft overnight = OneLineRuleParser.parse(
                "22:00 到次日 07:00，飞书通知包含「待审批」并排除「已审批」，就震两下，再把标题念出来");
        check(overnight.start==1320 && overnight.end==420 && overnight.text.size()==2
                && !overnight.text.get(1).contains && overnight.actions.size()==2);
        check(overnight.actions.get(0).count==2 && overnight.actions.get(1).kind==OneLineRuleParser.ActionKind.READ_TITLE);
        for (String invalid : new String[]{"飞书通知包含「待审批」或者「报销」就震一下",
                "飞书通知包含「待审批」并排除「待审批」就震一下", "飞书通知包含「待审批」就发短信",
                "飞书通知包含「待审批」就震一下，然后删除原通知", "飞书和微信通知包含「待审批」就震一下"}) {
            try { OneLineRuleParser.parse(invalid); throw new AssertionError("Accepted unsupported expression"); }
            catch (OneLineRuleParser.Rejected expected) { }
        }
        System.out.println("One-line rule parser: two positives, five guarded rejections passed");
    }
}
