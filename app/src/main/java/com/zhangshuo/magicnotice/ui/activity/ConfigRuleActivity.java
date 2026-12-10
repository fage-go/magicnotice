package com.zhangshuo.magicnotice.ui.activity;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.alibaba.android.arouter.facade.annotation.Autowired;
import com.alibaba.android.arouter.facade.annotation.Route;
import com.google.android.material.snackbar.Snackbar;
import com.zhangshuo.common.base.BaseActivity;
import com.zhangshuo.common.dialog.CommonDialog;
import com.zhangshuo.common.model.EventMessage;
import com.zhangshuo.common.pick.dataset.OptionDataSet;
import com.zhangshuo.common.router.RouterUtil;
import com.zhangshuo.common.toast.ToastManager;
import com.zhangshuo.common.util.AsyncCallback;
import com.zhangshuo.common.util.EventBusUtil;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.BuildConfig;
import com.zhangshuo.magicnotice.ui.rule.OneLineRuleDialog;
import com.zhangshuo.magicnotice.ui.rule.OneLineRuleDraft;
import com.zhangshuo.magicnotice.config.CacheMemory;
import com.zhangshuo.magicnotice.config.EventCodes;
import com.zhangshuo.magicnotice.config.RoutePaths;
import com.zhangshuo.magicnotice.databinding.ActivityConfigRuleBinding;
import com.zhangshuo.magicnotice.db.service.ConfigRuleDataService;
import com.zhangshuo.magicnotice.ui.adapter.BehaviorAdapter;
import com.zhangshuo.magicnotice.ui.adapter.ConditionsAdapter;
import com.zhangshuo.magicnotice.ui.adapter.OnCallback;
import com.zhangshuo.magicnotice.ui.dialog.ConfigRuleDialog;
import com.zhangshuo.magicnotice.ui.dialog.SelectColorDialog;
import com.zhangshuo.magicnotice.ui.dialog.SelectOptionsDialog;
import com.zhangshuo.magicnotice.ui.model.BehaviorModel;
import com.zhangshuo.magicnotice.ui.model.ConditionsModel;
import com.zhangshuo.magicnotice.ui.model.ConfigRuleModel;
import com.zhangshuo.magicnotice.ui.model.OptionModel;
import com.zhangshuo.magicnotice.util.ColorUtil;

import java.util.ArrayList;
import java.util.List;

@Route(path = RoutePaths.APP_ACTIVITY_CONFIG_RULE)
public class ConfigRuleActivity extends BaseActivity<ActivityConfigRuleBinding>
        implements ConfigRuleDialog.OnCallback {
    public static ConfigRuleModel tmpConfigRuleMode;

    @Autowired
    int configRuleId;
    @Autowired
    int copyRuleId;
    @Autowired
    String suggestRuleName;
    @Autowired
    String fastRuleName;//快捷创建的

    private ConfigRuleModel configRuleModel;

    private ConditionsAdapter conditionsAdapter;
    private BehaviorAdapter behaviorAdapter;

    private Snackbar generatedRuleUndo;
    private ConfigRuleDialog configRuleDialog;
    private SelectOptionsDialog cleanOptionsDialog;

    private int selectedPosition = -1;
    private String selectTagColor = "";

    @Override
    protected void initView() {
        setTitleBar(configRuleId == 0 ? getString(R.string.config_title_new) : getString(R.string.config_title_edit));
        if (configRuleId > 0)
            setTitleBarOpt(R.mipmap.icon_history, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Bundle bundle = new Bundle();
                    bundle.putInt("ruleId", configRuleId);
                    RouterUtil.get().navigation(RoutePaths.APP_ACTIVITY_RULE_HIT_LIST, bundle);
                }
            });
        if (BuildConfig.SUPPORTS_ONE_LINE_RULE && configRuleId == 0 && copyRuleId == 0) {
            setTitleBarOpt(R.drawable.ic_rule_generate, v -> new OneLineRuleDialog().show(this));
            View generate = findViewById(com.zhangshuo.common.R.id.ll_opt);
            if (generate != null) generate.setContentDescription(getString(R.string.one_line_fill));
        }
        binding.etTitle.getPaint().setFakeBoldText(true);
        conditionsAdapter = new ConditionsAdapter(this);
        binding.rvConditions.setLayoutManager(new LinearLayoutManager(this, RecyclerView.VERTICAL, false));
        conditionsAdapter.getDataList().add(new ConditionsModel(-1));
        binding.rvConditions.setAdapter(conditionsAdapter);
        conditionsAdapter.setOnCallback(new OnCallback() {
            @Override
            public void onAdd() {
                dismissGeneratedRuleUndo();
                selectedPosition = -1;
                showConfigRuleDialog(true, null);
            }

            @Override
            public void onItemClick(int position) {
                if (position < conditionsAdapter.getItemCount()) {
                    dismissGeneratedRuleUndo();
                    selectedPosition = position;
                    showConfigRuleDialog(true, conditionsAdapter.getItem(selectedPosition));
                }
            }

        });
        behaviorAdapter = new BehaviorAdapter(this);
        binding.rvBehavior.setLayoutManager(new LinearLayoutManager(this, RecyclerView.VERTICAL, false));
        behaviorAdapter.getDataList().add(new BehaviorModel(-1));
        binding.rvBehavior.setAdapter(behaviorAdapter);
        behaviorAdapter.setOnCallback(new OnCallback() {
            @Override
            public void onAdd() {
                dismissGeneratedRuleUndo();
                selectedPosition = -1;
                showConfigRuleDialog(false, null);
            }

            @Override
            public void onItemClick(int position) {
                if (position < behaviorAdapter.getItemCount()) {
                    dismissGeneratedRuleUndo();
                    selectedPosition = position;
                    showConfigRuleDialog(false, behaviorAdapter.getItem(selectedPosition));
                }
            }
        });
        binding.btnDelete.setVisibility(configRuleId == 0 ? View.GONE : View.VISIBLE);
        binding.btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //删除
                String ruleName = binding.etTitle.getText().toString();
                if (TextUtils.isEmpty(ruleName) && configRuleModel != null) {
                    ruleName = configRuleModel.getRuleName();
                }
                SpannableString spannableString = new SpannableString(String.format(getString(R.string.delete_search_tip), ruleName));
                int startIndex = spannableString.toString().indexOf(ruleName);
                spannableString.setSpan(new StyleSpan(Typeface.BOLD),
                        startIndex, startIndex + ruleName.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                CommonDialog.newInstance()
                        .setContent(spannableString)
                        .setLeftAction(getString(R.string.delete_dialog_cancel))
                        .setCommonAction(getString(R.string.delete_dialog_confirm))
                        .setAutoClose(true)
                        .setCommonActionColor(getColor(R.color.base_font_red))
                        .setCommonActionListener(new CommonDialog.ActionListener() {
                            @Override
                            public void onClick(CommonDialog dialog) {
                                ConfigRuleDataService.deleteConfig(configRuleId, new AsyncCallback<Boolean>() {
                                    @Override
                                    public void onSuccess(Boolean result) {
                                        EventBusUtil.sendEvent(new EventMessage<>(EventCodes.UPDATE_RULE));
                                        finishAct();
                                    }
                                });
                            }
                        }).show(getCtx());

            }
        });
        binding.clTagColor.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //选择颜色
                List<String> colorList = ColorUtil.getColorList();
                colorList.add(0, "");
                SelectColorDialog.create()
                        .setColorList(colorList)
                        .setSelectColor(selectTagColor)
                        .setOnSelectCallback(new SelectColorDialog.OnSelectCallback() {
                            @Override
                            public void onSelect(String color) {
                                selectTagColor = color;
                                binding.ccvTagColor.setColor(color);
                            }
                        })
                        .show(getCtx());
            }
        });
        binding.clClean.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //选择清理时间
                showCleanOptions();
            }
        });
        binding.mbNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String ruleName = binding.etTitle.getText().toString();
                if (TextUtils.isEmpty(ruleName)) {
                    ToastManager.get().showShortToast(getString(R.string.config_next_tip_name));
                    binding.etTitle.requestFocus();
                    return;
                }
                int conditionsCount = conditionsAdapter.getItemCount();
                int behaviorCount = behaviorAdapter.getItemCount();
                String confirmMsg = "";
                if (conditionsCount <= 1) {
                    confirmMsg = getString(R.string.config_next_tip_intercept) + "\n";
                }
                if (behaviorCount > 0 && !binding.switchRetain.isChecked()) {
                    boolean haveEffect = false;
                    for (int i = 0; i < behaviorAdapter.getItemCount(); i++) {
                        BehaviorModel item = behaviorAdapter.getItem(i);
                        if (item == null) return;
                        if (item.getType() == BehaviorModel.BehaviorType.BEHAVIOR_BARRAGE
                                || item.getType() == BehaviorModel.BehaviorType.BEHAVIOR_BROADCAST
                                || item.getType() == BehaviorModel.BehaviorType.BEHAVIOR_COPY
                                || item.getType() == BehaviorModel.BehaviorType.BEHAVIOR_FLOAT_BALL) {
                            haveEffect = true;
                        }
                    }
                    if (!haveEffect) {
                        confirmMsg = confirmMsg + getString(R.string.config_next_tip_no_effect);
                    }
                }
                if (TextUtils.isEmpty(confirmMsg)) {
                    doSave(ruleName);
                } else {
                    CommonDialog.newInstance()
                            .setContent(confirmMsg)
                            .setAutoClose(true)
                            .setContentGravity(Gravity.LEFT)
                            .setLeftAction(getString(R.string.config_next_tip_cancel))
                            .setCommonAction(getString(R.string.config_next_tip_confirm))
                            .setCommonActionListener(new CommonDialog.ActionListener() {
                                @Override
                                public void onClick(CommonDialog dialog) {
                                    doSave(ruleName);
                                }
                            }).show(getCtx());
                }
            }
        });
    }

    public void fillGeneratedRule(ConfigRuleModel draft, String displayApp) {
        dismissGeneratedRuleUndo();
        if (conditionsAdapter.getItemCount() <= 1 && behaviorAdapter.getItemCount() <= 1) {
            applyGeneratedRule(draft, displayApp);
            return;
        }
        List<ConditionsModel> conditions = new ArrayList<>(conditionsAdapter.getDataList());
        List<BehaviorModel> actions = new ArrayList<>(behaviorAdapter.getDataList());
        String previousMarker = configRuleModel == null ? null : configRuleModel.getExtraConfig();
        String previousTitle = binding.etTitle.getText().toString();
        boolean retain = binding.switchRetain.isChecked();
        applyGeneratedRule(draft, displayApp, false);
        String generatedTitle = binding.etTitle.getText().toString();
        generatedRuleUndo = Snackbar.make(binding.getRoot(), R.string.one_line_replaced_inline, 8000)
                .setAnchorView(binding.mbNext)
                .setAction(R.string.one_line_undo, view -> {
                    conditionsAdapter.getDataList().clear();
                    conditionsAdapter.getDataList().addAll(conditions);
                    behaviorAdapter.getDataList().clear();
                    behaviorAdapter.getDataList().addAll(actions);
                    conditionsAdapter.notifyDataSetChanged();
                    behaviorAdapter.notifyDataSetChanged();
                    configRuleModel.setExtraConfig(previousMarker);
                    if (generatedTitle.equals(binding.etTitle.getText().toString())) binding.etTitle.setText(previousTitle);
                    if (binding.switchRetain.isChecked()) binding.switchRetain.setChecked(retain);
                });
        generatedRuleUndo.show();
    }

    private void dismissGeneratedRuleUndo() {
        if (generatedRuleUndo != null) {
            generatedRuleUndo.dismiss();
            generatedRuleUndo = null;
        }
    }

    private void applyGeneratedRule(ConfigRuleModel draft, String displayApp) {
        applyGeneratedRule(draft, displayApp, true);
    }

    private void applyGeneratedRule(ConfigRuleModel draft, String displayApp, boolean showToast) {
        if (configRuleModel == null) configRuleModel = new ConfigRuleModel();
        configRuleModel.setExtraConfig(OneLineRuleDraft.GENERATED_RULE);
        if (TextUtils.isEmpty(binding.etTitle.getText().toString().trim())) {
            binding.etTitle.setText(getString(R.string.one_line_name, displayApp));
        }
        conditionsAdapter.getDataList().clear();
        conditionsAdapter.getDataList().addAll(draft.getConditionList());
        conditionsAdapter.getDataList().add(new ConditionsModel(-1));
        behaviorAdapter.getDataList().clear();
        behaviorAdapter.getDataList().addAll(draft.getBehaviorList());
        behaviorAdapter.getDataList().add(new BehaviorModel(-1));
        conditionsAdapter.notifyDataSetChanged();
        behaviorAdapter.notifyDataSetChanged();
        binding.switchRetain.setChecked(true);
        binding.scrollView.smoothScrollTo(0,0);
        if (showToast) ToastManager.get().showShortToast(getString(R.string.one_line_review_toast));
    }

    private void doSave(String ruleName) {
        if (configRuleModel == null) {
            configRuleModel = new ConfigRuleModel();
        }
        // Restored rules require a separate, explicit action on the rule-list switch.
        // Editing to review their contents must never activate them.
        boolean generated = OneLineRuleDraft.GENERATED_RULE.equals(configRuleModel.getExtraConfig());
        if (generated && configRuleModel.getId() <= 0) {
            configRuleModel.setOpen(false);
        } else if (!generated && (configRuleModel.getId() <= 0 || !configRuleModel.isBackupAppend())) {
            configRuleModel.setOpen(true);
        }
        configRuleModel.setTagColor(selectTagColor);
        configRuleModel.setRetain(binding.switchRetain.isChecked());
        configRuleModel.setPolicy(binding.switchPolicy.isChecked());
        configRuleModel.setCollect(binding.switchCollect.isChecked());
        configRuleModel.setRuleName(ruleName);
        configRuleModel.setConditions(conditionsAdapter.getDataList().subList(0, conditionsAdapter.getItemCount() - 1));
        configRuleModel.setBehaviorModel(behaviorAdapter.getDataList().subList(0, behaviorAdapter.getItemCount() - 1));
        ConfigRuleDataService.insertOrUpdate(configRuleModel, new AsyncCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
//                ToastManager.get().noticeShortMessage(getString(R.string.config_next_tip_save_suc));
                EventBusUtil.sendEvent(new EventMessage<>(EventCodes.UPDATE_RULE));
                finishAct();
            }
        });
    }

    private void showCleanOptions() {
        if (cleanOptionsDialog == null) {
            cleanOptionsDialog = new SelectOptionsDialog(OptionModel.getModelList());
            cleanOptionsDialog.setOnCallback(new SelectOptionsDialog.OnCallback() {
                @Override
                public void onResult(int index, OptionDataSet optionDataSet) {
                    if (configRuleModel != null) {
                        configRuleModel.setCleanTime(optionDataSet.getValue());
                    }
                    binding.tvCleanTime.setText(optionDataSet.getCharSequence());
                }
            });
        }
        if (configRuleModel != null)
            cleanOptionsDialog.setSelectValue(configRuleModel.getCleanTime());
        cleanOptionsDialog.show(getCtx());

    }

    @Override
    protected void initData() {
        if (configRuleId > 0) {
            ConfigRuleDataService.findById(configRuleId, new AsyncCallback<ConfigRuleModel>() {
                @Override
                public void onSuccess(ConfigRuleModel result) {
                    initConfigData(result);
                }
            });
        } else if (copyRuleId > 0) {
            ConfigRuleDataService.findById(copyRuleId, new AsyncCallback<ConfigRuleModel>() {
                @Override
                public void onSuccess(ConfigRuleModel result) {
                    result.setId(0);
                    result.setRuleName("Copy " + result.getRuleName());
                    initConfigData(result);
                }
            });
        } else if (!TextUtils.isEmpty(fastRuleName)) {
            initConfigData(tmpConfigRuleMode.copyModel());
            tmpConfigRuleMode = null;
        } else {
            this.configRuleModel = new ConfigRuleModel();
        }
    }

    private void initConfigData(ConfigRuleModel model) {
        if (model == null) {
            return;
        }
        this.configRuleModel = model;
        binding.etTitle.setText(configRuleModel.getRuleName());
        List<ConditionsModel> conditionList = configRuleModel.getConditionList();
        conditionsAdapter.getDataList().addAll(0, conditionList);
        conditionsAdapter.notifyDataSetChanged();
        List<BehaviorModel> behaviorList = configRuleModel.getBehaviorList();
        behaviorAdapter.getDataList().addAll(0, behaviorList);
        behaviorAdapter.notifyDataSetChanged();
        binding.switchRetain.setChecked(configRuleModel.isRetain());
        binding.switchPolicy.setChecked(configRuleModel.isPolicy());
        binding.switchCollect.setChecked(configRuleModel.isCollect());
        this.selectTagColor = configRuleModel.getTagColor();
        binding.ccvTagColor.setColor(configRuleModel.getTagColor());
        binding.tvCleanTime.setText(OptionModel.getNameByValue(configRuleModel.getCleanTime()));
    }

    private void showConfigRuleDialog(boolean isConditions, Object result) {
        configRuleDialog = new ConfigRuleDialog();
        configRuleDialog.setOnCallback(this);
        List<Integer> selectTypeList = new ArrayList<>();
        if (isConditions) {
            for (int i = 0; i < conditionsAdapter.getItemCount(); i++) {
                ConditionsModel item = conditionsAdapter.getItem(i);
                selectTypeList.add(item.getType());
            }
        } else {
            for (int i = 0; i < behaviorAdapter.getItemCount(); i++) {
                BehaviorModel item = behaviorAdapter.getItem(i);
                selectTypeList.add(item.getType());
            }
        }
        configRuleDialog.setBaseInfo(isConditions, result, selectTypeList);
        configRuleDialog.show(this);
    }

    @Override
    public void onResult(boolean isConditions, Object result) {
        configRuleDialog.dismiss();
        if (isConditions) {
            if (result instanceof ConditionsModel) {
                ConditionsModel conditionsModel = (ConditionsModel) result;
                if (selectedPosition > -1) {
                    conditionsAdapter.getDataList().set(selectedPosition, conditionsModel);
                    conditionsAdapter.notifyItemChanged(selectedPosition);
                } else {
                    conditionsAdapter.getDataList().add(
                            conditionsAdapter.getItemCount() - 1,
                            conditionsModel);
                    conditionsAdapter.notifyDataSetChanged();
                    binding.scrollView.fullScroll(View.FOCUS_DOWN);
                }
            }
        } else {
            if (result instanceof BehaviorModel) {
                BehaviorModel behaviorModel = (BehaviorModel) result;
                if (selectedPosition > -1) {
                    behaviorAdapter.getDataList().set(selectedPosition, behaviorModel);
                    behaviorAdapter.notifyItemChanged(selectedPosition);
                } else {
                    behaviorAdapter.getDataList().add(
                            behaviorAdapter.getItemCount() - 1,
                            behaviorModel);
                    behaviorAdapter.notifyDataSetChanged();
                    binding.scrollView.fullScroll(View.FOCUS_DOWN);
                }
            }
        }
        selectedPosition = -1;
    }

    @Override
    public void onDelete(boolean isConditions) {
        configRuleDialog.dismiss();
        if (isConditions) {
            if (selectedPosition > -1 && selectedPosition < conditionsAdapter.getItemCount()) {
                conditionsAdapter.removeItem(selectedPosition);
            }
        } else {
            if (selectedPosition > -1 && selectedPosition < behaviorAdapter.getItemCount()) {
                behaviorAdapter.removeItem(selectedPosition);
            }
        }
        selectedPosition = -1;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 6678 && resultCode == RESULT_OK) {
            //选择通信录后返回
            Uri contactData = data.getData();
            EventBusUtil.sendEvent(new EventMessage<Uri>(EventCodes.PHONE_SELECTED_RESULT, contactData));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        CacheMemory.cacheData.clear();
    }
}
