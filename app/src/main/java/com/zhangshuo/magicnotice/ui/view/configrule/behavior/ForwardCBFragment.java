package com.zhangshuo.magicnotice.ui.view.configrule.behavior;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ScrollView;

import java.util.ArrayList;
import android.text.TextUtils;

import androidx.core.content.ContextCompat;

import com.zhangshuo.common.base.BaseFragment;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.FragmentCbForwardBinding;
import com.zhangshuo.magicnotice.databinding.ItemForwardHeaderBinding;
import com.zhangshuo.magicnotice.ui.model.behavior.ForwardBehaviorModel;
import com.zhangshuo.magicnotice.ui.view.configrule.IConfigRule;

public final class ForwardCBFragment extends BaseFragment<FragmentCbForwardBinding> implements IConfigRule {
    private static final int SMS_PERMISSION = 740;
    private static final int MAX_HEADERS = 12;
    private final ArrayList<ItemForwardHeaderBinding> headers = new ArrayList<>();
    private ArrayList<String> restoredHeaders;
    private ForwardBehaviorModel initial = new ForwardBehaviorModel();
    private boolean smsSelected;

    @Override protected void reSavedInstanceState(Bundle state) {
        smsSelected = state == null ? initial.isSms() : state.getBoolean("forwardSmsSelected", initial.isSms());
        restoredHeaders = state == null ? null : state.getStringArrayList("forwardHeaderRows");
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("forwardSmsSelected", smsSelected);
        if (!headers.isEmpty()) state.putStringArrayList("forwardHeaderRows", readHeaderRows());
    }

    @Override protected void initView() {
        binding.forwardUrl.setText(initial.getWebhookUrl());
        headers.clear();
        if (restoredHeaders != null) {
            for (String row : restoredHeaders) addHeaderRow(row);
        } else {
            for (String row : initial.getHeaders().split("\\r?\\n", -1)) addHeaderRow(row);
        }
        if (headers.isEmpty()) addHeaderRow("");
        binding.forwardAddHeader.setOnClickListener(v -> {
            if (headers.size() >= MAX_HEADERS) return;
            addHeaderRow("");
            ItemForwardHeaderBinding row = headers.get(headers.size() - 1);
            row.forwardHeaderValue.requestFocus();
            binding.forwardHeaderScroll.post(() -> {
                if (getView() != null) binding.forwardHeaderScroll.fullScroll(ScrollView.FOCUS_DOWN);
            });
        });
        binding.forwardPhone.setText(initial.getPhone());
        binding.forwardWebhook.setOnClickListener(v -> selectChannel(false));
        binding.forwardSms.setOnClickListener(v -> selectChannel(true));
        selectChannel(smsSelected);
    }

    @Override protected void initData() {}
    @Override public BaseFragment getFragment() { return this; }
    @Override public void onInitData(Object old) { if (old instanceof ForwardBehaviorModel) initial = (ForwardBehaviorModel) old; }

    private void selectChannel(boolean sms) {
        smsSelected = sms;
        binding.forwardWebhook.setChecked(!sms);
        binding.forwardSms.setChecked(sms);
        binding.forwardWebhookFields.setVisibility(sms ? View.GONE : View.VISIBLE);
        binding.forwardSmsFields.setVisibility(sms ? View.VISIBLE : View.GONE);
    }

    private void addHeaderRow(String text) {
        if (headers.size() >= MAX_HEADERS) return;
        ItemForwardHeaderBinding row = ItemForwardHeaderBinding.inflate(
                LayoutInflater.from(requireContext()), binding.forwardHeaderRows, false);
        row.forwardHeaderValue.setText(text);
        headers.add(row);
        binding.forwardHeaderRows.addView(row.getRoot());
        row.forwardRemoveHeader.setOnClickListener(v -> {
            if (headers.size() == 1) row.forwardHeaderValue.setText("");
            else {
                headers.remove(row);
                binding.forwardHeaderRows.removeView(row.getRoot());
            }
            binding.forwardHeaderError.setVisibility(View.GONE);
            updateHeaderArea();
        });
        updateHeaderArea();
    }

    private void updateHeaderArea() {
        ViewGroup.LayoutParams lp = binding.forwardHeaderScroll.getLayoutParams();
        lp.height = Math.round(Math.min(3, headers.size()) * 48 * getResources().getDisplayMetrics().density);
        binding.forwardHeaderScroll.setLayoutParams(lp);
        binding.forwardAddHeader.setEnabled(headers.size() < MAX_HEADERS);
    }

    private ArrayList<String> readHeaderRows() {
        ArrayList<String> result = new ArrayList<>(headers.size());
        for (ItemForwardHeaderBinding row : headers) result.add(row.forwardHeaderValue.getText().toString());
        return result;
    }

    @Override public Object onResultData() {
        if (smsSelected) {
            String phone = binding.forwardPhone.getText().toString();
            if (!ForwardBehaviorModel.validPhone(phone)) {
                binding.forwardPhone.setError(getString(R.string.forward_phone_invalid));
                return null;
            }
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.SEND_SMS)
                    != PackageManager.PERMISSION_GRANTED) {
                binding.forwardPhone.setError(getString(R.string.forward_sms_permission));
                requestPermissions(new String[]{Manifest.permission.SEND_SMS}, SMS_PERMISSION);
                return null;
            }
            return new ForwardBehaviorModel(ForwardBehaviorModel.SMS, "", "", phone);
        }
        String url = binding.forwardUrl.getText().toString();
        String headers = TextUtils.join("\n", readHeaderRows());
        try { ForwardBehaviorModel.validateUrl(url); }
        catch (IllegalArgumentException invalid) {
            binding.forwardUrl.setError(getString(R.string.forward_url_invalid));
            return null;
        }
        try { ForwardBehaviorModel.parseHeaders(headers); }
        catch (IllegalArgumentException invalid) {
            binding.forwardHeaderError.setVisibility(View.VISIBLE);
            return null;
        }
        return new ForwardBehaviorModel(ForwardBehaviorModel.WEBHOOK, url, headers, "");
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if (code == SMS_PERMISSION && getView() != null && grants.length > 0
                && grants[0] == PackageManager.PERMISSION_GRANTED) binding.forwardPhone.setError(null);
    }
}
