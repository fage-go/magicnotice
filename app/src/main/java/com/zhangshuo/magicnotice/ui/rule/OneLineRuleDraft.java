package com.zhangshuo.magicnotice.ui.rule;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Telephony;

import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.ui.model.AppSelectedInfo;
import com.zhangshuo.magicnotice.ui.model.ConfigRuleModel;
import com.zhangshuo.magicnotice.ui.model.behavior.BroadcastBehaviorModel;
import com.zhangshuo.magicnotice.ui.model.behavior.CopyBehaviorModel;
import com.zhangshuo.magicnotice.ui.model.behavior.ShockBehaviorModel;
import com.zhangshuo.magicnotice.ui.model.conditions.AppConditionsModel;
import com.zhangshuo.magicnotice.ui.model.conditions.TimeConditionsModel;
import com.zhangshuo.magicnotice.ui.model.conditions.TxtConditionsModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class OneLineRuleDraft {
    public static final String CREATION_ENTRY = "oneLineRuleCreationEntry";
    public static final String GENERATED_RULE = "oneLineRuleV1";
    public static final String TEST_CONDITIONS = "oneLineRuleTestConditions";
    public static final String TEST_POLICY = "oneLineRuleTestPolicy";

    private OneLineRuleDraft() { }

    public static List<AppSelectedInfo> installedMatches(Context context, OneLineRuleParser.Draft draft) {
        PackageManager pm = context.getPackageManager();
        List<AppSelectedInfo> matches = new ArrayList<>();
        if (draft.source == OneLineRuleParser.Source.SMS) {
            String pkg = Telephony.Sms.getDefaultSmsPackage(context);
            if (isInstalled(context, pkg)) {
                try {
                    matches.add(namedApp(pm, pm.getApplicationInfo(pkg, 0)));
                } catch (PackageManager.NameNotFoundException ignored) {
                    // The app can be removed while the installed-app list is being read.
                }
            }
        } else if (draft.source == OneLineRuleParser.Source.NAMED_APP) {
            matches.addAll(matchesForLabel(context, draft.appLabel));
        }
        matches.sort(Comparator.comparing(AppSelectedInfo::getPackageName));
        return matches;
    }

    static List<AppSelectedInfo> matchesForLabel(Context context, String name) {
        List<AppSelectedInfo> matches = new ArrayList<>();
        PackageManager pm = context.getPackageManager();
        for (ApplicationInfo info : pm.getInstalledApplications(0)) {
            String label = info.loadLabel(pm).toString().trim();
            if (!info.enabled) continue;
            boolean alias = isFeishu(name) && isFeishu(label)
                    || (name.equalsIgnoreCase("微信")||name.equalsIgnoreCase("WeChat")) && info.packageName.equals("com.tencent.mm");
            if (label.equalsIgnoreCase(name) || alias || info.packageName.equals(name))
                matches.add(namedApp(pm,info));
        }
        return matches;
    }

    private static boolean isFeishu(String label) {
        return "飞书".equals(label) || "Feishu".equalsIgnoreCase(label);
    }

    private static AppSelectedInfo namedApp(PackageManager pm, ApplicationInfo info) {
        AppSelectedInfo app = new AppSelectedInfo();
        app.setPackageName(info.packageName);
        app.setName(info.loadLabel(pm).toString());
        return app;
    }

    public static boolean isInstalled(Context context, String packageName) {
        if (packageName == null || packageName.isEmpty()) return false;
        try {
            return context.getPackageManager().getApplicationInfo(packageName, 0).enabled;
        } catch (PackageManager.NameNotFoundException error) {
            return false;
        }
    }

    public static ConfigRuleModel toEditor(Context context, OneLineRuleParser.Draft draft, String packageName) {
        if (!isInstalled(context, packageName)) throw new IllegalArgumentException("App is not installed");
        ConfigRuleModel result = new ConfigRuleModel();
        result.setOpen(false);
        result.setRetain(true);
        result.setExtraConfig(GENERATED_RULE);

        AppConditionsModel app = new AppConditionsModel();
        app.setPackageNameList(Collections.singletonList(packageName));
        result.getConditionList().add(app);

        TxtConditionsModel text = new TxtConditionsModel();
        // The editor's text group ORs its entries. Invert both the entries and the group for AND.
        boolean combined = draft.text.size() > 1;
        text.setFilterType(!combined);
        for (OneLineRuleParser.TextCondition term : draft.text) {
            boolean positiveCode = combined ? !term.contains : term.contains;
            text.getTxtList().add(term.scope + (positiveCode ? "-*:" : "-!*:") + term.literal);
        }
        result.getConditionList().add(text);

        if (draft.start >= 0) {
            TimeConditionsModel time = new TimeConditionsModel();
            boolean overnight = draft.start > draft.end;
            time.setFilterType(!overnight);
            time.setStartTime(hhmm(overnight ? draft.end + 1 : draft.start));
            time.setEndTime(hhmm(overnight ? draft.start - 1 : draft.end));
            result.getConditionList().add(time);
        }

        for (OneLineRuleParser.Action action : draft.actions) {
            switch (action.kind) {
                case VIBRATE:
                    ShockBehaviorModel shock = new ShockBehaviorModel();
                    shock.setName(context.getString(R.string.shock_behavior_3));
                    shock.setTimePattern("0;100");
                    shock.setCount(action.count);
                    result.getBehaviorList().add(shock);
                    break;
                case READ_TITLE:
                case READ_BODY:
                    BroadcastBehaviorModel speech = new BroadcastBehaviorModel();
                    speech.setContentType(action.kind == OneLineRuleParser.ActionKind.READ_TITLE
                            ? BroadcastBehaviorModel.CONTENT_TYPE_TITLE : BroadcastBehaviorModel.CONTENT_TYPE_TXT);
                    result.getBehaviorList().add(speech);
                    break;
                case COPY_BODY:
                    CopyBehaviorModel copy = new CopyBehaviorModel();
                    copy.setName(context.getString(R.string.one_line_copy_body));
                    copy.setRegular("()");
                    result.getBehaviorList().add(copy);
                    break;
            }
        }
        return result;
    }

    private static int hhmm(int minute) {
        return minute / 60 * 100 + minute % 60;
    }
}
