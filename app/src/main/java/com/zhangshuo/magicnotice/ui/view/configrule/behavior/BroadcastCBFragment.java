package com.zhangshuo.magicnotice.ui.view.configrule.behavior;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;

import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;

import com.zhangshuo.common.base.BaseFragment;
import com.zhangshuo.common.util.GsonUtils;
import com.zhangshuo.common.util.UIUtil;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.FragmentCbBroadcastBinding;
import com.zhangshuo.magicnotice.databinding.RowConditionalSpeechBinding;
import com.zhangshuo.magicnotice.tts.TTSHelper;
import com.zhangshuo.magicnotice.tts.TTSListener;
import com.zhangshuo.magicnotice.ui.dialog.SelectStepPopup;
import com.zhangshuo.magicnotice.ui.model.behavior.BroadcastBehaviorModel;
import com.zhangshuo.magicnotice.ui.model.behavior.ConditionalSpeech;
import com.zhangshuo.magicnotice.ui.view.configrule.IConfigRule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import razerdp.basepopup.BasePopupWindow;

public class BroadcastCBFragment extends BaseFragment<FragmentCbBroadcastBinding> implements IConfigRule {
    private BroadcastBehaviorModel draft;
    private final List<RowConditionalSpeechBinding> rowViews = new ArrayList<>();
    private boolean updating;
    private boolean advanced;
    private boolean matchTitle;
    private String restoredInput = "";
    private String restoredPattern;
    private String restoredTemplate = "";
    private String blankMode = ConditionalSpeech.FULL;

    @Override protected void initView() {
        final FragmentCbBroadcastBinding view = binding;
        TTSHelper.getInstance().initTextToSpeech(status -> {
            if (binding == view) showAudioSettings();
        });
        binding.speechPreview.setOnClickListener(v -> preview());
        binding.tvEngineValue.setOnClickListener(v -> startActivity(new Intent("com.android.settings.TTS_SETTINGS")));
        binding.speechModeTabs.setOnCheckedChangeListener((group, checkedId) -> {
            if (updating) return;
            advanced = checkedId == R.id.speech_tab_advanced;
            clearError();
            showAdvanced();
        });
        binding.speechRegexSource.setOnClickListener(v -> {
            matchTitle = !matchTitle;
            showAdvanced();
        });
        binding.speechAdd.setOnClickListener(v -> {
            draft.getSpeechRules().add(new ConditionalSpeech.Rule());
            renderRows();
            rowViews.get(rowViews.size() - 1).rowKeyword.requestFocus();
        });
        watch(binding.speechEditorContent, () -> {
            if (updating) return;
            clearError();
            showAdvanced();
        });

        binding.crVolume.setOnClickListener(v -> {
            binding.crVolume.setSelect(true);
            showSteps(v, Arrays.asList(10,20,30,40,50,60,70,80,90,100), draft.getVolume(),
                    Gravity.TOP | Gravity.LEFT, value -> draft.setVolume(value), () -> binding.crVolume.setSelect(false));
        });
        binding.crSpeed.setOnClickListener(v -> {
            binding.crSpeed.setSelect(true);
            showSteps(v, Arrays.asList(0,1,2,3,4,5,6), (int)((draft.getSpeed() - .5f) * 2),
                    Gravity.TOP | Gravity.CENTER, value -> draft.setSpeed(.5f + value/2f), () -> binding.crSpeed.setSelect(false));
        });
        binding.crPitch.setOnClickListener(v -> {
            binding.crPitch.setSelect(true);
            showSteps(v, Arrays.asList(10,20,30,40,50,60,70,80,90,100), draft.getVoice(),
                    Gravity.TOP | Gravity.RIGHT, value -> draft.setVoice(value), () -> binding.crPitch.setSelect(false));
        });
    }

    private interface Choice { void set(int value); }
    private void showSteps(View anchor, List<Integer> choices, int selected, int gravity, Choice apply, Runnable dismiss) {
        new SelectStepPopup(getFragment(), choices, selected)
                .setOnCallback(value -> {
                    apply.set(value);
                    showAudioSettings();
                    return null;
                }, new BasePopupWindow.OnDismissListener() {
                    @Override public void onDismiss() { if (binding != null) dismiss.run(); }
                })
                .setPopupFadeEnable(true)
                .setOffsetY(UIUtil.dp2Px(10))
                .setPopupGravity(gravity)
                .showPopupWindow(anchor);
    }

    @Override protected void initData() {
        if (draft == null) {
            draft = BroadcastBehaviorModel.getDefault();
            draft.initComposerDraft(false);
        }
        updating = true;
        String mode = draft.getSpeechMode();
        boolean regex = ConditionalSpeech.REGEX.equals(mode);
        blankMode = ConditionalSpeech.LEGACY.equals(mode) ? ConditionalSpeech.LEGACY
                : ConditionalSpeech.SILENT.equals(mode) ? ConditionalSpeech.SILENT : ConditionalSpeech.FULL;
        restoredPattern = regex ? draft.getSpeechPattern() : null;
        restoredTemplate = regex ? draft.getSpeechText() : "";
        restoredInput = regex ? "regex:" + restoredPattern
                : ConditionalSpeech.TEXT.equals(mode) ? draft.getSpeechText() : "";
        matchTitle = draft.isSpeechPatternTitle();
        advanced = draft.opensAdvancedSpeech();
        binding.speechModeTabs.check(advanced ? R.id.speech_tab_advanced : R.id.speech_tab_normal);
        int fields = draft.getSpeechFields();
        binding.speechFieldApp.setChecked((fields & BroadcastBehaviorModel.CONTENT_TYPE_APP) != 0);
        binding.speechFieldTitle.setChecked((fields & BroadcastBehaviorModel.CONTENT_TYPE_TITLE) != 0);
        binding.speechFieldBody.setChecked((fields & BroadcastBehaviorModel.CONTENT_TYPE_TXT) != 0);
        binding.cbPlayAuto.setChecked(draft.isAutoPlay());
        binding.etTxtPrefix.setText(draft.getPrefix());
        binding.etTxtSuffix.setText(draft.getSuffix());
        binding.speechEditorContent.setText(restoredInput);
        updating = false;
        showAudioSettings();
        updateBodyHint();
        renderRows();
    }

    @Override public void onResume() {
        super.onResume();
        showAudioSettings();
    }

    private void showAudioSettings() {
        if (binding == null || draft == null) return;
        String engine = TTSHelper.getInstance().getDefaultEngine();
        binding.tvEngineValue.setText(TextUtils.isEmpty(engine) ? getString(R.string.broadcast_cb_no_support) : engine);
        binding.crVolume.setValue(String.valueOf(draft.getVolume()));
        binding.crSpeed.setValue(String.valueOf(draft.getSpeed()));
        binding.crPitch.setValue(String.valueOf(draft.getVoice()));
    }

    private void updateBodyHint() {
        binding.speechEditorContent.setHint(ConditionalSpeech.LEGACY.equals(blankMode) ? R.string.speech_editor_legacy
                : ConditionalSpeech.SILENT.equals(blankMode) ? R.string.speech_editor_silent : R.string.speech_editor_full);
    }

    private void showAdvanced() {
        boolean regex = inlinePattern(editorText()) != null;
        binding.speechNormalPanel.setVisibility(advanced ? View.GONE : View.VISIBLE);
        binding.speechAdvancedPanel.setVisibility(advanced ? View.VISIBLE : View.GONE);
        int count = draft.getSpeechRules().size();
        binding.speechRegexSource.setVisibility(regex ? View.VISIBLE : View.GONE);
        binding.speechRegexSource.setText(matchTitle ? R.string.speech_regex_title : R.string.speech_regex_body);
        binding.speechAdd.setEnabled(count < 64);
    }

    private void renderRows() {
        rowViews.clear();
        binding.speechRows.removeAllViews();
        List<ConditionalSpeech.Rule> rules = draft.getSpeechRules();
        for (int i = 0; i < rules.size(); i++) {
            final int ix = i;
            if (rules.get(ix) == null) rules.set(ix, new ConditionalSpeech.Rule());
            ConditionalSpeech.Rule rule = rules.get(ix);
            RowConditionalSpeechBinding row = RowConditionalSpeechBinding.inflate(getLayoutInflater(), binding.speechRows, false);
            rowViews.add(row);
            GradientDrawable outline = new GradientDrawable();
            outline.setColor(ContextCompat.getColor(requireContext(), R.color.base_white));
            outline.setCornerRadius(UIUtil.dp2Px(10));
            outline.setStroke(UIUtil.dp2Px(1), ContextCompat.getColor(requireContext(), R.color.base_bg_default));
            row.getRoot().setBackground(outline);
            row.rowNumber.setText(String.valueOf(i + 1));
            row.rowKeyword.setText(rule.getKeyword());
            row.rowPhrase.setText(rule.getPhrase());
            sourceLabel(row, rule);
            row.rowSource.setOnClickListener(v -> {
                PopupMenu menu = new PopupMenu(requireContext(), v);
                int[] choices = { R.string.speech_body_contains, R.string.speech_title_contains,
                        R.string.speech_body_matches, R.string.speech_title_matches };
                for (int j = 0; j < choices.length; j++) menu.getMenu().add(0, j, j, choices[j]);
                menu.setOnMenuItemClickListener(item -> {
                    int choice = item.getItemId();
                    rule.setMatchTitle((choice & 1) == 1);
                    rule.setMatchRegex(choice >= 2);
                    clearRowError(row);
                    sourceLabel(row, rule);
                    return true;
                });
                menu.show();
            });
            watch(row.rowKeyword, () -> { rule.setKeyword(row.rowKeyword.getText().toString()); clearRowError(row); });
            watch(row.rowPhrase, () -> { rule.setPhraseInput(row.rowPhrase.getText().toString()); clearRowError(row); });
            row.rowUp.setContentDescription(getString(R.string.speech_up) + " " + (i + 1));
            row.rowDown.setContentDescription(getString(R.string.speech_down) + " " + (i + 1));
            row.rowDelete.setContentDescription(getString(R.string.speech_remove) + " " + (i + 1));
            row.rowUp.setEnabled(i > 0);
            row.rowDown.setEnabled(i < rules.size() - 1);
            row.rowUp.setOnClickListener(v -> { Collections.swap(rules, ix, ix - 1); renderRows(); });
            row.rowDown.setOnClickListener(v -> { Collections.swap(rules, ix, ix + 1); renderRows(); });
            row.rowDelete.setOnClickListener(v -> { rules.remove(ix); renderRows(); });
            binding.speechRows.addView(row.getRoot());
        }
        clearError();
        showAdvanced();
    }

    private void sourceLabel(RowConditionalSpeechBinding row, ConditionalSpeech.Rule rule) {
        row.rowSource.setText(rule.isMatchRegex()
                ? (rule.isMatchTitle() ? R.string.speech_title_matches : R.string.speech_body_matches)
                : (rule.isMatchTitle() ? R.string.speech_title_contains : R.string.speech_body_contains));
        row.rowKeyword.setHint(rule.isMatchRegex() ? R.string.speech_regex_pattern : R.string.speech_keyword);
    }

    private static void watch(EditText input, Runnable change) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { change.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void clearError() {
        if (binding != null) {
            binding.speechEditorContent.setError(null);
            binding.speechValidation.setVisibility(View.GONE);
        }
    }

    private String editorText() {
        return binding.speechEditorContent.getText().toString();
    }

    private String inlinePattern(String text) {
        if (text.equals(restoredInput)) return restoredPattern;
        return ConditionalSpeech.inlinePattern(text);
    }

    private String extractionTemplate(String pattern) {
        return pattern != null && pattern.equals(restoredPattern) ? restoredTemplate : "";
    }

    private void applyDraft() {
        String text = editorText();
        String pattern = inlinePattern(text);
        int fields = (binding.speechFieldApp.isChecked() ? BroadcastBehaviorModel.CONTENT_TYPE_APP : 0)
                | (binding.speechFieldTitle.isChecked() ? BroadcastBehaviorModel.CONTENT_TYPE_TITLE : 0)
                | (binding.speechFieldBody.isChecked() ? BroadcastBehaviorModel.CONTENT_TYPE_TXT : 0);
        draft.setSpeechTab(advanced, fields);
        draft.setSpeechMode(pattern != null ? ConditionalSpeech.REGEX
                : ConditionalSpeech.clean(text).isEmpty() ? blankMode : ConditionalSpeech.TEXT);
        draft.setSpeechText(pattern != null ? extractionTemplate(pattern) : text);
        draft.setSpeechPattern(pattern);
        draft.setSpeechPatternTitle(pattern != null && matchTitle);
        draft.setAutoPlay(binding.cbPlayAuto.isChecked());
        draft.setPrefix(binding.etTxtPrefix.getText().toString());
        draft.setSuffix(binding.etTxtSuffix.getText().toString());
    }

    private void preview() {
        if (advanced && (!checkRows() || !checkInlinePattern())) return;
        applyDraft();
        String speech = draft.renderSpeech(getString(R.string.app_name), getString(R.string.speech_example_subject),
                getString(R.string.speech_example_text));
        if (speech.isEmpty()) {
            binding.speechPreview.announceForAccessibility(getString(R.string.speech_preview_empty));
            return;
        }
        final View button = binding.speechPreview;
        TTSHelper helper = TTSHelper.getInstance();
        if (helper.previewSpeech(speech, draft, new TTSListener() {
            @Override public void onDone(String id) { button.setAlpha(1f); }
            @Override public void onError(String id) { button.setAlpha(1f); }
        })) {
            button.setAlpha(.55f);
            button.postDelayed(() -> button.setAlpha(1f), 2500);
        }
    }

    @Override public BaseFragment getFragment() { return this; }

    @Override public void onInitData(Object object) {
        boolean existing = object instanceof BroadcastBehaviorModel;
        draft = existing ? GsonUtils.convert(GsonUtils.toString(object), BroadcastBehaviorModel.class)
                : BroadcastBehaviorModel.getDefault();
        if (draft != null) draft.initComposerDraft(existing);
    }

    @Override public Object onResultData() {
        if (!checkRows() || !checkInlinePattern()) return null;
        applyDraft();
        return draft;
    }

    private boolean checkRows() {
        for (int i = 0; i < rowViews.size(); i++) {
            ConditionalSpeech.Rule rule = draft.getSpeechRules().get(i);
            RowConditionalSpeechBinding row = rowViews.get(i);
            String keyword = rule.getKeyword();
            String pattern = rule.getPhrasePattern();
            if (keyword.isEmpty() || rule.getPhrase().isEmpty()) {
                return rowError(row, keyword.isEmpty() ? row.rowKeyword : row.rowPhrase, R.string.speech_validation);
            }
            if (rule.isMatchRegex() && !ConditionalSpeech.validExtraction(keyword, "")) {
                return rowError(row, row.rowKeyword, R.string.speech_row_regex_invalid);
            }
            if (!rule.isMatchRegex() && keyword.length() > 120) {
                return rowError(row, row.rowKeyword, R.string.speech_keyword_too_long);
            }
            if (pattern != null && !ConditionalSpeech.validExtraction(pattern, "")) {
                return rowError(row, row.rowPhrase, R.string.speech_row_regex_invalid);
            }
        }
        return true;
    }

    private void clearRowError(RowConditionalSpeechBinding row) {
        row.rowValidation.setVisibility(View.GONE);
    }

    private boolean rowError(RowConditionalSpeechBinding row, EditText field, int message) {
        if (!advanced) binding.speechModeTabs.check(R.id.speech_tab_advanced);
        row.rowValidation.setText(message);
        row.rowValidation.setVisibility(View.VISIBLE);
        field.requestFocus();
        field.announceForAccessibility(getString(message));
        return false;
    }

    private boolean checkInlinePattern() {
        String text = editorText();
        String pattern = inlinePattern(text);
        if (pattern == null) {
            if (ConditionalSpeech.clean(text).length() <= 240) return true;
            error(R.string.speech_inline_text_too_long, binding.speechEditorContent);
            return false;
        }
        if (ConditionalSpeech.validExtraction(pattern, extractionTemplate(pattern))) return true;
        error(R.string.speech_regex_invalid, binding.speechEditorContent);
        return false;
    }

    private Object error(int message, EditText field) {
        if (!advanced) binding.speechModeTabs.check(R.id.speech_tab_advanced);
        showAdvanced();
        binding.speechValidation.setText(message);
        binding.speechValidation.setVisibility(View.VISIBLE);
        field.setError(getString(message));
        field.requestFocus();
        return null;
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        rowViews.clear();
        binding = null;
    }
}
