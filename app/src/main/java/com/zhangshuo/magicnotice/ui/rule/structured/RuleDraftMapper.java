package com.zhangshuo.magicnotice.ui.rule.structured;

import android.content.Context;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.ui.model.ConfigRuleModel;
import com.zhangshuo.magicnotice.ui.model.behavior.*;
import com.zhangshuo.magicnotice.ui.model.conditions.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** A closed mapping into existing rule models. It neither saves nor executes anything. */
public final class RuleDraftMapper {
    private RuleDraftMapper() { }

    public enum State { DRAFT, APP_SELECTION_REQUIRED, UNSUPPORTED }
    public interface AppResolver {
        /** Exact/alias matches in installed, enabled apps; never fuzzy-select a single guess. */
        List<String> candidates(String appName);
    }
    public static final class Result {
        public final State state;
        public final ConfigRuleModel draft;
        public final String unresolvedApp;
        private Result(State state, ConfigRuleModel draft, String unresolvedApp) {
            this.state = state; this.draft = draft; this.unresolvedApp = unresolvedApp;
        }
    }

    public static Result map(Context context, RuleIntent intent, AppResolver resolver) {
        Objects.requireNonNull(context);
        Objects.requireNonNull(intent);
        Objects.requireNonNull(resolver);
        if (intent.scope == RuleIntent.Scope.UNRESOLVED) {
            return review(intent.appNames.isEmpty() ? null : intent.appNames.get(0));
        }
        if (intent.kind != RuleIntent.Kind.READY || intent.relation != RuleIntent.Relation.ALL
                || intent.actions.isEmpty()) return unsupported();
        boolean unrestricted = intent.scope == RuleIntent.Scope.UNRESTRICTED;
        if (unrestricted != intent.appNames.isEmpty()) return unsupported();

        Set<String> packages = new LinkedHashSet<>();
        for (String name : intent.appNames) {
            if (name.trim().isEmpty()) return review(name);
            List<String> matches = resolver.candidates(name);
            Set<String> distinct = matches == null ? new LinkedHashSet<>() : new LinkedHashSet<>(matches);
            if (distinct.size() != 1) return review(name);
            String pkg = distinct.iterator().next();
            if (pkg == null || pkg.trim().isEmpty()) return review(name);
            packages.add(pkg);
        }

        Set<RuleIntent.Action> actions = new LinkedHashSet<>(intent.actions);
        int speechActions = 0;
        for (RuleIntent.Action a : actions) {
            if (a == RuleIntent.Action.SPEAK_TITLE || a == RuleIntent.Action.SPEAK_BODY
                    || a == RuleIntent.Action.SPEAK_BOTH) speechActions++;
        }
        if (actions.size() != intent.actions.size() || speechActions > 1) return unsupported();
        if (intent.vibrations != null && (!actions.contains(RuleIntent.Action.VIBRATE)
                || intent.vibrations < 1 || intent.vibrations > 99)) return unsupported();

        ConfigRuleModel draft = new ConfigRuleModel();
        draft.setOpen(false);
        draft.setRetain(true);
        draft.setExtraConfig("oneLineStructuredV1");
        if (!unrestricted) {
            AppConditionsModel app = new AppConditionsModel();
            app.setPackageNameList(new ArrayList<>(packages));
            app.setFilterType(intent.scope == RuleIntent.Scope.NAMED_INCLUDE);
            draft.getConditionList().add(app);
        }
        for (List<RuleIntent.Term> group : intent.textGroups) {
            if (group.isEmpty()) return unsupported();
            TxtConditionsModel text = new TxtConditionsModel();
            for (RuleIntent.Term term : group) {
                if (term.literal.trim().isEmpty()) return unsupported();
                text.getTxtList().add(code(term.field) + "-" + code(term.match) + ":" + term.literal);
            }
            draft.getConditionList().add(text);
        }
        if (intent.portrait != null) {
            DirectionConditionsModel condition = new DirectionConditionsModel();
            condition.setFilterType(intent.portrait);
            draft.getConditionList().add(condition);
        }
        if (intent.locked != null) {
            ScreenOutConditionsModel condition = new ScreenOutConditionsModel();
            condition.setFilterType(intent.locked);
            draft.getConditionList().add(condition);
        }
        for (RuleIntent.Action action : actions) {
            switch (action) {
                case OPEN_NOTIFICATION:
                    OpenBehaviorModel open = new OpenBehaviorModel();
                    open.setAutoOpen(true);
                    draft.getBehaviorList().add(open);
                    break;
                case VIBRATE:
                    ShockBehaviorModel shock = new ShockBehaviorModel();
                    shock.setName(context.getString(R.string.shock_behavior_3));
                    shock.setTimePattern("0;100");
                    shock.setCount(intent.vibrations == null ? 1 : intent.vibrations);
                    draft.getBehaviorList().add(shock);
                    break;
                case COPY_BODY:
                    CopyBehaviorModel copy = new CopyBehaviorModel();
                    copy.setName(context.getString(R.string.one_line_copy_body));
                    copy.setRegular("()");
                    draft.getBehaviorList().add(copy);
                    break;
                case SPEAK_TITLE:
                case SPEAK_BODY:
                case SPEAK_BOTH:
                    BroadcastBehaviorModel speech = BroadcastBehaviorModel.getDefault();
                    int mask = 0;
                    if (action != RuleIntent.Action.SPEAK_BODY) mask |= BroadcastBehaviorModel.CONTENT_TYPE_TITLE;
                    if (action != RuleIntent.Action.SPEAK_TITLE) mask |= BroadcastBehaviorModel.CONTENT_TYPE_TXT;
                    speech.setContentType(mask);
                    draft.getBehaviorList().add(speech);
                    break;
                case BARRAGE:
                    draft.getBehaviorList().add(BarrageBehaviorModel.getDefault());
                    break;
                default: return unsupported();
            }
        }
        return new Result(State.DRAFT, draft, null);
    }

    private static Result review(String name) { return new Result(State.APP_SELECTION_REQUIRED, null, name); }
    private static Result unsupported() { return new Result(State.UNSUPPORTED, null, null); }
    private static String code(RuleIntent.Field field) {
        switch (field) {
            case TITLE: return "T";
            case BODY: return "C";
            case TITLE_AND_BODY:
            case DEFAULT: return "A"; // Same combined text as the editor's default.
            default: throw new AssertionError(field);
        }
    }
    private static String code(RuleIntent.Match match) {
        switch (match) {
            case CONTAINS: return "*";
            case EXCLUDES: return "!*";
            case STARTS: return "*~";
            case ENDS: return "~*";
            default: throw new AssertionError(match);
        }
    }
}
