package com.zhangshuo.magicnotice.ui.rule.structured;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** The recognizer contract. No editor storage details or package names depend on the model. */
public final class RuleIntent {
    public enum Kind { READY, REVIEW }
    public enum Scope { UNRESTRICTED, NAMED_INCLUDE, NAMED_EXCLUDE, UNRESOLVED }
    public enum Relation { ALL, UNSUPPORTED }
    public enum Field { DEFAULT, TITLE, BODY, TITLE_AND_BODY }
    public enum Match { CONTAINS, EXCLUDES, STARTS, ENDS }
    public enum Action { OPEN_NOTIFICATION, VIBRATE, COPY_BODY, SPEAK_TITLE, SPEAK_BODY, SPEAK_BOTH, BARRAGE }
    public static final class Term {
        public final Field field;
        public final Match match;
        public final String literal;
        public Term(Field field, Match match, String literal) {
            this.field = Objects.requireNonNull(field);
            this.match = Objects.requireNonNull(match);
            this.literal = Objects.requireNonNull(literal);
        }
    }
    public final Kind kind;
    public final Scope scope;
    public final Relation relation;
    public final List<String> appNames;
    /** Every row is a disjunction; rows, app and state constraints are conjoined. */
    public final List<List<Term>> textGroups;
    public final Boolean portrait;
    public final Boolean locked;
    public final List<Action> actions;
    public final Integer vibrations;

    public RuleIntent(Kind kind, Scope scope, Relation relation, List<String> appNames,
                      List<List<Term>> textGroups, Boolean portrait, Boolean locked,
                      List<Action> actions, Integer vibrations) {
        this.kind = Objects.requireNonNull(kind);
        this.scope = Objects.requireNonNull(scope);
        this.relation = Objects.requireNonNull(relation);
        this.appNames = immutable(appNames);
        List<List<Term>> groups = new ArrayList<>();
        for (List<Term> row : textGroups) groups.add(immutable(row));
        this.textGroups = immutable(groups);
        this.portrait = portrait;
        this.locked = locked;
        this.actions = immutable(actions);
        this.vibrations = vibrations;
    }

    private static <T> List<T> immutable(List<T> input) {
        ArrayList<T> result = new ArrayList<>(Objects.requireNonNull(input));
        for (T element : result) Objects.requireNonNull(element);
        return Collections.unmodifiableList(result);
    }
}
