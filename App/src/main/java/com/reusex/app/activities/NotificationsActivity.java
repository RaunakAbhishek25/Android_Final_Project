package com.reusex.app.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.R;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityNotificationsBinding;
import com.reusex.app.databinding.ItemNotificationBinding;
import com.reusex.app.models.Chat;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.models.Order;
import com.reusex.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity {

    private static class NotificationItem {
        final String title;
        final String body;
        final String time;
        final int iconRes;

        NotificationItem(String title, String body, String time, int iconRes) {
            this.title = title;
            this.body = body;
            this.time = time;
            this.iconRes = iconRes;
        }
    }

    private ActivityNotificationsBinding binding;
    private final List<NotificationItem> items = new ArrayList<>();
    private NotificationAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNotificationsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotificationAdapter();
        binding.rvNotifications.setAdapter(adapter);

        loadNotifications();

        binding.tvMarkAllRead.setOnClickListener(v -> {
            items.clear();
            adapter.notifyDataSetChanged();
            binding.emptyState.setVisibility(View.VISIBLE);
            Toast.makeText(this, "Notifications cleared", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadNotifications() {
        LocalDataStore store = LocalDataStore.getInstance();
        String uid = store.getCurrentUid();
        items.clear();

        if (uid != null) {
            for (Order o : store.getOrdersSnapshot()) {
                if (uid.equals(o.getBuyerId()) || uid.equals(o.getSellerId())) {
                    items.add(new NotificationItem(
                            "Order " + o.getOrderStatus() + ": " + o.getProductName(),
                            "Payment: " + o.getPaymentStatus(),
                            DateUtils.formatRelativeTime(o.getCreatedAt()),
                            R.drawable.ic_orders
                    ));
                }
            }
            for (DonationRequest r : store.getDonationRequestsSnapshot()) {
                if (uid.equals(r.getDonorId()) || uid.equals(r.getRequesterId())) {
                    items.add(new NotificationItem(
                            "Donation Request (" + r.getRequestStatus() + ")",
                            r.getDonationTitle() + " • " + r.getRequesterName(),
                            DateUtils.formatRelativeTime(r.getCreatedAt()),
                            R.drawable.ic_donate
                    ));
                }
            }
            for (Chat c : store.getChatsForUser(uid)) {
                Long unread = c.getUnreadCounts().get(uid);
                if (unread != null && unread > 0) {
                    items.add(new NotificationItem(
                            "New Message (" + unread + ")",
                            c.getLastMessage(),
                            DateUtils.formatRelativeTime(c.getUpdatedAt()),
                            R.drawable.ic_chat
                    ));
                }
            }
        }

        items.add(new NotificationItem(
                "Welcome to ReuseX!",
                "Reuse More. Waste Less. Browse verified deals or donate unused items for FREE (₹0).",
                "Today",
                R.drawable.ic_eco_leaf
        ));

        adapter.notifyDataSetChanged();
        binding.emptyState.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemNotificationBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            NotificationItem item = items.get(position);
            holder.binding.tvTitle.setText(item.title);
            holder.binding.tvBody.setText(item.body);
            holder.binding.tvTime.setText(item.time);
            holder.binding.ivIcon.setImageResource(item.iconRes);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemNotificationBinding binding;
            VH(ItemNotificationBinding b) {
                super(b.getRoot());
                this.binding = b;
            }
        }
    }
}
