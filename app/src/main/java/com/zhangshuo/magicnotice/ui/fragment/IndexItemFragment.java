package com.zhangshuo.magicnotice.ui.fragment;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.ScaleAnimation;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.scwang.smart.refresh.layout.api.RefreshHeader;
import com.scwang.smart.refresh.layout.api.RefreshLayout;
import com.scwang.smart.refresh.layout.listener.OnRefreshLoadMoreListener;
import com.zhangshuo.common.base.BaseFragment;
import com.zhangshuo.common.listener.OnClickCallback;
import com.zhangshuo.common.model.EventMessage;
import com.zhangshuo.common.page.PageState;
import com.zhangshuo.common.util.AsyncCallback;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.config.EventCodes;
import com.zhangshuo.magicnotice.databinding.FragmentIndexItemBinding;
import com.zhangshuo.magicnotice.databinding.ItemNotificationAppBinding;
import com.zhangshuo.magicnotice.db.model.NotificationData;
import com.zhangshuo.magicnotice.db.model.NotificationApp;
import com.zhangshuo.magicnotice.db.service.NotificationDataService;
import com.zhangshuo.magicnotice.refresh.MRefreshView;
import com.zhangshuo.magicnotice.ui.adapter.NotificationAdapter;
import com.zhangshuo.magicnotice.ui.adapter.NotificationAppAdapter;
import com.zhangshuo.magicnotice.ui.model.TabInfo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class IndexItemFragment extends BaseFragment<FragmentIndexItemBinding> {
    private static final int PAGE_SIZE = 20;
    private TabInfo tabInfo;
    private String selectedPackage;
    private NotificationAppAdapter appAdapter;
    private LiveData<List<NotificationApp>> appRows;
    private long startDay;
    private boolean haveInit = false;
    private LinearLayoutManager linearLayoutManager;

    private boolean scrollToTopPending;
    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable liveRefresh = this::refreshNewAtTop;
    private boolean haveNewRows;
    private boolean liveRefreshScheduled;
    private int queriesInFlight;
    private int viewGeneration;
    private int manualQueryGeneration;
    private int liveFailures;
    private long liveRetryAt;
    private static final int MAX_AUTOMATIC_RETRIES = 4;

    private boolean atTop() {
        return getView() != null && binding != null
                && binding.rvList.getScrollState() == RecyclerView.SCROLL_STATE_IDLE
                && !binding.rvList.canScrollVertically(-1);
    }

    private void scheduleLiveRefresh() {
        if (!haveNewRows || !isResumed() || !atTop() || queriesInFlight != 0 || liveRefreshScheduled) return;
        liveRefreshScheduled = true;
        long delay = Math.max(200, liveRetryAt - SystemClock.uptimeMillis());
        refreshHandler.postDelayed(liveRefresh, delay);
    }

    private void refreshNewAtTop() {
        liveRefreshScheduled = false;
        if (!haveNewRows || !isResumed() || !atTop() || queriesInFlight != 0) return;
        haveNewRows = false;
        queryDataList(true, notificationAdapter.getItemCount() == 0, true);
    }

    public IndexItemFragment() {

    }

    public static IndexItemFragment buildIndexItemFragment(TabInfo tabInfo) {
        IndexItemFragment indexItemFragment = new IndexItemFragment();
        Bundle bundle = new Bundle();
        bundle.putSerializable("tabInfo", tabInfo);
        indexItemFragment.setArguments(bundle);
        return indexItemFragment;
    }

    private NotificationAdapter notificationAdapter;

    @Override
    protected void reSavedInstanceState(Bundle bundle) {
        super.reSavedInstanceState(bundle);
        if (bundle != null) {
            selectedPackage = bundle.getString("selectedPackage");
            Serializable tabInfo = bundle.getSerializable("tabInfo");
            if (tabInfo instanceof TabInfo) {
                this.tabInfo = (TabInfo) tabInfo;
            }
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable("tabInfo", tabInfo);
        outState.putString("selectedPackage", selectedPackage);
    }

    @Override
    protected void initView() {
        Bundle arguments = getArguments();
        Serializable tabInfo = arguments.getSerializable("tabInfo");
        if (this.tabInfo == null && tabInfo instanceof TabInfo) {
            this.tabInfo = (TabInfo) tabInfo;
        }
        binding.refreshLayout.setOnRefreshLoadMoreListener(new OnRefreshLoadMoreListener() {
            @Override
            public void onLoadMore(@NonNull RefreshLayout refreshLayout) {
                queryDataList(false, false);
            }

            @Override
            public void onRefresh(@NonNull RefreshLayout refreshLayout) {
                RefreshHeader refreshHeader = refreshLayout.getRefreshHeader();
                boolean isAllData = false;
                if (refreshHeader instanceof MRefreshView) {
                    isAllData = ((MRefreshView) refreshHeader).isNeedAll();
                }
                queryDataList(true, isAllData);
            }
        });
        RefreshHeader refreshHeader = binding.refreshLayout.getRefreshHeader();
        if (refreshHeader instanceof MRefreshView) {
            ((MRefreshView) refreshHeader).setTips(R.string.refresh_news_pull, R.string.refresh_news, R.string.refresh_news_all);
        }
        IndexFragment home = (IndexFragment) requireParentFragment();
        appAdapter = new NotificationAppAdapter(this::selectApp, home::togglePinnedApp);
        appAdapter.setSelected(selectedPackage);
        binding.appSidebar.rvApps.setLayoutManager(new LinearLayoutManager(getCtx()));
        binding.appSidebar.rvApps.setAdapter(appAdapter);
        binding.appSidebar.sidebarAllApps.icon.setImageResource(R.drawable.ic_all_apps);
        binding.appSidebar.sidebarAllApps.label.setText(R.string.home_all_apps);
        binding.appSidebar.sidebarAllApps.getRoot().setOnClickListener(v -> selectApp(null));
        renderAllAppsRow();
        notificationAdapter = new NotificationAdapter(getCtx(), true);
        setAdapterHighLight();
        linearLayoutManager = new LinearLayoutManager(getCtx(), RecyclerView.VERTICAL, false);
        binding.rvList.setLayoutManager(linearLayoutManager);
        DividerItemDecoration dividerItemDecoration = new DividerItemDecoration(getCtx(), RecyclerView.VERTICAL);
        dividerItemDecoration.setDrawable(getResources().getDrawable(R.drawable.line_drawable));
        binding.rvList.addItemDecoration(dividerItemDecoration);
        binding.rvList.setAdapter(notificationAdapter);
        binding.rvList.addOnScrollListener(new RecyclerView.OnScrollListener() {

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) scheduleLiveRefresh();
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (linearLayoutManager != null) {
                    int firstVisibleItemPosition = linearLayoutManager.findFirstVisibleItemPosition();
                    if (firstVisibleItemPosition > 5) {
                        if (binding.fabTop.getVisibility() == View.GONE) {
                            binding.fabTop.setVisibility(View.VISIBLE);
                            ScaleAnimation scaleAnimation = new ScaleAnimation(0, 1, 0, 1, ScaleAnimation.RELATIVE_TO_SELF, 0.5f, ScaleAnimation.RELATIVE_TO_SELF, 0.5f);
                            scaleAnimation.setDuration(200);
                            binding.fabTop.startAnimation(scaleAnimation);
                        }
                    } else {
                        binding.fabTop.clearAnimation();
                        binding.fabTop.setVisibility(View.GONE);
                    }
                }
                scheduleLiveRefresh();
            }
        });
        binding.fabTop.setOnClickListener(new OnClickCallback() {
            @Override
            public void click(View v) {
                scrollToTop();
            }
        });
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        IndexFragment home = (IndexFragment) requireParentFragment();
        binding.appSidebar.btnGroupSettings.setOnClickListener(v -> home.openGroupSettings());
        home.getPinnedApps().observe(getViewLifecycleOwner(), appAdapter::setPinnedApps);
        home.getAppSidebarVisible().observe(getViewLifecycleOwner(), visible ->
                binding.appSidebar.getRoot().setVisibility(Boolean.TRUE.equals(visible) ? View.VISIBLE : View.GONE));
    }

    public boolean isForTab(int tabId) {
        TabInfo currentTab = tabInfo;
        if (currentTab == null && getArguments() != null) {
            Serializable argument = getArguments().getSerializable("tabInfo");
            if (argument instanceof TabInfo) {
                currentTab = (TabInfo) argument;
            }
        }
        return currentTab != null && currentTab.getId() == tabId;
    }

    public void scrollToTop() {
        if (getView() == null || binding == null || linearLayoutManager == null) {
            scrollToTopPending = true;
            return;
        }
        scrollToTopPending = false;
        binding.rvList.stopScroll();
        linearLayoutManager.scrollToPositionWithOffset(0, 0);
        binding.fabTop.clearAnimation();
        binding.fabTop.setVisibility(View.GONE);
    }

    @Override
    protected void initData() {

    }

    @Override
    public void onResume() {
        super.onResume();
        liveFailures = 0;
        liveRetryAt = 0;
        if (!haveInit || startDay != NotificationDataService.categoryStartDay(tabInfo)) {
            haveInit = true;
            loadCategory();
        } else {
            haveNewRows = true;
        }
        if (scrollToTopPending) {
            scrollToTop();
        }
        scheduleLiveRefresh();
    }

    public void checkReset(TabInfo tab) {
        if (tabInfo == null || tab == null) return;
        if (tabInfo.getId() == tab.getId()) {
            if (!tabInfo.isSameRelation(tab)) {
                this.tabInfo = tab;
                setAdapterHighLight();
                if (haveInit) {
                    loadCategory();
                }
            }
        }
    }

    private void loadCategory() {
        if (appRows != null) appRows.removeObservers(getViewLifecycleOwner());
        startDay = NotificationDataService.categoryStartDay(tabInfo);
        appRows = NotificationDataService.observeCategoryApps(tabInfo, startDay);
        appRows.observe(getViewLifecycleOwner(), rows -> {
            appAdapter.setApps(rows);
            if (!appAdapter.contains(selectedPackage)) selectApp(null);
            else renderAllAppsRow();
        });
        queryDataList(true, true);
    }

    private void renderAllAppsRow() {
        ItemNotificationAppBinding row = binding.appSidebar.sidebarAllApps;
        int count = appAdapter.getTotalUnread();
        boolean selected = selectedPackage == null;
        row.tile.setBackgroundResource(selected ? R.drawable.bg_content_round : 0);
        row.getRoot().setSelected(selected);
        row.badge.setText(count > 99 ? "99+" : String.valueOf(count));
        row.badge.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        String title = getString(R.string.home_all_apps);
        row.getRoot().setContentDescription(count == 0 ? title :
                getString(R.string.app_filter_unread, title, count));
    }

    String getSelectedPackage() {
        return selectedPackage;
    }

    private void selectApp(String packageName) {
        if (TextUtils.equals(selectedPackage, packageName)) return;
        selectedPackage = packageName;
        appAdapter.setSelected(packageName);
        renderAllAppsRow();
        scrollToTop();
        notificationAdapter.cleanData();
        binding.pageViewResult.changePageState(PageState.content());
        queryDataList(true, true);
    }

    @Override
    public void onDestroyView() {
        refreshHandler.removeCallbacks(liveRefresh);
        liveRefreshScheduled = false;
        queriesInFlight = 0;
        viewGeneration++;
        haveInit = false;
        appRows = null;
        super.onDestroyView();
    }

    @Override
    public void onReceiveEvent(EventMessage eventMessage) {
        super.onReceiveEvent(eventMessage);
        if (!haveInit) return;
        int code = eventMessage.getCode();
        if (code == EventCodes.UPDATE_INDEX_NOTIFICATION) {
            queryDataList(true, true);
        } else if (code == EventCodes.INSERT_NEW_NOTIFICATION) {
            haveNewRows = true;
            scheduleLiveRefresh();
        } else if (code == EventCodes.REFRESH_NOTIFICATION_LOCK || code == EventCodes.REFRESH_NOTIFICATION_DELETE) {
            NotificationData changed = (NotificationData) eventMessage.getData();
            if (changed == null) return;
            if (queriesInFlight != 0 || (tabInfo.getId() == -1 && code == EventCodes.REFRESH_NOTIFICATION_LOCK)) {
                queryDataList(true, true);
                return;
            }
            int position = notificationAdapter.getPositionById(changed.getId());
            if (position < 0) return;
            if (code == EventCodes.REFRESH_NOTIFICATION_DELETE) {
                notificationAdapter.removeItem(position);
                updatePageState();
            } else {
                notificationAdapter.getItem(position).setLock(changed.getLock());
                notificationAdapter.notifyItemChanged(position);
            }
        }
    }

    private void setAdapterHighLight() {
        if (tabInfo == null || notificationAdapter == null) return;
        if (!TextUtils.isEmpty(tabInfo.getShowKeyWord())) {
            notificationAdapter.setHighlightKeyWordList(tabInfo.getKeywordInfoList());
        } else {
            notificationAdapter.setHighlightKeyWordList(new ArrayList<>());
        }
    }


    private void queryDataList(boolean refresh, boolean allData) {
        queryDataList(refresh, allData, false);
    }

    private void queryDataList(boolean refresh, boolean allData, boolean live) {
        if (tabInfo == null || getView() == null) return;
        if (startDay != NotificationDataService.categoryStartDay(tabInfo)) {
            loadCategory();
            return;
        }
        List<NotificationData> current = notificationAdapter.getDataList();
        boolean newer = refresh && !allData && !current.isEmpty();
        boolean replace = refresh && !newer;
        long cursor = Long.MAX_VALUE;
        if (newer) cursor = current.get(0).getId();
        else if (!refresh && !current.isEmpty()) cursor = current.get(current.size() - 1).getId();

        final int generation = viewGeneration;
        final int manualGeneration = live ? manualQueryGeneration : ++manualQueryGeneration;
        queriesInFlight++;
        NotificationDataService.findCategoryMessages(tabInfo, startDay, selectedPackage, cursor, newer, PAGE_SIZE,
                new AsyncCallback<List<NotificationData>>() {
                    @Override
                    public void onSuccess(List<NotificationData> rows) {
                        if (generation != viewGeneration || getView() == null) return;
                        queriesInFlight--;
                        if (manualGeneration != manualQueryGeneration
                                || (live && (!isResumed() || !atTop() || queriesInFlight != 0))) {
                            if (live) haveNewRows = true;
                            scheduleLiveRefresh();
                            return;
                        }
                        liveFailures = 0;
                        liveRetryAt = 0;
                        binding.refreshLayout.finishRefresh();
                        binding.refreshLayout.finishLoadMore();
                        if (replace) {
                            notificationAdapter.addData(rows, true);
                        } else if (newer && !rows.isEmpty()) {
                            current.addAll(0, rows);
                            notificationAdapter.notifyItemRangeInserted(0, rows.size());
                            if (current.size() > 50) {
                                int removed = current.size() - 50;
                                current.subList(50, current.size()).clear();
                                notificationAdapter.notifyItemRangeRemoved(50, removed);
                            }
                        } else if (!refresh && !rows.isEmpty()) {
                            int first = current.size();
                            current.addAll(rows);
                            notificationAdapter.notifyItemRangeInserted(first, rows.size());
                        }
                        if (!newer) binding.refreshLayout.setNoMoreData(rows.size() < PAGE_SIZE);
                        else if (!rows.isEmpty()) binding.refreshLayout.setNoMoreData(false);
                        updatePageState();
                        if (live && !rows.isEmpty()) linearLayoutManager.scrollToPositionWithOffset(0, 0);
                        if (live && newer && rows.size() == PAGE_SIZE) haveNewRows = true;
                        scheduleLiveRefresh();
                    }

                    @Override
                    public void onError(Throwable error) {
                        if (generation != viewGeneration || getView() == null) return;
                        queriesInFlight--;
                        if (manualGeneration != manualQueryGeneration) {
                            if (live) haveNewRows = true;
                            scheduleLiveRefresh();
                            return;
                        }
                        if (live) {
                            haveNewRows = true;
                            liveFailures = Math.min(liveFailures + 1, MAX_AUTOMATIC_RETRIES + 1);
                            liveRetryAt = SystemClock.uptimeMillis() +
                                    Math.min(4000L, 500L << (liveFailures - 1));
                            if (liveFailures <= MAX_AUTOMATIC_RETRIES) scheduleLiveRefresh();
                            return;
                        }
                        if (binding.refreshLayout.isRefreshing()) binding.refreshLayout.finishRefresh(false);
                        binding.refreshLayout.finishLoadMore(false);
                        scheduleLiveRefresh();
                    }
                });
    }

    private void updatePageState() {
        binding.pageViewResult.changePageState(notificationAdapter.getItemCount() == 0
                ? PageState.empty() : PageState.content());
    }
}
