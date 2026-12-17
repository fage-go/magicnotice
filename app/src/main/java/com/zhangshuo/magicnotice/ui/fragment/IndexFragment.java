package com.zhangshuo.magicnotice.ui.fragment;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.alibaba.android.arouter.facade.annotation.Route;
import com.google.android.material.tabs.TabLayout;
import com.zhangshuo.common.base.BaseFragment;
import com.zhangshuo.common.model.EventMessage;
import com.zhangshuo.common.router.RouterUtil;
import com.zhangshuo.common.util.AsyncCallback;
import com.zhangshuo.common.util.LocalDataUtil;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.config.EventCodes;
import com.zhangshuo.magicnotice.config.LocalDataKeys;
import com.zhangshuo.magicnotice.config.RoutePaths;
import com.zhangshuo.magicnotice.databinding.FragmentIndexBinding;
import com.zhangshuo.magicnotice.db.model.CountInfo;
import com.zhangshuo.magicnotice.db.service.NotificationDataService;
import com.zhangshuo.magicnotice.db.service.TabDataService;
import com.zhangshuo.magicnotice.ui.activity.SearchActivity;
import com.zhangshuo.magicnotice.ui.dialog.DeleteNoticeDialog;
import com.zhangshuo.magicnotice.ui.model.PinnedAppOrder;
import com.zhangshuo.magicnotice.ui.model.TabInfo;

import java.util.ArrayList;
import java.util.List;

@Route(path = RoutePaths.APP_FRAGMENT_INDEX)
public class IndexFragment extends BaseFragment<FragmentIndexBinding> {

    private List<TabInfo> tabInfoList = new ArrayList<>();
    private final MutableLiveData<Boolean> appSidebarVisible = new MutableLiveData<>();
    private final MutableLiveData<List<String>> pinnedApps = new MutableLiveData<>();
    private int unreadRequest;
    private boolean needResetTab = false;
    private FragmentStateAdapter adapter;

    @Override
    protected void initView() {
        pinnedApps.setValue(PinnedAppOrder.decode(
                LocalDataUtil.get().getData(LocalDataKeys.SKEY_HOME_PINNED_APPS, "")));
        binding.emptyAppSidebar.btnGroupSettings.setOnClickListener(v -> openGroupSettings());
        binding.emptyAppSidebar.sidebarAllApps.icon.setImageResource(R.drawable.ic_all_apps);
        binding.emptyAppSidebar.sidebarAllApps.label.setText(R.string.home_all_apps);
        binding.emptyAppSidebar.sidebarAllApps.tile.setBackgroundResource(R.drawable.bg_content_round);
        binding.emptyAppSidebar.sidebarAllApps.badge.setVisibility(View.GONE);
        binding.emptyAppSidebar.sidebarAllApps.getRoot().setSelected(true);
        setSidebarVisible(LocalDataUtil.get().getData(LocalDataKeys.BKEY_SHOW_APP_SIDEBAR, false));
        binding.btnAppSidebar.setOnClickListener(v -> {
            boolean visible = !Boolean.TRUE.equals(appSidebarVisible.getValue());
            LocalDataUtil.get().saveData(LocalDataKeys.BKEY_SHOW_APP_SIDEBAR, visible);
            setSidebarVisible(visible);
        });
        binding.tvTitle.getPaint().setFakeBoldText(true);
        binding.flCleanData.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DeleteNoticeDialog.forHome(getCurrentAppPackage()).show(getCtx());
            }
        });
        binding.flSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Bundle filters = new Bundle();
                filters.putString(SearchActivity.EXTRA_PACKAGE_NAME, getCurrentAppPackage());
                RouterUtil.get().navigation(RoutePaths.APP_ACTIVITY_SEARCH, filters);
            }
        });
        adapter = new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                return IndexItemFragment.buildIndexItemFragment(tabInfoList.get(position));
            }

            @Override
            public int getItemCount() {
                return tabInfoList.size();
            }

            @Override
            public long getItemId(int position) {
                return tabInfoList.get(position).getId();
            }

            @Override
            public boolean containsItem(long itemId) {
                for (TabInfo tab : tabInfoList) {
                    if (tab.getId() == itemId) return true;
                }
                return false;
            }
        };
        binding.viewPager.setAdapter(adapter);
        binding.viewPager.setOrientation(ViewPager2.ORIENTATION_HORIZONTAL);
        binding.tabLayout.setOnTabDoubleTapListener(this::scrollTabToTop);
        binding.tabLayout.bindViewPager2(binding.viewPager, tabInfoList);
    }

    private void setSidebarVisible(boolean visible) {
        appSidebarVisible.setValue(visible);
        renderEmptyAppSidebar();
        binding.btnAppSidebar.setSelected(visible);
        binding.btnAppSidebar.setContentDescription(getString(
                visible ? R.string.home_sidebar_close : R.string.home_sidebar_open));
    }

    private void renderEmptyAppSidebar() {
        boolean show = tabInfoList.isEmpty() && Boolean.TRUE.equals(appSidebarVisible.getValue());
        binding.emptyAppSidebar.getRoot().setVisibility(show ? View.VISIBLE : View.GONE);
    }

    void openGroupSettings() {
        needResetTab = true;
        RouterUtil.get().navigation(RoutePaths.APP_ACTIVITY_TAB_CONFIG);
    }

    LiveData<Boolean> getAppSidebarVisible() {
        return appSidebarVisible;
    }

    LiveData<List<String>> getPinnedApps() {
        return pinnedApps;
    }

    void togglePinnedApp(String packageName) {
        List<String> current = pinnedApps.getValue();
        if (current == null) return;
        List<String> next = PinnedAppOrder.toggle(current, packageName);
        LocalDataUtil.get().saveData(LocalDataKeys.SKEY_HOME_PINNED_APPS, TextUtils.join(",", next));
        pinnedApps.setValue(next);
    }

    private String getCurrentAppPackage() {
        IndexItemFragment page = getPageForPosition(binding.viewPager.getCurrentItem());
        return page == null ? null : page.getSelectedPackage();
    }

    private void scrollTabToTop(int position) {
        IndexItemFragment page = getPageForPosition(position);
        if (page != null) page.scrollToTop();
    }

    private IndexItemFragment getPageForPosition(int position) {
        TabInfo tabInfo = getTabInfoByPosition(position);
        if (tabInfo == null) return null;
        for (Fragment fragment : getChildFragmentManager().getFragments()) {
            if (fragment instanceof IndexItemFragment && fragment.isAdded() && !fragment.isRemoving()) {
                IndexItemFragment page = (IndexItemFragment) fragment;
                if (page.isForTab(tabInfo.getId())) return page;
            }
        }
        return null;
    }

    @Override
    protected void initData() {
        getTabList();
        refreshNoticeCount();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (needResetTab) {
            getTabList();
            needResetTab = false;
        }
    }

    @Override
    public void onReceiveEvent(EventMessage eventMessage) {
        super.onReceiveEvent(eventMessage);
        if (eventMessage.getCode() == EventCodes.RUNNING_STATUS) {
            boolean runningStatus = (boolean) eventMessage.getData();
            changeRunningStatus(runningStatus);
        } else if (eventMessage.getCode() == EventCodes.INSERT_NEW_NOTIFICATION
                || eventMessage.getCode() == EventCodes.REFRESH_NOTIFICATION_DELETE
                || eventMessage.getCode() == EventCodes.UPDATE_INDEX_NOTIFICATION) {
            refreshNoticeCount();
            refreshNotReadCount();
        } else if (eventMessage.getCode() == EventCodes.REFRESH_NOT_READ
                || eventMessage.getCode() == EventCodes.REFRESH_NOTIFICATION_LOCK) {
            refreshNotReadCount();
        } else if (eventMessage.getCode() == EventCodes.REFRESH_TAB_CONFIG) {
            getTabList();
            needResetTab = false;
        }
    }

    private void getTabList() {
        TabDataService.findActTab(new AsyncCallback<List<TabInfo>>() {
            @Override
            public void onSuccess(List<TabInfo> result) {
                setTabData(result);
            }
        });
    }

    public TabInfo getTabInfoByPosition(int position) {
        if (position < 0 || position >= tabInfoList.size()) return null;
        return tabInfoList.get(position);
    }

    private void setTabData(List<TabInfo> resultList) {
        tabInfoList.clear();
        tabInfoList.addAll(resultList);
        renderEmptyAppSidebar();
        try {
            binding.viewPager.getAdapter().notifyDataSetChanged();
        } catch (Exception e) {
            e.printStackTrace();
        }
        refreshNotReadCount();
        FragmentManager supportFragmentManager = getChildFragmentManager();
        List<Fragment> fragments = supportFragmentManager.getFragments();
        for (TabInfo tabInfo : tabInfoList) {
            for (int i = 0; i < fragments.size(); i++) {
                Fragment fragment = fragments.get(i);
                if (fragment instanceof IndexItemFragment) {
                    ((IndexItemFragment) fragment).checkReset(tabInfo);
                }
            }
        }
    }


    private void refreshNoticeCount() {
        NotificationDataService.queryNotificationCount(new AsyncCallback<CountInfo>() {
            @Override
            public void onSuccess(CountInfo result) {
                if (binding != null) {
                    binding.tvNoticeCount.setText(String.format(getString(R.string.index_tip_count),
                            result.getNotificationCountStr(), String.valueOf(result.getAppCount())));
                }
            }
        });
    }

    private void refreshNotReadCount() {
        int request = ++unreadRequest;
        List<TabInfo> snapshot = new ArrayList<>();
        for (TabInfo tab : tabInfoList) snapshot.add(tab.copyNew());
        NotificationDataService.queryNotReadCount(snapshot, new AsyncCallback<List<TabInfo>>() {
            @Override
            public void onSuccess(List<TabInfo> result) {
                if (request == unreadRequest && getView() != null) {
                    for (int i = 0; i < result.size(); i++) {
                        TabLayout.Tab tab = binding.tabLayout.getTabAt(i);
                        if (tab == null || tab.getCustomView() == null) continue;
                        TabInfo tabInfo = result.get(i);
                        int notReadCount = tabInfo.getNotReadCount();
                        TextView tvPoint = tab.getCustomView().findViewById(R.id.tab_tv_point);
                        tvPoint.setVisibility(notReadCount > 0 ? View.VISIBLE : View.GONE);
                        tvPoint.setText(String.valueOf(notReadCount));
                    }
                }

            }
        });
    }

    private void changeRunningStatus(boolean runningStatus) {
        binding.ivRunStatus.setBackgroundResource(runningStatus ? R.drawable.bg_status_running : R.drawable.bg_status_stop);
    }

}
