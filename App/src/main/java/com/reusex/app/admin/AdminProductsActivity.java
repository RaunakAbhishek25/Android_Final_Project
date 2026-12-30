package com.reusex.app.admin;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.reusex.app.databinding.ActivityAdminListBinding;
import com.reusex.app.databinding.ItemAdminRecordBinding;
import com.reusex.app.models.Product;
import com.reusex.app.repositories.AdminRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdminProductsActivity extends BaseAdminActivity {

    private ActivityAdminListBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();
    private final List<Product> allProducts = new ArrayList<>();
    private final List<Product> filtered = new ArrayList<>();
    private ProductAdminAdapter adapter;
    private String selectedFilter = "ALL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvTitle.setText("Product Moderation");
        binding.btnBack.setOnClickListener(v -> finish());

        setupFilterChips();
        binding.rvAdminList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdminAdapter();
        binding.rvAdminList.setAdapter(adapter);

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applySearch(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    @Override
    protected void onAdminAuthorized() {
        loadProducts();
    }

    private void setupFilterChips() {
        binding.chipGroupFilters.setVisibility(View.VISIBLE);
        binding.chipGroupFilters.setSingleSelection(true);
        String[] filters = {
                "ALL",
                Constants.APPROVAL_PENDING,
                Constants.APPROVAL_APPROVED,
                Constants.APPROVAL_REJECTED
        };
        for (String f : filters) {
            Chip chip = new Chip(this);
            chip.setText(f);
            chip.setCheckable(true);
            chip.setChecked(f.equals(selectedFilter));
            chip.setOnClickListener(v -> {
                selectedFilter = f;
                loadProducts();
            });
            binding.chipGroupFilters.addView(chip);
        }
    }

    private void loadProducts() {
        adminRepo.fetchAllProducts(selectedFilter, new AdminRepository.ProductsCallback() {
            @Override
            public void onLoaded(List<Product> products) {
                allProducts.clear();
                allProducts.addAll(products);
                applySearch();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminProductsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applySearch() {
        String q = binding.etSearch.getText() != null
                ? binding.etSearch.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
        filtered.clear();
        for (Product p : allProducts) {
            if (q.isEmpty() || (p.getProductName() + " " + p.getCategory() + " " + p.getSellerName())
                    .toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(p);
            }
        }
        adapter.notifyDataSetChanged();
        binding.tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private class ProductAdminAdapter extends RecyclerView.Adapter<ProductAdminAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Product p = filtered.get(position);
            holder.binding.tvPrimaryTitle.setText(p.getProductName() + " (" + CurrencyUtils.formatInr(p.getPrice()) + ")");
            String statusText = p.getApprovalStatus() + (p.isFeatured() ? " • ★ FEATURED" : "");
            holder.binding.tvStatusBadge.setText(statusText);
            holder.binding.tvSubtitle.setText(
                    "Category: " + p.getCategory() + " • Condition: " + p.getCondition()
                            + "\nSeller: " + p.getSellerName() + " • Location: " + p.getLocation()
                            + " • Views: " + p.getViewCount()
            );

            holder.binding.actionsRow.setVisibility(View.VISIBLE);
            holder.binding.btnDangerAction.setVisibility(View.VISIBLE);
            boolean isApproved = Constants.APPROVAL_APPROVED.equals(p.getApprovalStatus());
            if (isApproved) {
                holder.binding.btnPrimaryAction.setText(p.isFeatured() ? "Unfeature" : "Feature");
                holder.binding.btnPrimaryAction.setOnClickListener(v ->
                        adminRepo.setProductFeatured(p.getProductId(), !p.isFeatured(), callback()));
            } else {
                holder.binding.btnPrimaryAction.setText("Approve");
                holder.binding.btnPrimaryAction.setOnClickListener(v ->
                        adminRepo.approveProduct(p.getProductId(), callback()));
            }
            holder.binding.btnSecondaryAction.setText("Reject");
            holder.binding.btnDangerAction.setText("Delete");

            holder.binding.btnSecondaryAction.setOnClickListener(v -> {
                EditText input = new EditText(AdminProductsActivity.this);
                input.setHint("Reason for rejection");
                new AlertDialog.Builder(AdminProductsActivity.this)
                        .setTitle("Reject Product")
                        .setView(input)
                        .setPositiveButton("Reject", (d, w) ->
                                adminRepo.rejectProduct(p.getProductId(), input.getText().toString().trim(), callback()))
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            holder.binding.btnDangerAction.setOnClickListener(v ->
                    new AlertDialog.Builder(AdminProductsActivity.this)
                            .setTitle("Delete Inappropriate Product?")
                            .setPositiveButton("Delete", (d, w) ->
                                    adminRepo.deleteProductAsAdmin(p.getProductId(), callback()))
                            .setNegativeButton("Cancel", null)
                            .show()
            );
        }

        private AdminRepository.ActionCallback callback() {
            return new AdminRepository.ActionCallback() {
                @Override
                public void onSuccess(String message) {
                    Toast.makeText(AdminProductsActivity.this, message, Toast.LENGTH_SHORT).show();
                    loadProducts();
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(AdminProductsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            };
        }

        @Override
        public int getItemCount() { return filtered.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemAdminRecordBinding binding;
            VH(ItemAdminRecordBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
