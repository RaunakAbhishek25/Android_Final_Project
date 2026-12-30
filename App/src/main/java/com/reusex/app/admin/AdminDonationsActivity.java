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
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.repositories.AdminRepository;

import java.util.ArrayList;
import java.util.List;

public class AdminDonationsActivity extends BaseAdminActivity {

    private ActivityAdminListBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();
    private final List<DonationRequest> requests = new ArrayList<>();
    private DonationReqAdminAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvTitle.setText("Donations & Requests");
        binding.etSearch.setVisibility(View.GONE);
        binding.tvSummaryBanner.setVisibility(View.VISIBLE);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvAdminList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DonationReqAdminAdapter();
        binding.rvAdminList.setAdapter(adapter);
    }

    @Override
    protected void onAdminAuthorized() {
        adminRepo.fetchAllDonationsAndRequests(new AdminRepository.DonationsCallback() {
            @Override
            public void onLoaded(List<Donation> donations, List<DonationRequest> reqs) {
                binding.tvSummaryBanner.setText(
                        "Total Donations: " + donations.size() + " (FREE ₹0) • Total Requests: " + reqs.size()
                );
                requests.clear();
                requests.addAll(reqs);
                adapter.notifyDataSetChanged();
                binding.tvEmpty.setVisibility(requests.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminDonationsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private class DonationReqAdminAdapter extends RecyclerView.Adapter<DonationReqAdminAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            DonationRequest r = requests.get(position);
            holder.binding.tvPrimaryTitle.setText(r.getDonationTitle() + " (FREE)");
            holder.binding.tvStatusBadge.setText(r.getRequestStatus());
            holder.binding.tvSubtitle.setText(
                    "Requester: " + r.getRequesterName() + " (" + r.getRequesterMobile() + ")"
                            + "\nMessage: " + r.getMessage()
            );
        }

        @Override
        public int getItemCount() { return requests.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemAdminRecordBinding binding;
            VH(ItemAdminRecordBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
