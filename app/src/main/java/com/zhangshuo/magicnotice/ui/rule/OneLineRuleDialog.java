package com.zhangshuo.magicnotice.ui.rule;

import android.content.Context;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;

import com.zhangshuo.common.dialog.BaseBottomDialog;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.DialogOneLineRuleBinding;
import com.zhangshuo.magicnotice.ui.activity.ConfigRuleActivity;
import com.zhangshuo.magicnotice.ui.model.AppSelectedInfo;
import com.zhangshuo.magicnotice.ui.rule.structured.GuidedRuleParser;
import com.zhangshuo.magicnotice.ui.rule.structured.RuleDraftMapper;
import com.zhangshuo.magicnotice.ui.rule.structured.RuleIntent;

import java.util.Collections;
import java.util.List;

public final class OneLineRuleDialog extends BaseBottomDialog<DialogOneLineRuleBinding> {
    @Override public void initView() {
        if (getDialog() != null && getDialog().getWindow() != null) {
            getDialog().getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        binding.ruleSentence.setHint(R.string.one_line_direct_example);
        binding.ruleGenerate.setOnClickListener(view -> generate());
    }

    private void generate() {
        String source = binding.ruleSentence.getText().toString().trim();
        if (source.isEmpty()) {
            binding.ruleSentence.setError(getString(R.string.one_line_error_condition));
            return;
        }
        ConfigRuleActivity editor = (ConfigRuleActivity) requireActivity();
        binding.ruleSentence.setError(null);
        try {
            fillGuided(editor, GuidedRuleParser.parse(source));
        } catch (GuidedRuleParser.Rejected error) {
            binding.ruleSentence.setError(error.getMessage());
        }
    }

    private void fillGuided(ConfigRuleActivity editor, GuidedRuleParser.Draft parsed) {
        RuleIntent intent = parsed.complete(null);
        if (intent == null) {
            binding.ruleSentence.setError("请把屏幕状态写成“锁屏时”或“已解锁时”。原配置未改动。");
            return;
        }
        String label = intent.appNames.isEmpty() ? null : intent.appNames.get(0);
        List<AppSelectedInfo> matches = label == null ? Collections.emptyList()
                : OneLineRuleDraft.matchesForLabel(editor, label);
        if (label != null && (matches.size() != 1
                || !OneLineRuleDraft.isInstalled(editor, matches.get(0).getPackageName()))) {
            binding.ruleSentence.setError(matches.size() > 1
                    ? "有多个应用叫“" + label + "”，请改用准确的包名。原配置未改动。"
                    : "未找到“" + label + "”。请检查应用名或填写包名。原配置未改动。");
            return;
        }
        AppSelectedInfo app = matches.isEmpty() ? null : matches.get(0);
        RuleDraftMapper.Result result = RuleDraftMapper.map(editor, intent,
                name -> app != null && name.equals(label)
                        ? Collections.singletonList(app.getPackageName()) : Collections.emptyList());
        if (result.draft == null) {
            binding.ruleSentence.setError("不能完整填入这条规则。原配置未改动，请修改原话。");
            return;
        }
        InputMethodManager keyboard = (InputMethodManager) editor.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(binding.ruleSentence.getWindowToken(), 0);
        dismiss();
        editor.fillGeneratedRule(result.draft, app == null ? getString(R.string.one_line_all_apps) : app.getName());
    }

}
