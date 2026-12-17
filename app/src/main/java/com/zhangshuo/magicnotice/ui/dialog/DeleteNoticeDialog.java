package com.zhangshuo.magicnotice.ui.dialog;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import com.blankj.utilcode.util.AppUtils;
import com.zhangshuo.common.dialog.BaseBottomDialog;
import com.zhangshuo.common.dialog.CommonDialog;
import com.zhangshuo.common.dialog.LoadingFactory;
import com.zhangshuo.common.model.EventMessage;
import com.zhangshuo.common.pick.picker.BasePicker;
import com.zhangshuo.common.pick.picker.TimePicker;
import com.zhangshuo.common.pick.widget.DefaultCenterDecoration;
import com.zhangshuo.common.pick.widget.PickerView;
import com.zhangshuo.common.toast.ToastManager;
import com.zhangshuo.common.util.AsyncCallback;
import com.zhangshuo.common.util.EventBusUtil;
import com.zhangshuo.common.util.StringUtil;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.config.EventCodes;
import com.zhangshuo.magicnotice.databinding.DialogDeleteNoticeBinding;
import com.zhangshuo.magicnotice.db.model.CountInfo;
import com.zhangshuo.magicnotice.db.model.HomeCleanupPreview;
import com.zhangshuo.magicnotice.db.service.NotificationDataService;
import com.zhangshuo.magicnotice.util.HomeCleanupCutoff;
import com.zhangshuo.magicnotice.util.TimeUtil;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

public class DeleteNoticeDialog extends BaseBottomDialog<DialogDeleteNoticeBinding> {


    private SelectAppDialog selectAppDialog;
    private List<String> selectPkgNameList = new ArrayList<>();
    private List<String> selectAppNameList = new ArrayList<>();

    private SelectRuleDialog selectRuleDialog;
    private List<Integer> selectRuleIdList = new ArrayList<>();
    private List<String> selectRuleNameList = new ArrayList<>();
    private static final String ARG_FROM_HOME = "from_home";
    private static final String ARG_INITIAL_PACKAGE = "initial_package";
    private TimePicker timePicker;
    private boolean fromHome;
    private boolean homeCleanupBusy;
    private boolean appFilterInitialized;

    public static DeleteNoticeDialog forHome(String initialPackageName) {
        DeleteNoticeDialog dialog = new DeleteNoticeDialog();
        Bundle args = new Bundle();
        args.putBoolean(ARG_FROM_HOME, true);
        args.putString(ARG_INITIAL_PACKAGE, initialPackageName);
        dialog.setArguments(args);
        return dialog;
    }

    private void readArguments() {
        Bundle args = getArguments();
        fromHome = args != null && args.getBoolean(ARG_FROM_HOME);
        if (appFilterInitialized || args == null) return;
        appFilterInitialized = true;
        String initialPackageName = args.getString(ARG_INITIAL_PACKAGE);
        if (!TextUtils.isEmpty(initialPackageName)) {
            selectPkgNameList.add(initialPackageName);
            String name = AppUtils.getAppName(initialPackageName);
            selectAppNameList.add(TextUtils.isEmpty(name) ? initialPackageName : name);
        }
    }

    private void renderAppFilter() {
        if (selectPkgNameList.isEmpty()) {
            binding.tvFilterApp.setText(getText(R.string.search_filter_all_app));
        } else if (selectPkgNameList.size() == 1 && !selectAppNameList.isEmpty()) {
            binding.tvFilterApp.setText(selectAppNameList.get(0));
        } else {
            binding.tvFilterApp.setText(getString(R.string.delete_dialog_select_app,
                    String.valueOf(selectPkgNameList.size())));
        }
    }

    @Override
    public void initView() {
        readArguments();
        renderAppFilter();
        if (fromHome) binding.tvFilterTime.setText(R.string.home_cleanup_date_hint);
        binding.tvCancel.setOnClickListener(v -> close());
        binding.tvConfirm.setOnClickListener(v -> {
            if (fromHome) previewHomeCleanup();
            else doDelete();
        });

        binding.tvFilterApp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectAppDialog == null) {
                    selectAppDialog = new SelectAppDialog(false);
                    selectAppDialog.setOnCallback(new SelectAppDialog.OnCallback() {
                        @Override
                        public void onResult(List<String> packageNameList, List<String> nameList) {
                            selectPkgNameList.clear();
                            selectPkgNameList.addAll(packageNameList);
                            selectAppNameList.clear();
                            selectAppNameList.addAll(nameList);
                            renderAppFilter();
                        }
                    });
                }
                selectAppDialog.setSelectedPackageNameList(selectPkgNameList);
                selectAppDialog.show(getContext());
            }
        });
        binding.tvFilterRule.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectRuleDialog == null) {
                    selectRuleDialog = new SelectRuleDialog(false);
                    selectRuleDialog.setOnCallback(new SelectRuleDialog.OnCallback() {
                        @Override
                        public void onResult(List<Integer> ruleIdList, List<String> ruleNameList) {
                            selectRuleIdList.clear();
                            selectRuleIdList.addAll(ruleIdList);
                            selectRuleNameList.clear();
                            selectRuleNameList.addAll(ruleNameList);
                            if (selectRuleIdList.isEmpty()) {
                                binding.tvFilterRule.setText(getText(R.string.search_filter_all_rule));
                            } else {
                                binding.tvFilterRule.setText(String.format(getString(R.string.delete_dialog_select_rule), selectRuleIdList.size() + ""));
                            }
                        }
                    });
                }
                selectRuleDialog.setSelectedIdList(selectRuleIdList);
                selectRuleDialog.show(getContext());
            }
        });

        //处理日期
        timePicker = createTimePicker();
        binding.flFilterTime.addView(timePicker.view());
    }

    private TimePicker createTimePicker() {
        long startTime = 0;
        long endTime = 0;
        try {
            PackageInfo packageInfo = getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0);
            startTime = packageInfo.firstInstallTime;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }
        Calendar calendar = Calendar.getInstance();
        if (!fromHome) calendar.add(Calendar.DAY_OF_MONTH, 1);
        endTime = calendar.getTimeInMillis();
        TimePicker.Builder builder = new TimePicker.Builder(getContext(), TimePicker.TYPE_DATE, null)
                .dialog(null)
                .setRangDate(fromHome ? Math.min(startTime, endTime) : startTime, endTime);
        if (fromHome) builder.setSelectedDate(endTime);
        return builder
                .setInterceptor(new BasePicker.Interceptor() {
                    @Override
                    public void intercept(PickerView pickerView, LinearLayout.LayoutParams params) {
                        DefaultCenterDecoration mDefaultCenterDecoration = new DefaultCenterDecoration(getContext());
                        mDefaultCenterDecoration.setLineColor(Color.parseColor("#EAEBED"));
                        pickerView.setCenterDecoration(mDefaultCenterDecoration);
                        pickerView.setColor(Color.parseColor("#0081FF"), Color.parseColor("#989CA8"));
                        pickerView.setVisibleItemCount(5);
                        pickerView.setTextSize(14, 18);
                        pickerView.setItemSize(30);
                    }
                })
                .create();
    }

    private void previewHomeCleanup() {
        if (homeCleanupBusy) return;
        final long picked = timePicker.getSelectedDates().getTime();
        final long cutoff = HomeCleanupCutoff.beforeLocalDate(picked, TimeZone.getDefault());
        final List<String> packages = new ArrayList<>(selectPkgNameList);
        final List<Integer> rules = new ArrayList<>(selectRuleIdList);
        final String appLabel = packages.isEmpty() ? getString(R.string.search_filter_all_app) :
                binding.tvFilterApp.getText().toString();
        final String ruleLabel = rules.isEmpty() ? getString(R.string.search_filter_all_rule) :
                String.format(getString(R.string.delete_dialog_select_rule), String.valueOf(rules.size()));
        homeCleanupBusy = true;
        NotificationDataService.previewHomeCleanup(packages, rules, cutoff, new AsyncCallback<HomeCleanupPreview>() {
            @Override
            public void onSuccess(HomeCleanupPreview preview) {
                homeCleanupBusy = false;
                if (!binding.getRoot().isAttachedToWindow()) return;
                if (preview.matchingCount == 0) {
                    ToastManager.get().noticeShortMessage(getString(R.string.home_cleanup_empty));
                    return;
                }
                String range = getString(R.string.home_cleanup_preview, appLabel, ruleLabel,
                        TimeUtil.formatYMDTime(picked), preview.matchingCount);
                CommonDialog.newInstance()
                        .setTitle(getString(R.string.set_clean_tip_title))
                        .setContent(range)
                        .setLeftAction(getString(R.string.set_clean_tip_cancel))
                        .setContentGravity(Gravity.START)
                        .setCommonAction(getString(R.string.set_clean_tip_confirm))
                        .setCommonActionColor(getContext().getColor(R.color.base_color_red))
                        .setCommonActionListener(dialog -> {
                            if (homeCleanupBusy) return;
                            homeCleanupBusy = true;
                            LoadingFactory.showLoadingDialog(getContext(), getString(R.string.delete_delete_loading), false);
                            NotificationDataService.confirmHomeCleanup(packages, rules, cutoff, preview,
                                    new AsyncCallback<Boolean>() {
                                        @Override
                                        public void onSuccess(Boolean deleted) {
                                            homeCleanupBusy = false;
                                            LoadingFactory.dismissLoadingDialog();
                                            ToastManager.get().noticeShortMessage(StringUtil.getString(deleted
                                                    ? R.string.set_clean_tip_done : R.string.home_cleanup_changed));
                                            if (deleted) {
                                                EventBusUtil.sendEvent(new EventMessage<>(EventCodes.UPDATE_INDEX_NOTIFICATION));
                                            }
                                        }

                                        @Override
                                        public void onError(Throwable error) {
                                            homeCleanupBusy = false;
                                            LoadingFactory.dismissLoadingDialog();
                                            ToastManager.get().noticeShortMessage(StringUtil.getString(R.string.home_cleanup_error));
                                        }
                                    });
                        }).show(getContext());
            }

            @Override
            public void onError(Throwable error) {
                homeCleanupBusy = false;
                if (binding.getRoot().isAttachedToWindow()) {
                    ToastManager.get().noticeShortMessage(StringUtil.getString(R.string.home_cleanup_error));
                }
            }
        });
    }

    private void doDelete() {
        long time = timePicker.getSelectedDates().getTime();
        String timeStr = TimeUtil.formatYMDTime(time);
        String appNameStr = new String();
        String ruleNameStr = new String();
        for (int i = 0; i < selectAppNameList.size() && i < 3; i++) {
            appNameStr = appNameStr + "," + selectAppNameList.get(i);
        }
        if (TextUtils.isEmpty(appNameStr)) {
            appNameStr = getString(R.string.search_filter_all_app);
        } else {
            appNameStr = appNameStr.substring(1);
            if (selectAppNameList.size() > 3) {
                appNameStr = appNameStr + "..." + String.format(getString(R.string.delete_dialog_select_app), selectAppNameList.size() + "");
            }
        }
        for (int i = 0; i < selectRuleNameList.size() && i < 3; i++) {
            ruleNameStr = ruleNameStr + "," + selectRuleNameList.get(i);
        }
        if (TextUtils.isEmpty(ruleNameStr)) {
            ruleNameStr = getString(R.string.search_filter_all_rule);
        } else {
            ruleNameStr = ruleNameStr.substring(1);
            if (selectRuleNameList.size() > 3) {
                ruleNameStr = ruleNameStr + "..." + String.format(getString(R.string.delete_dialog_select_rule), selectRuleNameList.size() + "");
            }
        }
        String content = "\n\t\t应用· " + appNameStr;
        content = content + "\n\t\t规则· " + ruleNameStr;
        content = content + "\n\t\t时间· " + String.format(getString(R.string.set_clean_tip_time), timeStr) + "\n";
        SpannableString spannableString = new SpannableString(String.format(getString(R.string.set_clean_tip_content), content));
        int startIndex = spannableString.toString().indexOf(content);
        spannableString.setSpan(new StyleSpan(Typeface.BOLD), startIndex, startIndex + content.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        spannableString.setSpan(new AbsoluteSizeSpan(12, true), startIndex, startIndex + content.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        CommonDialog.newInstance()
                .setContent(spannableString)
                .setTitle(getString(R.string.set_clean_tip_title))
                .setLeftAction(getString(R.string.set_clean_tip_cancel))
                .setContentGravity(Gravity.START)
                .setCommonAction(getString(R.string.set_clean_tip_confirm))
                .setCommonActionColor(getContext().getColor(R.color.base_color_red))
                .setCommonActionListener(new CommonDialog.ActionListener() {
                    @Override
                    public void onClick(CommonDialog dialog) {
                        LoadingFactory.showLoadingDialog(getContext(), getString(R.string.delete_delete_loading), false);
                        NotificationDataService.deleteWithConditions(
                                selectPkgNameList, selectRuleIdList, time, new AsyncCallback<CountInfo>() {
                                    @Override
                                    public void onSuccess(CountInfo result) {
                                        LoadingFactory.dismissLoadingDialog();
                                        ToastManager.get().noticeShortMessage(StringUtil.getString(R.string.set_clean_tip_done));
                                        EventBusUtil.sendEvent(new EventMessage<>(EventCodes.UPDATE_INDEX_NOTIFICATION));
                                    }
                                });
                    }
                }).show(getContext());
    }
}
