package com.reusex.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.tabs.TabLayout;
import com.reusex.app.R;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityOrdersBinding;
import com.reusex.app.databinding.ItemOrderBinding;
import com.reusex.app.models.Order;
import com.reusex.app.repositories.OrderRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class OrdersActivity extends AppCompatActivity {

    private ActivityOrdersBinding binding;
    private final OrderRepository orderRepo = new OrderRepository();
    private final List<Order> orders = new ArrayList<>();
    private OrderAdapter adapter;
    private int activeTab = 0; // 0 = My Purchases, 1 = Seller Orders

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrdersBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvOrders.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OrderAdapter();
        binding.rvOrders.setAdapter(adapter);

        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("My Purchases"));
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Seller Orders"));
        binding.tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                activeTab = tab.getPosition();
                loadOrders();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadOrders();
    }

    private void loadOrders() {
        String uid = LocalDataStore.getInstance().getCurrentUid();
        if (uid == null) return;

        OrderRepository.OrderListCallback cb = new OrderRepository.OrderListCallback() {
            @Override
            public void onLoaded(List<Order> result) {
                orders.clear();
                orders.addAll(result);
                adapter.notifyDataSetChanged();
                binding.tvEmpty.setVisibility(orders.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(OrdersActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        };

        if (activeTab == 0) {
            orderRepo.fetchBuyerOrders(uid, cb);
        } else {
            orderRepo.fetchSellerOrders(uid, cb);
        }
    }

    private class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemOrderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Order o = orders.get(position);
            holder.binding.tvTitle.setText(o.getProductName());
            holder.binding.tvPrice.setText(CurrencyUtils.formatInr(o.getPrice()));
            holder.binding.tvStatusBadge.setText(o.getOrderStatus());
            holder.binding.tvMeta.setText(o.getPaymentStatus() + " • " + DateUtils.formatShortDate(o.getCreatedAt()));

            Glide.with(holder.itemView.getContext())
                    .load(o.getProductImage())
                    .placeholder(R.drawable.bg_placeholder_image)
                    .centerCrop()
                    .into(holder.binding.ivThumb);

            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(OrdersActivity.this, OrderDetailsActivity.class);
                intent.putExtra(Constants.EXTRA_ORDER_ID, o.getOrderId());
                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() { return orders.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemOrderBinding binding;
            VH(ItemOrderBinding b) {
                super(b.getRoot());
                this.binding = b;
            }
        }
    }
}
