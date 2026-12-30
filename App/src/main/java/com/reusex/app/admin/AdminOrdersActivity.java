package com.reusex.app.admin;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.databinding.ActivityAdminListBinding;
import com.reusex.app.databinding.ItemAdminRecordBinding;
import com.reusex.app.models.Order;
import com.reusex.app.repositories.AdminRepository;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class AdminOrdersActivity extends BaseAdminActivity {

    private ActivityAdminListBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();
    private final List<Order> orders = new ArrayList<>();
    private OrderAdminAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvTitle.setText("Order Monitor");
        binding.searchFilterPanel.setVisibility(View.GONE);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvAdminList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OrderAdminAdapter();
        binding.rvAdminList.setAdapter(adapter);
    }

    @Override
    protected void onAdminAuthorized() {
        adminRepo.fetchAllOrders(new AdminRepository.OrdersCallback() {
            @Override
            public void onLoaded(List<Order> result) {
                orders.clear();
                orders.addAll(result);
                adapter.notifyDataSetChanged();
                binding.tvEmpty.setVisibility(orders.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminOrdersActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private class OrderAdminAdapter extends RecyclerView.Adapter<OrderAdminAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Order o = orders.get(position);
            holder.binding.tvPrimaryTitle.setText(o.getProductName() + " • " + CurrencyUtils.formatInr(o.getPrice()));
            holder.binding.tvStatusBadge.setText(o.getOrderStatus());
            holder.binding.tvSubtitle.setText(
                    "Buyer: " + o.getBuyerName() + " → Seller: " + o.getSellerName()
                            + "\nPayment: " + o.getPaymentStatus() + " • " + DateUtils.formatShortDate(o.getCreatedAt())
            );
        }

        @Override
        public int getItemCount() { return orders.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemAdminRecordBinding binding;
            VH(ItemAdminRecordBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
