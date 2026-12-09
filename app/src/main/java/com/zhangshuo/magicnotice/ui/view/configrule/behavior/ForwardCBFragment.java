package com.zhangshuo.magicnotice.ui.view.configrule.behavior;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.zhangshuo.common.base.BaseFragment;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.FragmentCbForwardBinding;
import com.zhangshuo.magicnotice.ui.model.behavior.ForwardBehaviorModel;
import com.zhangshuo.magicnotice.ui.view.configrule.IConfigRule;

public final class ForwardCBFragment extends BaseFragment<FragmentCbForwardBinding> implements IConfigRule {
    private static final int SMS_PERMISSION = 740;
    private ForwardBehaviorModel initial = new ForwardBehaviorModel();
    private boolean smsSelected;

    @Override protected void reSavedInstanceState(Bundle state) {
        smsSelected = state == null ? initial.isSms() : state.getBoolean("forwardSmsSelected", initial.isSms());
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("forwardSmsSelected", smsSelected);
    }

    @Override protected void initView() {
        binding.forwardUrl.setText(initial.getWebhookUrl());
        binding.forwardHeaders.setText(initial.getHeaders());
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
        String headers = binding.forwardHeaders.getText().toString();
        try { ForwardBehaviorModel.validateUrl(url); }
        catch (IllegalArgumentException invalid) {
            binding.forwardUrl.setError(getString(R.string.forward_url_invalid));
            return null;
        }
        try { ForwardBehaviorModel.parseHeaders(headers); }
        catch (IllegalArgumentException invalid) {
            binding.forwardHeaders.setError(getString(R.string.forward_header_invalid));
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
