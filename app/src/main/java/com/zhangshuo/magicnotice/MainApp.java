package com.zhangshuo.magicnotice;

import android.content.Context;
import android.content.res.Configuration;

import androidx.multidex.MultiDexApplication;

import com.zhangshuo.common.AppUtil;
import com.zhangshuo.common.router.RouterUtil;
import com.zhangshuo.magicnotice.notice.NotificationHelper;
import com.zhangshuo.magicnotice.config.RoutePaths;
import com.zhangshuo.magicnotice.util.ConfigInit;
import com.zhangshuo.magicnotice.util.FingerPrintUtil;

import java.util.Locale;

public class MainApp extends MultiDexApplication {

    @Override
    protected void attachBaseContext(Context base) {
        Locale locale = ConfigInit.isBuildTypeZH() ? Locale.SIMPLIFIED_CHINESE : Locale.ENGLISH;
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        super.attachBaseContext(base.createConfigurationContext(configuration));
    }

    @Override
    public void onCreate() {
        super.onCreate();

        AppUtil.get().init(this);
        RouterUtil.get().init(this, RoutePaths.class);
        FingerPrintUtil.get().init();
        NotificationHelper.get().refreshKeepAliveNotification(this);
    }
}
