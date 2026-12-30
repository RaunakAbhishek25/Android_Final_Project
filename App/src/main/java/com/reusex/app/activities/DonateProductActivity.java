package com.reusex.app.activities;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.reusex.app.adapters.SelectedImageAdapter;
import com.reusex.app.databinding.ActivityDonateProductBinding;
import com.reusex.app.models.Donation;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.repositories.DonationRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.ImageUtils;
import com.reusex.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class DonateProductActivity extends AppCompatActivity {

    private ActivityDonateProductBinding binding;
    private final DonationRepository donationRepo = new DonationRepository();
    private final AuthRepository authRepo = new AuthRepository();
    private final List<Uri> imageUris = new ArrayList<>();
    private SelectedImageAdapter imageAdapter;
    private User currentUser;

    private final ActivityResultLauncher<String> pickImages =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris == null) return;
                for (Uri uri : uris) {
                    if (imageUris.size() >= Constants.MAX_PRODUCT_IMAGES) break;
                    if (ImageUtils.isValidImageUri(this, uri)) {
                        imageUris.add(uri);
                    }
                }
                imageAdapter.notifyDataSetChanged();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDonateProductBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.actvCategory.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, Constants.CATEGORY_NAMES));
        binding.actvCategory.setText(Constants.CATEGORY_NAMES.get(5), false); // Books default

        imageAdapter = new SelectedImageAdapter(imageUris, pos -> {
            imageUris.remove(pos);
            imageAdapter.notifyDataSetChanged();
        });
        binding.rvSelectedImages.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        binding.rvSelectedImages.setAdapter(imageAdapter);
        binding.btnAddPhotos.setOnClickListener(v -> pickImages.launch("image/*"));

        String loc = new SessionManager(this).getSelectedLocationLabel();
        if (!"All India".equals(loc)) binding.etLocation.setText(loc);

        authRepo.getCurrentUserProfile(new AuthRepository.UserCallback() {
            @Override
            public void onLoaded(User user) { currentUser = user; }
            @Override
            public void onError(String message) {}
        });

        binding.btnPostDonation.setOnClickListener(v -> submitDonation());
    }

    private void submitDonation() {
        String title = binding.etTitle.getText() != null ? binding.etTitle.getText().toString().trim() : "";
        String desc = binding.etDescription.getText() != null ? binding.etDescription.getText().toString().trim() : "";
        String location = binding.etLocation.getText() != null ? binding.etLocation.getText().toString().trim() : "";
        String category = binding.actvCategory.getText().toString().trim();

        if (title.length() < 3) {
            binding.tilTitle.setError("Enter item name");
            return;
        }
        binding.tilTitle.setError(null);

        if (desc.length() < 8) {
            binding.tilDescription.setError("Add a brief description");
            return;
        }
        binding.tilDescription.setError(null);

        if (location.isEmpty()) {
            binding.tilLocation.setError("Enter pickup city / state");
            return;
        }
        binding.tilLocation.setError(null);

        if (imageUris.isEmpty()) {
            Toast.makeText(this, "Please add at least 1 photo", Toast.LENGTH_SHORT).show();
            return;
        }

        Donation d = new Donation();
        d.setProductName(title);
        d.setCategory(category.isEmpty() ? "Other Products" : category);
        d.setCondition("Good");
        d.setDescription(desc);
        d.setLocation(location);
        String[] parts = location.split(",");
        d.setCity(parts[0].trim());
        d.setState(parts.length > 1 ? parts[1].trim() : parts[0].trim());
        if (currentUser != null) d.setDonorName(currentUser.getFullName());

        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnPostDonation.setEnabled(false);

        donationRepo.createDonation(this, d, imageUris, new DonationRepository.ActionCallback() {
            @Override
            public void onSuccess(String message) {
                binding.progressBar.setVisibility(View.GONE);
                binding.btnPostDonation.setEnabled(true);
                Toast.makeText(DonateProductActivity.this, message, Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(String message) {
                binding.progressBar.setVisibility(View.GONE);
                binding.btnPostDonation.setEnabled(true);
                Toast.makeText(DonateProductActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
