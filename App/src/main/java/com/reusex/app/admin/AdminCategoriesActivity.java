package com.reusex.app.admin;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.databinding.ActivityAdminListBinding;
import com.reusex.app.databinding.ItemAdminRecordBinding;
import com.reusex.app.models.CategoryItem;
import com.reusex.app.repositories.AdminRepository;

import java.util.ArrayList;
import java.util.List;

public class AdminCategoriesActivity extends BaseAdminActivity {

    private ActivityAdminListBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();
    private final List<CategoryItem> categories = new ArrayList<>();
    private CatAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvTitle.setText("Manage Categories");
        binding.searchFilterPanel.setVisibility(View.GONE);
        binding.btnTopAction.setVisibility(View.VISIBLE);
        binding.btnTopAction.setText("+ Add");
        binding.btnTopAction.setOnClickListener(v -> showAddCategoryDialog());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvAdminList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CatAdapter();
        binding.rvAdminList.setAdapter(adapter);
    }

    @Override
    protected void onAdminAuthorized() {
        loadCategories();
    }

    private void loadCategories() {
        adminRepo.fetchCategories(new AdminRepository.CategoriesCallback() {
            @Override
            public void onLoaded(List<CategoryItem> result) {
                categories.clear();
                categories.addAll(result);
                adapter.notifyDataSetChanged();
                binding.tvEmpty.setVisibility(categories.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminCategoriesActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showAddCategoryDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);
        EditText etName = new EditText(this);
        etName.setHint("Category Name");
        EditText etSub = new EditText(this);
        etSub.setHint("Short description");
        layout.addView(etName);
        layout.addView(etSub);

        new AlertDialog.Builder(this)
                .setTitle("Add / Update Category")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) return;
                    adminRepo.addOrToggleCategory(name, etSub.getText().toString().trim(), true, new AdminRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(AdminCategoriesActivity.this, message, Toast.LENGTH_SHORT).show();
                            loadCategories();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(AdminCategoriesActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private class CatAdapter extends RecyclerView.Adapter<CatAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            CategoryItem item = categories.get(position);
            holder.binding.tvPrimaryTitle.setText(item.getName());
            holder.binding.tvStatusBadge.setText(item.isActive() ? "ACTIVE" : "DISABLED");
            holder.binding.tvSubtitle.setText(item.getSubtitle());

            holder.binding.actionsRow.setVisibility(View.VISIBLE);
            holder.binding.btnPrimaryAction.setText(item.isActive() ? "Disable" : "Enable");
            holder.binding.btnSecondaryAction.setVisibility(View.GONE);
            holder.binding.btnPrimaryAction.setOnClickListener(v ->
                    adminRepo.addOrToggleCategory(item.getName(), item.getSubtitle(), !item.isActive(), new AdminRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            loadCategories();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(AdminCategoriesActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    })
            );
        }

        @Override
        public int getItemCount() { return categories.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemAdminRecordBinding binding;
            VH(ItemAdminRecordBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
