package com.zhangshuo.magicnotice.ui.model.behavior;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.SmsManager;
import android.telephony.SubscriptionManager;

import androidx.core.content.ContextCompat;

import com.zhangshuo.common.AppUtil;
import com.zhangshuo.common.util.LogUtils;
import com.zhangshuo.magicnotice.db.model.NotificationData;
import com.zhangshuo.magicnotice.ui.model.BehaviorModel;

import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class ForwardBehaviorModel extends BehaviorModel {
    public static final String WEBHOOK = "webhook";
    public static final String SMS = "sms";
    private static final ThreadPoolExecutor QUEUE = new ThreadPoolExecutor(1, 2, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<>(32));
    private static final Pattern VERIFICATION = Pattern.compile(
            "(?i)验证码|驗證碼|动态码|動態碼|一次性密码|校验码|口令码|verification code|security code|one[- ]time (?:code|password|passcode)|\\botp\\b");
    private String channel = WEBHOOK, webhookUrl = "", headers = "", phone = "";

    public ForwardBehaviorModel() { super(BehaviorType.BEHAVIOR_FORWARD); }

    public ForwardBehaviorModel(String channel, String webhookUrl, String headers, String phone) {
        this();
        this.channel = channel;
        if (SMS.equals(channel)) this.phone = phone.trim();
        else {
            this.webhookUrl = webhookUrl.trim();
            this.headers = headers.trim();
        }
    }

    public boolean isSms() { return SMS.equals(channel); }
    public String getWebhookUrl() { return webhookUrl == null ? "" : webhookUrl; }
    public String getHeaders() { return headers == null ? "" : headers; }
    public String getPhone() { return phone == null ? "" : phone; }

    public static URI validateUrl(String value) {
        URI uri = URI.create(value.trim());
        if ((!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawFragment() != null
                || uri.getPort() > 65535 || value.length() > 2048) throw new IllegalArgumentException();
        return uri;
    }

    public static Map<String, String> parseHeaders(String value) {
        Map<String, String> result = new LinkedHashMap<>();
        if (value.length() > 3072) throw new IllegalArgumentException();
        for (String line : value.split("\\r?\\n")) {
            if (line.trim().isEmpty()) continue;
            int colon = line.indexOf(':');
            if (colon < 1) throw new IllegalArgumentException();
            String name = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String body = line.substring(colon + 1).trim();
            if (!name.matches("[a-z0-9!#$%&'*+.^_|~-]+")
                    || Pattern.compile("[\\x00-\\x1F\\x7F]").matcher(body).find()
                    || name.matches("content-type|host|content-length|connection|transfer-encoding|proxy-.*")
                    || result.containsKey(name) || result.size() >= 12) throw new IllegalArgumentException();
            result.put(name, body);
        }
        return result;
    }

    public static boolean validPhone(String value) {
        return value.trim().matches("\\+?[0-9]{7,15}");
    }

    @Override public boolean isEmpty() {
        if (isSms()) return !validPhone(getPhone());
        if (!WEBHOOK.equals(channel)) return true;
        try {
            validateUrl(getWebhookUrl());
            parseHeaders(getHeaders());
            return false;
        } catch (IllegalArgumentException invalid) {
            return true;
        }
    }

    @Override public void exec(NotificationData n) {
        if (n == null || isEmpty()) return;
        Context context = AppUtil.get().getApplication();
        String p = text(n.getPackageName()), title = text(n.getTitle()), body = text(n.getContent());
        if (p.equals(context.getPackageName()) || (title.isEmpty() && body.isEmpty())
                || VERIFICATION.matcher(title + "\n" + body).find()) return;
        try {
            QUEUE.execute(() -> {
                try {
                    if (isSms()) sendSms(context, title, body);
                    else sendWebhook(n, p, title, body);
                } catch (Exception error) {
                    // Never record notification text, addresses, or custom headers.
                    LogUtils.w("forward failed: " + error.getClass().getSimpleName());
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException full) {
            LogUtils.w("forward queue full");
        }
    }

    private void sendWebhook(NotificationData n, String packageName, String title, String body) throws Exception {
        JSONObject message = new JSONObject();
        message.put("appName", text(n.getAppName()));
        message.put("packageName", packageName);
        message.put("title", title);
        message.put("body", body);
        message.put("timestamp", n.getPostTime());
        byte[] bytes = message.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection connection = (HttpURLConnection) validateUrl(getWebhookUrl()).toURL().openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            for (Map.Entry<String, String> header : parseHeaders(getHeaders()).entrySet()) {
                connection.setRequestProperty(header.getKey(), header.getValue());
            }
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream stream = connection.getOutputStream()) { stream.write(bytes); }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) LogUtils.w("forward webhook HTTP status=" + status);
        } finally {
            connection.disconnect();
        }
    }

    private void sendSms(Context context, String title, String body) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) return;
        SmsManager manager = SmsManager.getDefault();
        if (Build.VERSION.SDK_INT >= 24) {
            int subscription = SubscriptionManager.getDefaultSmsSubscriptionId();
            if (subscription < 0) {
                LogUtils.w("forward SMS missing default subscription");
                return;
            }
            manager = SmsManager.getSmsManagerForSubscriptionId(subscription);
        }
        String message = title.isEmpty() ? body : body.isEmpty() ? title : title + "\n" + body;
        ArrayList<String> parts = manager.divideMessage(message);
        if (parts.size() == 1) manager.sendTextMessage(getPhone(), null, parts.get(0), null, null);
        else if (!parts.isEmpty()) manager.sendMultipartTextMessage(getPhone(), null, parts, null, null);
    }

    private static String text(String value) { return value == null ? "" : value; }
}
