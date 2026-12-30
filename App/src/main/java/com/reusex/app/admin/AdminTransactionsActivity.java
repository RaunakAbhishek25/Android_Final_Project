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
import com.reusex.app.models.Transaction;
import com.reusex.app.repositories.AdminRepository;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class AdminTransactionsActivity extends BaseAdminActivity {

    private ActivityAdminListBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();
    private final List<Transaction> transactions = new ArrayList<>();
    private TxAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvTitle.setText("Transactions & Sales (₹)");
        binding.etSearch.setVisibility(View.GONE);
        binding.tvSummaryBanner.setVisibility(View.VISIBLE);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvAdminList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TxAdapter();
        binding.rvAdminList.setAdapter(adapter);
    }

    @Override
    protected void onAdminAuthorized() {
        adminRepo.fetchTransactions(new AdminRepository.TransactionsCallback() {
            @Override
            public void onLoaded(List<Transaction> result, double totalSalesInr) {
                binding.tvSummaryBanner.setText(
                        "Total Verified Sales: " + CurrencyUtils.formatInr(totalSalesInr)
                                + " (" + result.size() + " transactions)"
                );
                transactions.clear();
                transactions.addAll(result);
                adapter.notifyDataSetChanged();
                binding.tvEmpty.setVisibility(transactions.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminTransactionsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private class TxAdapter extends RecyclerView.Adapter<TxAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Transaction t = transactions.get(position);
            holder.binding.tvPrimaryTitle.setText(CurrencyUtils.formatInr(t.getAmount()) + " (" + t.getCurrency() + ")");
            holder.binding.tvStatusBadge.setText(t.getPaymentStatus());
            holder.binding.tvSubtitle.setText(
                    "Order #" + t.getOrderId() + "\nRef: " + t.getGatewayPaymentId()
                            + " • " + DateUtils.formatDateTime(t.getCreatedAt())
            );
        }

        @Override
        public int getItemCount() { return transactions.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemAdminRecordBinding binding;
            VH(ItemAdminRecordBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
