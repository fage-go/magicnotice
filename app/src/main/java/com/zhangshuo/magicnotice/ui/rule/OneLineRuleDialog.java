package com.zhangshuo.magicnotice.ui.rule;

import android.view.WindowManager;
import androidx.appcompat.app.AlertDialog;

import com.zhangshuo.common.dialog.BaseBottomDialog;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.DialogOneLineRuleBinding;
import com.zhangshuo.magicnotice.ui.activity.ConfigRuleActivity;
import com.zhangshuo.magicnotice.ui.dialog.SelectAppDialog;
import com.zhangshuo.magicnotice.ui.model.AppSelectedInfo;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class OneLineRuleDialog extends BaseBottomDialog<DialogOneLineRuleBinding> {
    private static final ExecutorService MODELS = Executors.newSingleThreadExecutor();

    @Override public void initView() {
        if (getDialog() != null && getDialog().getWindow() != null) {
            getDialog().getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        binding.ruleGenerate.setOnClickListener(view -> generate());
    }

    private void generate() {
        String source = binding.ruleSentence.getText().toString().trim();
        if (source.isEmpty()) {
            binding.ruleSentence.setError(getString(R.string.one_line_error_condition));
            return;
        }
        ConfigRuleActivity editor = (ConfigRuleActivity) requireActivity();
        binding.ruleGenerate.setEnabled(false);
        binding.ruleSentence.setError(null);
        MODELS.execute(() -> {
            OneLineRuleParser.Draft parsed;
            try { parsed = OneLineRuleCompiler.compile(editor.getAssets(), source); }
            catch (OneLineRuleParser.Rejected error) {
                editor.runOnUiThread(() -> {
                    if (!isAdded() || getView() == null) return;
                    binding.ruleGenerate.setEnabled(true);
                    binding.ruleSentence.setError(getString(errorRes(error.issue)));
                });
                return;
            }
            List<AppSelectedInfo> apps = OneLineRuleDraft.installedMatches(editor, parsed);
            editor.runOnUiThread(() -> {
                if (!isAdded() || getView() == null || editor.isFinishing() || editor.isDestroyed()) return;
                binding.ruleGenerate.setEnabled(true);
                resolve(editor, parsed, apps);
            });
        });
    }

    private void resolve(ConfigRuleActivity editor, OneLineRuleParser.Draft parsed, List<AppSelectedInfo> apps) {
        if (apps.size() == 1) {
            AppSelectedInfo app = apps.get(0);
            apply(editor, parsed, app.getPackageName(), app.getName());
            return;
        }
        if (!apps.isEmpty()) {
            String[] labels = new String[apps.size()];
            for (int i=0; i<labels.length; i++) {
                AppSelectedInfo app=apps.get(i);
                labels[i]=getString(R.string.one_line_app_choice, app.getName(), app.getPackageName());
            }
            new AlertDialog.Builder(editor).setTitle(R.string.one_line_duplicate_app)
                    .setItems(labels, (dialog, i) -> {
                        AppSelectedInfo app=apps.get(i);
                        apply(editor, parsed, app.getPackageName(), app.getName());
                    })
                    .setNegativeButton(android.R.string.cancel,null).show();
            return;
        }
        int message = parsed.source == OneLineRuleParser.Source.DELIVERY ? R.string.one_line_delivery_app
                : parsed.source == OneLineRuleParser.Source.SMS ? R.string.one_line_sms_app
                : R.string.one_line_missing_app;
        new AlertDialog.Builder(editor).setTitle(R.string.one_line_choose_app)
                .setMessage(getString(message, parsed.appLabel))
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(R.string.one_line_choose_app,(dialog,n) -> {
                    SelectAppDialog picker = new SelectAppDialog(true);
                    picker.setOnCallback((packages, names) -> {
                        if (packages.size() == 1 && names.size() == 1) apply(editor, parsed, packages.get(0), names.get(0));
                    });
                    picker.show(editor);
                }).show();
    }

    private void apply(ConfigRuleActivity editor, OneLineRuleParser.Draft parsed, String pkg, String name) {
        if (!isAdded() || editor.isFinishing() || editor.isDestroyed()) return;
        if (!OneLineRuleDraft.isInstalled(editor, pkg)) {
            binding.ruleSentence.setError(getString(R.string.one_line_missing_app, name));
            return;
        }
        dismiss();
        editor.reviewGeneratedRule(OneLineRuleDraft.toEditor(editor,parsed,pkg),name);
    }

    private static int errorRes(OneLineRuleParser.Issue issue) {
        switch (issue) {
            case ACTIONS: return R.string.one_line_error_action;
            case CONFLICT: return R.string.one_line_error_conflict;
            case RANGE: return R.string.one_line_error_range;
            default: return R.string.one_line_error_condition;
        }
    }
}
