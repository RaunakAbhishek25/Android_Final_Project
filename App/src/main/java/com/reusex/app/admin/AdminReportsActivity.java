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
import com.reusex.app.models.Report;
import com.reusex.app.repositories.AdminRepository;
import com.reusex.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;

public class AdminReportsActivity extends BaseAdminActivity {

    private ActivityAdminListBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();
    private final List<Report> reports = new ArrayList<>();
    private ReportAdminAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvTitle.setText("User Reports");
        binding.searchFilterPanel.setVisibility(View.GONE);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvAdminList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ReportAdminAdapter();
        binding.rvAdminList.setAdapter(adapter);
    }

    @Override
    protected void onAdminAuthorized() {
        loadReports();
    }

    private void loadReports() {
        adminRepo.fetchReports(new AdminRepository.ReportsCallback() {
            @Override
            public void onLoaded(List<Report> result) {
                reports.clear();
                reports.addAll(result);
                adapter.notifyDataSetChanged();
                binding.tvEmpty.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminReportsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private class ReportAdminAdapter extends RecyclerView.Adapter<ReportAdminAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Report r = reports.get(position);
            holder.binding.tvPrimaryTitle.setText(r.getProductName() != null ? r.getProductName() : "Reported Listing");
            holder.binding.tvStatusBadge.setText(r.getStatus());
            holder.binding.tvSubtitle.setText("Reason: " + r.getReason() + "\nReporter UID: " + r.getReporterId());

            boolean isOpen = Constants.REPORT_OPEN.equals(r.getStatus());
            holder.binding.actionsRow.setVisibility(isOpen ? View.VISIBLE : View.GONE);
            holder.binding.btnPrimaryAction.setText("Resolve");
            holder.binding.btnSecondaryAction.setText("Dismiss");

            holder.binding.btnPrimaryAction.setOnClickListener(v ->
                    adminRepo.updateReportStatus(r.getReportId(), Constants.REPORT_RESOLVED, cb()));
            holder.binding.btnSecondaryAction.setOnClickListener(v ->
                    adminRepo.updateReportStatus(r.getReportId(), Constants.REPORT_DISMISSED, cb()));
        }

        private AdminRepository.ActionCallback cb() {
            return new AdminRepository.ActionCallback() {
                @Override
                public void onSuccess(String message) {
                    Toast.makeText(AdminReportsActivity.this, message, Toast.LENGTH_SHORT).show();
                    loadReports();
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(AdminReportsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            };
        }

        @Override
        public int getItemCount() { return reports.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemAdminRecordBinding binding;
            VH(ItemAdminRecordBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
