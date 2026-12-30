package com.reusex.app.admin;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import com.reusex.app.activities.WelcomeActivity;
import com.reusex.app.databinding.ActivityAdminDashboardBinding;
import com.reusex.app.repositories.AdminRepository;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.UIAnimUtils;

public class AdminDashboardActivity extends BaseAdminActivity {

    private ActivityAdminDashboardBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        UIAnimUtils.attachPressEffect(binding.btnAdminLogout);
        binding.btnAdminLogout.setOnClickListener(v -> {
            new AuthRepository().signOut();
            Intent intent = new Intent(this, WelcomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });

        UIAnimUtils.attachPressEffect(binding.btnManageProducts);
        binding.btnManageProducts.setOnClickListener(v ->
                startActivity(new Intent(this, AdminProductsActivity.class)));

        UIAnimUtils.attachPressEffect(binding.btnManageUsers);
        binding.btnManageUsers.setOnClickListener(v ->
                startActivity(new Intent(this, AdminUsersActivity.class)));

        UIAnimUtils.attachPressEffect(binding.btnManageOrders);
        binding.btnManageOrders.setOnClickListener(v ->
                startActivity(new Intent(this, AdminOrdersActivity.class)));

        UIAnimUtils.attachPressEffect(binding.btnManageDonations);
        binding.btnManageDonations.setOnClickListener(v ->
                startActivity(new Intent(this, AdminDonationsActivity.class)));

        UIAnimUtils.attachPressEffect(binding.btnManageReports);
        binding.btnManageReports.setOnClickListener(v ->
                startActivity(new Intent(this, AdminReportsActivity.class)));

        UIAnimUtils.attachPressEffect(binding.btnManageTransactions);
        binding.btnManageTransactions.setOnClickListener(v ->
                startActivity(new Intent(this, AdminTransactionsActivity.class)));

        UIAnimUtils.attachPressEffect(binding.btnManageCategories);
        binding.btnManageCategories.setOnClickListener(v ->
                startActivity(new Intent(this, AdminCategoriesActivity.class)));
    }

    @Override
    protected void onAdminAuthorized() {
        loadStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            loadStats();
        }
    }

    private void loadStats() {
        adminRepo.loadDashboardStats(new AdminRepository.StatsCallback() {
            @Override
            public void onLoaded(AdminRepository.DashboardStats stats) {
                binding.tvStatUsers.setText(String.valueOf(stats.totalUsers));
                binding.tvStatProducts.setText(String.valueOf(stats.totalProducts));
                binding.tvStatApproved.setText(String.valueOf(stats.approvedProducts));
                binding.tvStatPending.setText(String.valueOf(stats.pendingProducts));
                binding.tvStatOrders.setText(String.valueOf(stats.totalOrders));
                binding.tvStatDonations.setText(String.valueOf(stats.totalDonations));
                binding.tvStatTransactions.setText(String.valueOf(stats.totalTransactions));
                binding.tvStatRevenue.setText(CurrencyUtils.formatInr(stats.totalRevenueInr));
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminDashboardActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
