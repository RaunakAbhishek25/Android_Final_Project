package com.reusex.app.activities;

import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.reusex.app.R;
import com.reusex.app.databinding.ActivityEditProfileBinding;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.utils.ImageUtils;
import com.reusex.app.utils.ValidationUtils;

public class EditProfileActivity extends AppCompatActivity {

    private ActivityEditProfileBinding binding;
    private final AuthRepository authRepo = new AuthRepository();
    private Uri newAvatarUri;

    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && ImageUtils.isValidImageUri(this, uri)) {
                    newAvatarUri = uri;
                    binding.ivAvatar.setImageURI(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityEditProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.tvChangePhoto.setOnClickListener(v -> pickImage.launch("image/*"));
        binding.ivAvatar.setOnClickListener(v -> pickImage.launch("image/*"));

        authRepo.getCurrentUserProfile(new AuthRepository.UserCallback() {
            @Override
            public void onLoaded(User user) {
                binding.etFullName.setText(user.getFullName());
                binding.etMobile.setText(user.getMobile());
                binding.etCity.setText(user.getCity());
                binding.etState.setText(user.getState());
                if (user.getProfileImage() != null && !user.getProfileImage().isEmpty()) {
                    Glide.with(EditProfileActivity.this)
                            .load(user.getProfileImage())
                            .placeholder(R.drawable.ic_person)
                            .centerCrop()
                            .into(binding.ivAvatar);
                }
            }

            @Override
            public void onError(String message) {
                Toast.makeText(EditProfileActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnSaveProfile.setOnClickListener(v -> save());
    }

    private void save() {
        String name = binding.etFullName.getText() != null ? binding.etFullName.getText().toString().trim() : "";
        String mobile = binding.etMobile.getText() != null ? binding.etMobile.getText().toString().trim() : "";
        String city = binding.etCity.getText() != null ? binding.etCity.getText().toString().trim() : "All India";
        String state = binding.etState.getText() != null ? binding.etState.getText().toString().trim() : "All India";

        if (!ValidationUtils.isValidName(name)) {
            Toast.makeText(this, "Enter a valid full name", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!ValidationUtils.isValidIndianMobile(mobile)) {
            Toast.makeText(this, "Enter a valid 10-digit Indian mobile", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSaveProfile.setEnabled(false);
        authRepo.updateUserProfile(
                this,
                name,
                ValidationUtils.normalizeIndianMobile(mobile),
                city,
                state,
                newAvatarUri,
                new AuthRepository.SimpleCallback() {
                    @Override
                    public void onSuccess() {
                        binding.btnSaveProfile.setEnabled(true);
                        Toast.makeText(EditProfileActivity.this, "Profile updated!", Toast.LENGTH_SHORT).show();
                        finish();
                    }

                    @Override
                    public void onError(String message) {
                        binding.btnSaveProfile.setEnabled(true);
                        Toast.makeText(EditProfileActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }
}
