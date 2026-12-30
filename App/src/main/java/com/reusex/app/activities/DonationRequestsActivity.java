package com.reusex.app.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.tabs.TabLayout;
import com.reusex.app.R;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityDonationRequestsBinding;
import com.reusex.app.databinding.ItemDonationRequestBinding;
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.repositories.DonationRepository;
import com.reusex.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;

public class DonationRequestsActivity extends AppCompatActivity {

    private ActivityDonationRequestsBinding binding;
    private final DonationRepository donationRepo = new DonationRepository();
    private final List<DonationRequest> requestList = new ArrayList<>();
    private final List<Donation> myDonations = new ArrayList<>();

    private int activeTab = 0; // 0 = Received Requests, 1 = My Requests, 2 = My Donated Items
    private RequestAdapter requestAdapter;
    private MyDonationsSimpleAdapter myDonationsAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDonationRequestsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvRequests.setLayoutManager(new LinearLayoutManager(this));

        requestAdapter = new RequestAdapter();
        myDonationsAdapter = new MyDonationsSimpleAdapter();

        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Received"));
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("My Requests"));
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("My Donations"));

        binding.tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                activeTab = tab.getPosition();
                loadTabData();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        loadTabData();
    }

    private void loadTabData() {
        String uid = LocalDataStore.getInstance().getCurrentUid();
        if (uid == null) return;

        if (activeTab == 0) {
            binding.rvRequests.setAdapter(requestAdapter);
            donationRepo.fetchIncomingRequests(uid, new DonationRepository.RequestListCallback() {
                @Override
                public void onLoaded(List<DonationRequest> requests) {
                    requestList.clear();
                    requestList.addAll(requests);
                    requestAdapter.notifyDataSetChanged();
                    binding.tvEmpty.setVisibility(requestList.isEmpty() ? View.VISIBLE : View.GONE);
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(DonationRequestsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        } else if (activeTab == 1) {
            binding.rvRequests.setAdapter(requestAdapter);
            donationRepo.fetchOutgoingRequests(uid, new DonationRepository.RequestListCallback() {
                @Override
                public void onLoaded(List<DonationRequest> requests) {
                    requestList.clear();
                    requestList.addAll(requests);
                    requestAdapter.notifyDataSetChanged();
                    binding.tvEmpty.setVisibility(requestList.isEmpty() ? View.VISIBLE : View.GONE);
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(DonationRequestsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            binding.rvRequests.setAdapter(myDonationsAdapter);
            donationRepo.fetchMyDonations(uid, new DonationRepository.DonationListCallback() {
                @Override
                public void onLoaded(List<Donation> donations) {
                    myDonations.clear();
                    myDonations.addAll(donations);
                    myDonationsAdapter.notifyDataSetChanged();
                    binding.tvEmpty.setVisibility(myDonations.isEmpty() ? View.VISIBLE : View.GONE);
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(DonationRequestsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private class RequestAdapter extends RecyclerView.Adapter<RequestAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemDonationRequestBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            DonationRequest r = requestList.get(position);
            holder.binding.tvItemTitle.setText(r.getDonationTitle());
            holder.binding.tvStatusBadge.setText(r.getRequestStatus());
            holder.binding.tvRequesterInfo.setText(
                    activeTab == 0
                            ? "Requested by: " + r.getRequesterName()
                            : "FREE (₹0) Donation Request"
            );
            holder.binding.tvMessage.setText(
                    r.getMessage() != null && !r.getMessage().isEmpty() ? r.getMessage() : "No message attached."
            );

            if (Constants.REQUEST_ACCEPTED.equals(r.getRequestStatus())) {
                holder.binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_green);
                holder.binding.tvStatusBadge.setTextColor(ContextCompat.getColor(DonationRequestsActivity.this, R.color.dark_green));
            } else if (Constants.REQUEST_REJECTED.equals(r.getRequestStatus())) {
                holder.binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_red);
                holder.binding.tvStatusBadge.setTextColor(ContextCompat.getColor(DonationRequestsActivity.this, R.color.error_red));
            } else {
                holder.binding.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_amber);
                holder.binding.tvStatusBadge.setTextColor(ContextCompat.getColor(DonationRequestsActivity.this, R.color.warning_amber));
            }

            boolean canRespond = activeTab == 0 && Constants.REQUEST_PENDING.equals(r.getRequestStatus());
            holder.binding.actionRow.setVisibility(canRespond ? View.VISIBLE : View.GONE);

            holder.binding.btnAccept.setOnClickListener(v -> respond(r, true));
            holder.binding.btnReject.setOnClickListener(v -> respond(r, false));
        }

        private void respond(DonationRequest r, boolean accept) {
            donationRepo.respondToRequest(r, accept, new DonationRepository.ActionCallback() {
                @Override
                public void onSuccess(String message) {
                    Toast.makeText(DonationRequestsActivity.this, message, Toast.LENGTH_SHORT).show();
                    loadTabData();
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(DonationRequestsActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        }

        @Override
        public int getItemCount() { return requestList.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemDonationRequestBinding binding;
            VH(ItemDonationRequestBinding b) {
                super(b.getRoot());
                this.binding = b;
            }
        }
    }

    private class MyDonationsSimpleAdapter extends RecyclerView.Adapter<MyDonationsSimpleAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemDonationRequestBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Donation d = myDonations.get(position);
            holder.binding.tvItemTitle.setText(d.getProductName());
            holder.binding.tvStatusBadge.setText(d.getDonationStatus());
            holder.binding.tvRequesterInfo.setText("FREE (₹0) • " + d.getLocation());
            holder.binding.tvMessage.setText(d.getDescription());
            holder.binding.actionRow.setVisibility(View.GONE);
        }

        @Override
        public int getItemCount() { return myDonations.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemDonationRequestBinding binding;
            VH(ItemDonationRequestBinding b) {
                super(b.getRoot());
                this.binding = b;
            }
        }
    }
}
