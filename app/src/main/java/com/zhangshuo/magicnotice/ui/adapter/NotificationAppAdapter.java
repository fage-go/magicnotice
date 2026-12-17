package com.zhangshuo.magicnotice.ui.adapter;

import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.blankj.utilcode.util.AppUtils;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.DrawableImageViewTarget;
import com.bumptech.glide.signature.ObjectKey;
import com.zhangshuo.common.toast.ToastManager;
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.ItemNotificationAppBinding;
import com.zhangshuo.magicnotice.db.model.NotificationApp;
import com.zhangshuo.magicnotice.ui.model.PinnedAppOrder;

import java.util.Collections;
import java.util.List;

public class NotificationAppAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int TYPE_APP = 0;
    private static final int TYPE_DIVIDER = 1;

    public interface AppAction {
        void apply(String packageName);
    }

    private final AppAction onSelect;
    private final AppAction onTogglePinned;
    private List<NotificationApp> apps = Collections.emptyList();
    private List<String> pinnedApps = Collections.emptyList();
    private PinnedAppOrder.Groups groups = new PinnedAppOrder.Groups();
    private String selected;
    private int totalUnread;

    public NotificationAppAdapter(AppAction onSelect, AppAction onTogglePinned) {
        this.onSelect = onSelect;
        this.onTogglePinned = onTogglePinned;
    }

    public void setApps(List<NotificationApp> rows) {
        apps = rows;
        totalUnread = 0;
        for (NotificationApp row : rows) totalUnread += row.unreadCount;
        rebuild();
    }

    public void setPinnedApps(List<String> packages) {
        pinnedApps = packages;
        rebuild();
    }

    private void rebuild() {
        groups = PinnedAppOrder.group(apps, pinnedApps);
        notifyDataSetChanged();
    }

    public boolean contains(String packageName) {
        for (NotificationApp app : apps) {
            if (!TextUtils.isEmpty(app.packageName) && app.packageName.equals(packageName)) return true;
        }
        return packageName == null;
    }

    public void setSelected(String packageName) {
        selected = packageName;
        notifyDataSetChanged();
    }

    private boolean hasDivider() {
        return !groups.pinned.isEmpty() && !groups.other.isEmpty();
    }

    @Override
    public int getItemCount() {
        return groups.pinned.size() + groups.other.size() + (hasDivider() ? 1 : 0);
    }

    @Override
    public int getItemViewType(int position) {
        return hasDivider() && position == groups.pinned.size() ? TYPE_DIVIDER : TYPE_APP;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (type == TYPE_DIVIDER) {
            return new DividerHolder(inflater.inflate(R.layout.item_sidebar_pin_divider, parent, false));
        }
        return new Holder(ItemNotificationAppBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (!(holder instanceof Holder)) return;
        ItemNotificationAppBinding item = ((Holder) holder).binding;
        boolean pinned = position < groups.pinned.size();
        NotificationApp app = pinned ? groups.pinned.get(position)
                : groups.other.get(position - groups.pinned.size() - (hasDivider() ? 1 : 0));
        String key = app.packageName;
        String name = TextUtils.isEmpty(app.appName) ? key : app.appName;
        int unread = app.unreadCount;
        item.fallback.setVisibility(View.GONE);
        item.fallback.setText(name.substring(0, name.offsetByCodePoints(0, 1)));
        Glide.with(item.icon).load(app.logoPath).signature(new ObjectKey(key)).into(new DrawableImageViewTarget(item.icon) {
            @Override
            public void onLoadFailed(Drawable errorDrawable) {
                Drawable installedIcon = AppUtils.getAppIcon(key);
                super.onLoadFailed(installedIcon);
                if (installedIcon == null) item.fallback.setVisibility(View.VISIBLE);
            }
        });
        boolean active = TextUtils.equals(selected, key);
        item.tile.setBackgroundResource(active ? R.drawable.bg_content_round : 0);
        item.label.setVisibility(View.GONE);
        item.badge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        item.badge.setText(unread > 99 ? "99+" : String.valueOf(unread));
        item.getRoot().setSelected(active);
        item.pinIndicator.setVisibility(pinned ? View.VISIBLE : View.GONE);
        String description = unread == 0 ? name :
                item.getRoot().getResources().getString(R.string.app_filter_unread, name, unread);
        item.getRoot().setContentDescription(item.getRoot().getResources().getString(
                pinned ? R.string.home_app_unpin_hint : R.string.home_app_pin_hint, description));
        item.getRoot().setOnClickListener(v -> onSelect.apply(key));
        item.getRoot().setOnLongClickListener(v -> {
            onTogglePinned.apply(key);
            ToastManager.get().noticeShortMessage(v.getResources().getString(
                    pinned ? R.string.home_app_unpinned : R.string.home_app_pinned, name));
            return true;
        });
    }

    public int getTotalUnread() {
        return totalUnread;
    }

    static class DividerHolder extends RecyclerView.ViewHolder {
        DividerHolder(View itemView) {
            super(itemView);
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemNotificationAppBinding binding;

        Holder(ItemNotificationAppBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
