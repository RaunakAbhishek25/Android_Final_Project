package com.reusex.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.reusex.app.R;
import com.reusex.app.activities.DonateProductActivity;
import com.reusex.app.activities.DonationDetailsActivity;
import com.reusex.app.activities.DonationRequestsActivity;
import com.reusex.app.adapters.DonationAdapter;
import com.reusex.app.databinding.FragmentDonationsBinding;
import com.reusex.app.models.Donation;
import com.reusex.app.repositories.DonationRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class DonationsFragment extends Fragment {

    private FragmentDonationsBinding binding;
    private final DonationRepository donationRepo = new DonationRepository();
    private final List<Donation> donationList = new ArrayList<>();
    private DonationAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentDonationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.rvDonations.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new DonationAdapter(donationList, true, donation -> {
            Intent intent = new Intent(requireContext(), DonationDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donation.getDonationId());
            startActivity(intent);
        });
        binding.rvDonations.setAdapter(adapter);

        binding.btnDonateItem.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DonateProductActivity.class)));

        binding.btnDonationRequests.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DonationRequestsActivity.class)));

        binding.etSearchDonations.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadDonations();
                return true;
            }
            return false;
        });

        binding.swipeRefresh.setColorSchemeResources(R.color.dark_green, R.color.primary_green);
        binding.swipeRefresh.setOnRefreshListener(this::loadDonations);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadDonations();
    }

    private void loadDonations() {
        String loc = new SessionManager(requireContext()).getSelectedCity();
        String query = binding.etSearchDonations.getText() != null
                ? binding.etSearchDonations.getText().toString().trim() : "";
        donationRepo.fetchAvailableDonations(loc, query, new DonationRepository.DonationListCallback() {
            @Override
            public void onLoaded(List<Donation> donations) {
                if (binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                donationList.clear();
                donationList.addAll(donations);
                adapter.notifyDataSetChanged();
                binding.emptyState.setVisibility(donationList.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                if (binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
