package com.reusex.app.activities;

import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.adapters.ImageSliderAdapter;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityDonationDetailsBinding;
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.repositories.DonationRepository;
import com.reusex.app.utils.Constants;

public class DonationDetailsActivity extends AppCompatActivity {

    private ActivityDonationDetailsBinding binding;
    private final DonationRepository donationRepo = new DonationRepository();
    private final AuthRepository authRepo = new AuthRepository();
    private User currentUser;
    private Donation currentDonation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDonationDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        String donationId = getIntent().getStringExtra(Constants.EXTRA_DONATION_ID);
        if (donationId == null) {
            finish();
            return;
        }

        authRepo.getCurrentUserProfile(new AuthRepository.UserCallback() {
            @Override
            public void onLoaded(User user) { currentUser = user; }
            @Override
            public void onError(String message) {}
        });

        donationRepo.getDonationById(donationId, new DonationRepository.SingleDonationCallback() {
            @Override
            public void onLoaded(Donation donation) {
                currentDonation = donation;
                bindDonation(donation);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(DonationDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void bindDonation(Donation d) {
        binding.vpImages.setAdapter(new ImageSliderAdapter(d.getImages()));
        binding.tvTitle.setText(d.getProductName());
        binding.tvLocation.setText(d.getLocation());
        binding.tvDonor.setText("Donated by " + (d.getDonorName() != null ? d.getDonorName() : "Community Member"));
        binding.tvDescription.setText(d.getDescription());
        binding.tvStatus.setText(d.getDonationStatus());

        String myUid = LocalDataStore.getInstance().getCurrentUid();
        boolean isOwn = myUid != null && myUid.equals(d.getDonorId());
        boolean available = Constants.DONATION_AVAILABLE.equals(d.getDonationStatus());

        binding.btnRequestDonation.setEnabled(!isOwn && available);
        binding.btnRequestDonation.setText(isOwn ? "Your Donation" : (available ? "Request This Item (FREE)" : "Already Claimed"));

        binding.btnRequestDonation.setOnClickListener(v -> showRequestDialog(d));
    }

    private void showRequestDialog(Donation d) {
        EditText input = new EditText(this);
        input.setHint("Why do you need this item? (Optional pickup time)");
        new AlertDialog.Builder(this)
                .setTitle("Request Free Donation")
                .setMessage("This item is 100% FREE (₹0). Send a request to the donor:")
                .setView(input)
                .setPositiveButton("Send Request", (dialog, which) -> {
                    DonationRequest req = new DonationRequest();
                    req.setDonationId(d.getDonationId());
                    req.setDonationTitle(d.getProductName());
                    req.setDonationImage(d.getPrimaryImage());
                    req.setDonorId(d.getDonorId());
                    req.setRequesterId(LocalDataStore.getInstance().getCurrentUid());
                    req.setRequesterName(currentUser != null ? currentUser.getFullName() : "ReuseX Member");
                    req.setRequesterMobile(currentUser != null ? currentUser.getMobile() : "");
                    req.setMessage(input.getText().toString().trim());

                    donationRepo.requestDonation(req, new DonationRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(DonationDetailsActivity.this, message, Toast.LENGTH_LONG).show();
                            finish();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(DonationDetailsActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
