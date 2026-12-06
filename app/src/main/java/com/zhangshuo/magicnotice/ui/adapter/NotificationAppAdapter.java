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
import com.zhangshuo.magicnotice.R;
import com.zhangshuo.magicnotice.databinding.ItemNotificationAppBinding;
import com.zhangshuo.magicnotice.db.model.NotificationApp;

import java.util.ArrayList;
import java.util.List;

public class NotificationAppAdapter extends RecyclerView.Adapter<NotificationAppAdapter.Holder> {
    public interface OnSelect {
        void select(String packageName);
    }

    private final OnSelect listener;
    private final List<NotificationApp> apps = new ArrayList<>();
    private String selected;
    private int totalUnread;

    public NotificationAppAdapter(OnSelect listener) {
        this.listener = listener;
    }

    public void setApps(List<NotificationApp> rows) {
        apps.clear();
        totalUnread = 0;
        for (NotificationApp row : rows) {
            totalUnread += row.unreadCount;
            if (!TextUtils.isEmpty(row.packageName)) apps.add(row);
        }
        notifyDataSetChanged();
    }

    public boolean contains(String packageName) {
        for (NotificationApp app : apps) {
            if (app.packageName.equals(packageName)) return true;
        }
        return packageName == null;
    }

    public void setSelected(String packageName) {
        selected = packageName;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return apps.size() + 1;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(ItemNotificationAppBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ItemNotificationAppBinding item = holder.binding;
        NotificationApp app = position == 0 ? null : apps.get(position - 1);
        String key = app == null ? null : app.packageName;
        String name = item.getRoot().getResources().getString(R.string.tab_default_name_all);
        int unread = totalUnread;
        item.fallback.setVisibility(View.GONE);
        if (app == null) {
            Glide.with(item.icon).clear(item.icon);
            item.icon.setImageResource(R.drawable.ic_all_apps);
        } else {
            name = TextUtils.isEmpty(app.appName) ? key : app.appName;
            unread = app.unreadCount;
            item.fallback.setText(name.substring(0, name.offsetByCodePoints(0, 1)));
            Glide.with(item.icon).load(app.logoPath).signature(new ObjectKey(key)).into(new DrawableImageViewTarget(item.icon) {
                @Override
                public void onLoadFailed(Drawable errorDrawable) {
                    Drawable installedIcon = AppUtils.getAppIcon(key);
                    super.onLoadFailed(installedIcon);
                    if (installedIcon == null) item.fallback.setVisibility(View.VISIBLE);
                }
            });
        }
        boolean active = TextUtils.equals(selected, key);
        item.tile.setBackgroundResource(active ? R.drawable.bg_content_round : 0);
        item.label.setVisibility(app == null ? View.VISIBLE : View.GONE);
        item.badge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        item.badge.setText(unread > 99 ? "99+" : String.valueOf(unread));
        item.getRoot().setSelected(active);
        item.getRoot().setContentDescription(unread == 0 ? name :
                item.getRoot().getResources().getString(R.string.app_filter_unread, name, unread));
        item.getRoot().setOnClickListener(v -> listener.select(key));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemNotificationAppBinding binding;

        Holder(ItemNotificationAppBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
