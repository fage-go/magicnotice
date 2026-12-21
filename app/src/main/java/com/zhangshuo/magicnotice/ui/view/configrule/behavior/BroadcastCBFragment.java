package com.zhangshuo.magicnotice.ui.view.configrule.behavior;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import android.speech.tts.TextToSpeech;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;

import com.zhangshuo.common.base.BaseFragment;
import com.zhangshuo.common.util.UIUtil;
import com.zhangshuo.common.util.GsonUtils;
import com.zhangshuo.magicnotice.databinding.RowConditionalSpeechBinding;
import com.zhangshuo.magicnotice.ui.model.behavior.ConditionalSpeech;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.FragmentCbBroadcastBinding;
import com.zhangshuo.magicnotice.tts.TTSHelper;
import com.zhangshuo.magicnotice.tts.TTSListener;
import com.zhangshuo.magicnotice.ui.dialog.SelectStepPopup;
import com.zhangshuo.magicnotice.ui.model.behavior.BroadcastBehaviorModel;
import com.zhangshuo.magicnotice.ui.view.configrule.IConfigRule;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import razerdp.basepopup.BasePopupWindow;

public class BroadcastCBFragment extends BaseFragment<FragmentCbBroadcastBinding>
        implements IConfigRule {
    private BroadcastBehaviorModel broadcastBehaviorModel;
    private final List<RowConditionalSpeechBinding> rowViews = new ArrayList<>();
    private boolean fallbackEnabled;
    private boolean audioExpanded;
    private boolean engineReady;

    @Override
    protected void initView() {
        final FragmentCbBroadcastBinding view = binding;
        TTSHelper.getInstance().initTextToSpeech(status -> {
            if (binding != view || getView() == null) return;
            engineReady = status == TextToSpeech.SUCCESS;
            showTipInfo();
            updatePreview();
        });
        binding.speechModeFields.setOnClickListener(v -> setMode(false));
        binding.speechModeConditions.setOnClickListener(v -> setMode(true));
        binding.speechAdd.setOnClickListener(v -> {
            broadcastBehaviorModel.getSpeechRules().add(new ConditionalSpeech.Rule());
            renderRows();
            rowViews.get(rowViews.size() - 1).rowKeyword.requestFocus();
        });
        binding.speechFallbackToggle.setOnClickListener(v -> {
            fallbackEnabled = !fallbackEnabled;
            showMode();
        });
        binding.speechAudioToggle.setOnClickListener(v -> {
            audioExpanded = !audioExpanded;
            showMode();
        });
        watch(binding.speechFallback, this::changed);
        watch(binding.etTxtPrefix, this::updatePreview);
        watch(binding.etTxtSuffix, this::updatePreview);
        binding.cbPlayNotice.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                broadcastBehaviorModel.setNotice(isChecked);
            }
        });
        binding.cbPlayAuto.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                broadcastBehaviorModel.setAutoPlay(isChecked);
            }
        });
        binding.tvStatus.setOnClickListener(v -> startSpeech());
        //引擎设置
        binding.tvEngineValue.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
            }
        });
        //应用
        binding.cbContentApp.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                int contentType = broadcastBehaviorModel.getContentType();
                contentType &= ~BroadcastBehaviorModel.CONTENT_TYPE_APP;
                if (isChecked) {
                    contentType = contentType | BroadcastBehaviorModel.CONTENT_TYPE_APP;
                }
                broadcastBehaviorModel.setContentType(contentType);
                updatePreview();
            }
        });
        binding.cbContentTitle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                int contentType = broadcastBehaviorModel.getContentType();
                contentType &= ~BroadcastBehaviorModel.CONTENT_TYPE_TITLE;
                if (isChecked) {
                    contentType = contentType | BroadcastBehaviorModel.CONTENT_TYPE_TITLE;
                }
                broadcastBehaviorModel.setContentType(contentType);
                updatePreview();
            }
        });
        binding.cbContentDetail.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                int contentType = broadcastBehaviorModel.getContentType();
                contentType &= ~BroadcastBehaviorModel.CONTENT_TYPE_TXT;
                if (isChecked) {
                    contentType = contentType | BroadcastBehaviorModel.CONTENT_TYPE_TXT;
                }
                broadcastBehaviorModel.setContentType(contentType);
                updatePreview();
            }
        });
        //音量设置
        binding.crVolume.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                binding.crVolume.setSelect(true);
                new SelectStepPopup(getFragment(),
                        Arrays.asList(10, 20, 30, 40, 50, 60, 70, 80, 90, 100), broadcastBehaviorModel.getVolume())
                        .setOnCallback(new SelectStepPopup.OnSelectCallback() {
                            @Override
                            public String onSelect(int value) {
                                broadcastBehaviorModel.setVolume(value);
                                showTipInfo();
                                return null;
                            }
                        }, new BasePopupWindow.OnDismissListener() {
                            @Override
                            public void onDismiss() {
                                binding.crVolume.setSelect(false);
                            }
                        })
                        .setPopupFadeEnable(true)
                        .setOffsetX(UIUtil.dp2Px(10))
                        .setPopupGravityMode(BasePopupWindow.GravityMode.ALIGN_TO_ANCHOR_SIDE, BasePopupWindow.GravityMode.RELATIVE_TO_ANCHOR)
                        .setPopupGravity(Gravity.TOP | Gravity.LEFT)
                        .showPopupWindow(v);
            }
        });
        //音量设置
        binding.crSpeed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                binding.crSpeed.setSelect(true);
                new SelectStepPopup(getFragment(),
                        Arrays.asList(0, 1, 2, 3, 4, 5, 6), (int) ((broadcastBehaviorModel.getSpeed() - 0.5) * 2))
                        .setOnCallback(new SelectStepPopup.OnSelectCallback() {
                            @Override
                            public String onSelect(int value) {
                                broadcastBehaviorModel.setSpeed(0.5f + value / 2f);
                                showTipInfo();
                                return null;
                            }
                        }, new BasePopupWindow.OnDismissListener() {
                            @Override
                            public void onDismiss() {
                                binding.crSpeed.setSelect(false);
                            }
                        })
                        .setPopupFadeEnable(true)
                        .setOffsetY(UIUtil.dp2Px(10))
                        .setPopupGravity(Gravity.TOP | Gravity.CENTER)
                        .showPopupWindow(v);

            }
        });
        //音调设置
        binding.crPitch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                binding.crPitch.setSelect(true);
                new SelectStepPopup(getFragment(),
                        Arrays.asList(10, 20, 30, 40, 50, 60, 70, 80, 90, 100), broadcastBehaviorModel.getVoice())
                        .setOnCallback(new SelectStepPopup.OnSelectCallback() {
                            @Override
                            public String onSelect(int value) {
                                broadcastBehaviorModel.setVoice(value);
                                showTipInfo();
                                return null;
                            }
                        }, new BasePopupWindow.OnDismissListener() {
                            @Override
                            public void onDismiss() {
                                binding.crPitch.setSelect(false);
                            }
                        })
                        .setPopupFadeEnable(true)
                        .setOffsetX(UIUtil.dp2Px(10))
                        .setPopupGravityMode(BasePopupWindow.GravityMode.ALIGN_TO_ANCHOR_SIDE, BasePopupWindow.GravityMode.RELATIVE_TO_ANCHOR)
                        .setPopupGravity(Gravity.TOP | Gravity.RIGHT)
                        .showPopupWindow(v);
            }
        });
    }

    @Override
    protected void initData() {
        if (broadcastBehaviorModel == null) broadcastBehaviorModel = BroadcastBehaviorModel.getDefault();
        binding.cbPlayNotice.setChecked(broadcastBehaviorModel.isNotice());
        binding.cbPlayAuto.setChecked(broadcastBehaviorModel.isAutoPlay());
        final int fields = broadcastBehaviorModel.getContentType();
        // Initial checked-state callbacks must not alter the original field selection.
        binding.cbContentApp.setChecked((fields & BroadcastBehaviorModel.CONTENT_TYPE_APP) != 0);
        binding.cbContentTitle.setChecked((fields & BroadcastBehaviorModel.CONTENT_TYPE_TITLE) != 0);
        binding.cbContentDetail.setChecked((fields & BroadcastBehaviorModel.CONTENT_TYPE_TXT) != 0);
        binding.etTxtPrefix.setText(broadcastBehaviorModel.getPrefix());
        binding.etTxtSuffix.setText(broadcastBehaviorModel.getSuffix());
        fallbackEnabled = !broadcastBehaviorModel.getSpeechFallback().isEmpty();
        binding.speechFallback.setText(broadcastBehaviorModel.getSpeechFallback());
        engineReady = TTSHelper.getInstance().canTextToSpeech();
        showTipInfo();
        showMode();
    }

    @Override public void onResume() {
        super.onResume();
        showTipInfo();
    }

    private void showTipInfo() {
        if (binding == null || broadcastBehaviorModel == null) return;
        String engine = TTSHelper.getInstance().getDefaultEngine();
        binding.tvEngineValue.setText(TextUtils.isEmpty(engine)
                ? getString(R.string.broadcast_cb_no_support) : engine);
        binding.crVolume.setValue(String.valueOf(broadcastBehaviorModel.getVolume()));
        binding.crSpeed.setValue(String.valueOf(broadcastBehaviorModel.getSpeed()));
        binding.crPitch.setValue(String.valueOf(broadcastBehaviorModel.getVoice()));
    }

    private void setMode(boolean conditional) {
        broadcastBehaviorModel.setConditionalSpeech(conditional);
        if (conditional && broadcastBehaviorModel.getSpeechRules().isEmpty()) {
            broadcastBehaviorModel.getSpeechRules().add(new ConditionalSpeech.Rule());
        }
        showMode();
    }

    private void showMode() {
        boolean conditional = broadcastBehaviorModel.isConditionalSpeech();
        binding.speechConditionsSection.setVisibility(conditional ? View.VISIBLE : View.GONE);
        binding.speechFieldsSection.setVisibility(conditional ? View.GONE : View.VISIBLE);
        selectMode(binding.speechModeFields, !conditional);
        selectMode(binding.speechModeConditions, conditional);
        binding.speechFallbackToggle.setText(fallbackEnabled ? R.string.speech_fallback_on : R.string.speech_fallback_off);
        binding.speechFallback.setVisibility(fallbackEnabled ? View.VISIBLE : View.GONE);
        binding.speechAudioToggle.setVisibility(conditional ? View.VISIBLE : View.GONE);
        binding.speechAudioToggle.setText(audioExpanded ? R.string.speech_audio_less : R.string.speech_audio_more);
        binding.speechAudioSection.setVisibility(!conditional || audioExpanded ? View.VISIBLE : View.GONE);
        binding.tvNoticeTitle.setText(conditional ? R.string.speech_sample_title : R.string.broadcast_notice_title);
        binding.tvNoticeContent.setText(conditional ? R.string.speech_sample_body
                : engineReady ? R.string.broadcast_cb_notice_tip : R.string.broadcast_cb_notice_tip_no);
        if (conditional) renderRows();
        else updatePreview();
    }

    private void selectMode(TextView view, boolean selected) {
        view.setSelected(selected);
        view.setBackgroundResource(selected ? R.drawable.speech_selected_bg : android.R.color.transparent);
        view.setTextColor(ContextCompat.getColor(requireContext(), selected ? R.color.base_font_blue : R.color.base_font_txt));
    }

    private static void watch(EditText input, Runnable changed) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { changed.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void changed() {
        binding.speechValidation.setVisibility(View.GONE);
        updatePreview();
    }

    private void renderRows() {
        binding.speechRows.removeAllViews();
        rowViews.clear();
        List<ConditionalSpeech.Rule> rules = broadcastBehaviorModel.getSpeechRules();
        for (int i = 0; i < rules.size(); i++) {
            final int index = i;
            ConditionalSpeech.Rule rule = rules.get(index);
            if (rule == null) {
                rule = new ConditionalSpeech.Rule();
                rules.set(index, rule);
            }
            final ConditionalSpeech.Rule value = rule;
            RowConditionalSpeechBinding row = RowConditionalSpeechBinding.inflate(getLayoutInflater(), binding.speechRows, false);
            rowViews.add(row);
            row.rowNumber.setText(getString(R.string.speech_row_index, i + 1));
            row.rowSource.setText(value.isMatchTitle() ? R.string.speech_title_contains : R.string.speech_body_contains);
            row.rowKeyword.setText(value.getKeyword());
            row.rowPhrase.setText(value.getPhrase());
            row.rowSource.setOnClickListener(v -> {
                value.setMatchTitle(!value.isMatchTitle());
                row.rowSource.setText(value.isMatchTitle() ? R.string.speech_title_contains : R.string.speech_body_contains);
                changed();
            });
            watch(row.rowKeyword, () -> { value.setKeyword(row.rowKeyword.getText().toString()); changed(); });
            watch(row.rowPhrase, () -> { value.setPhrase(row.rowPhrase.getText().toString()); changed(); });
            row.rowOptions.setContentDescription(getString(R.string.speech_row_options) + " " + (i + 1));
            row.rowOptions.setOnClickListener(v -> row.rowTools.setVisibility(
                    row.rowTools.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            row.rowUp.setEnabled(i > 0);
            row.rowDown.setEnabled(i + 1 < rules.size());
            row.rowUp.setOnClickListener(v -> { Collections.swap(rules, index, index - 1); renderRows(); });
            row.rowDown.setOnClickListener(v -> { Collections.swap(rules, index, index + 1); renderRows(); });
            row.rowDelete.setOnClickListener(v -> { rules.remove(index); renderRows(); });
            binding.speechRows.addView(row.getRoot());
        }
        binding.speechAdd.setEnabled(rules.size() < 64);
        if (rules.isEmpty()) binding.speechAdd.requestFocus();
        changed();
    }

    private ConditionalSpeech.Result preview() {
        // One synthetic sample, shown in the card above, with no access to a real message.
        return ConditionalSpeech.render(broadcastBehaviorModel.getSpeechRules(), getDraftFallback(),
                getString(R.string.speech_sample_title), getString(R.string.speech_sample_body));
    }

    private String getDraftFallback() {
        return fallbackEnabled ? ConditionalSpeech.clean(binding.speechFallback.getText().toString()) : "";
    }

    private String speechText() {
        if (broadcastBehaviorModel.isConditionalSpeech()) return preview().text;
        return ConditionalSpeech.legacy(broadcastBehaviorModel.getContentType(), binding.etTxtPrefix.getText().toString(),
                binding.etTxtSuffix.getText().toString(), getString(R.string.app_name),
                binding.tvNoticeTitle.getText().toString(), binding.tvNoticeContent.getText().toString());
    }

    private void updatePreview() {
        if (binding == null || broadcastBehaviorModel == null) return;
        boolean conditional = broadcastBehaviorModel.isConditionalSpeech();
        ConditionalSpeech.Result result = conditional ? preview() : null;
        String text = conditional ? result.text : speechText();
        boolean speak = !ConditionalSpeech.clean(text).isEmpty();
        binding.tvSpokenPreview.setText(speak ? getString(R.string.speech_will_say, text)
                : getString(R.string.speech_will_skip));
        binding.tvStatus.setEnabled(speak);
        binding.tvStatus.setText(R.string.speech_listen);
        for (int i = 0; i < rowViews.size(); i++) {
            RowConditionalSpeechBinding row = rowViews.get(i);
            boolean matched = conditional && i == result.matchedIndex;
            row.rowMatch.setVisibility(matched ? View.VISIBLE : View.GONE);
            GradientDrawable outline = new GradientDrawable();
            outline.setColor(ContextCompat.getColor(requireContext(), R.color.base_white));
            outline.setCornerRadius(UIUtil.dp2Px(10));
            outline.setStroke(UIUtil.dp2Px(1), ContextCompat.getColor(requireContext(),
                    matched ? R.color.base_color_blue : R.color.base_bg_default));
            row.getRoot().setBackground(outline);
        }
    }

    private void startSpeech() {
        String text = speechText();
        if (ConditionalSpeech.clean(text).isEmpty()) return;
        final FragmentCbBroadcastBinding view = binding;
        TTSHelper helper = TTSHelper.getInstance();
        if (!helper.canTextToSpeech()) {
            binding.tvStatus.setText(R.string.broadcast_cb_no_support);
            helper.initTextToSpeech(status -> {
                if (binding == view && getView() != null) {
                    engineReady = status == TextToSpeech.SUCCESS;
                    showTipInfo();
                    updatePreview();
                }
            });
            return;
        }
        if (helper.previewSpeech(text, broadcastBehaviorModel, new TTSListener() {
            @Override public void onDone(String id) {
                if (binding == view && getView() != null) binding.tvStatus.setText(R.string.speech_listen);
            }
            @Override public void onError(String id) { onDone(id); }
        })) {
            binding.tvStatus.setText(R.string.broadcast_cb_sound_try);
        } else {
            binding.tvStatus.setText(R.string.speech_busy);
        }
        view.tvStatus.postDelayed(() -> {
            if (binding == view && getView() != null) view.tvStatus.setText(R.string.speech_listen);
        }, 3000);
    }

    @Override public BaseFragment getFragment() { return this; }

    @Override public void onInitData(Object object) {
        // Canceling the sheet must not mutate the existing action or its nested list.
        broadcastBehaviorModel = object instanceof BroadcastBehaviorModel
                ? GsonUtils.convert(GsonUtils.toString(object), BroadcastBehaviorModel.class)
                : BroadcastBehaviorModel.getDefault();
    }

    @Override public Object onResultData() {
        if (broadcastBehaviorModel.isConditionalSpeech()) {
            List<ConditionalSpeech.Rule> rules = broadcastBehaviorModel.getSpeechRules();
            if (rules.isEmpty()) return showError(R.string.speech_validation, null);
            for (int i = 0; i < rules.size(); i++) {
                ConditionalSpeech.Rule rule = rules.get(i);
                if (rule.getKeyword().isEmpty() || rule.getPhrase().isEmpty()) {
                    RowConditionalSpeechBinding row = rowViews.get(i);
                    return showError(R.string.speech_validation, rule.getKeyword().isEmpty() ? row.rowKeyword : row.rowPhrase);
                }
            }
            if (fallbackEnabled && getDraftFallback().isEmpty()) {
                return showError(R.string.speech_fallback_validation, binding.speechFallback);
            }
        }
        broadcastBehaviorModel.setSpeechFallback(getDraftFallback());
        broadcastBehaviorModel.setLanguageName(binding.tvEngineValue.getText().toString());
        broadcastBehaviorModel.setPrefix(binding.etTxtPrefix.getText().toString());
        broadcastBehaviorModel.setSuffix(binding.etTxtSuffix.getText().toString());
        return broadcastBehaviorModel;
    }

    private Object showError(int message, EditText input) {
        binding.speechValidation.setText(message);
        binding.speechValidation.setVisibility(View.VISIBLE);
        if (input != null) {
            input.setError(getString(message));
            input.requestFocus();
            input.requestRectangleOnScreen(new android.graphics.Rect(0, 0, input.getWidth(), input.getHeight()), false);
        }
        return null;
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        rowViews.clear();
        binding = null;
    }
}
