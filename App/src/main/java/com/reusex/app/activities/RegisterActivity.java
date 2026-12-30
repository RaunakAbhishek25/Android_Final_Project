package com.reusex.app.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.databinding.ActivityRegisterBinding;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.utils.ImageUtils;
import com.reusex.app.utils.ValidationUtils;

public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private final AuthRepository authRepository = new AuthRepository();
    private Uri selectedImageUri;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && ImageUtils.isValidImageUri(this, uri)) {
                    selectedImageUri = uri;
                    binding.ivProfilePreview.setImageURI(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.tvPickPhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        binding.ivProfilePreview.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        binding.tvGoToLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        binding.btnRegister.setOnClickListener(v -> attemptRegister());
    }

    private void attemptRegister() {
        String fullName = textOf(binding.etFullName);
        String email = textOf(binding.etEmail);
        String mobile = textOf(binding.etMobile);
        String password = textOf(binding.etPassword);
        String confirm = textOf(binding.etConfirmPassword);

        binding.tilFullName.setError(null);
        binding.tilEmail.setError(null);
        binding.tilMobile.setError(null);
        binding.tilPassword.setError(null);
        binding.tilConfirmPassword.setError(null);

        if (!ValidationUtils.isValidName(fullName)) {
            binding.tilFullName.setError("Enter a valid full name (2–60 characters)");
            return;
        }
        if (!ValidationUtils.isValidEmail(email)) {
            binding.tilEmail.setError("Enter a valid email address");
            return;
        }
        if (!ValidationUtils.isValidIndianMobile(mobile)) {
            binding.tilMobile.setError("Enter a valid 10-digit Indian mobile number");
            return;
        }
        if (!ValidationUtils.isValidPassword(password)) {
            binding.tilPassword.setError("Password must be at least 8 characters");
            return;
        }
        if (!password.equals(confirm)) {
            binding.tilConfirmPassword.setError("Passwords do not match");
            return;
        }

        setLoading(true);
        authRepository.registerUser(
                this,
                fullName,
                email,
                ValidationUtils.normalizeIndianMobile(mobile),
                password,
                selectedImageUri,
                new AuthRepository.AuthCallback() {
                    @Override
                    public void onSuccess(User user) {
                        setLoading(false);
                        Toast.makeText(
                                RegisterActivity.this,
                                "Account created! Welcome to ReuseX.",
                                Toast.LENGTH_LONG
                        ).show();
                        Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                    }

                    @Override
                    public void onError(String message) {
                        setLoading(false);
                        Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnRegister.setEnabled(!loading);
    }

    private String textOf(com.google.android.material.textfield.TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }
}
