package com.reusex.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.admin.AdminDashboardActivity;
import com.reusex.app.databinding.ActivityAdminLoginBinding;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.utils.ValidationUtils;

/**
 * Dedicated Admin Login screen. Public Admin registration is disabled.
 * Normal users attempting to authenticate here are rejected with:
 * "Access Denied! You are not authorized as an Admin."
 */
public class AdminLoginActivity extends AppCompatActivity {

    private ActivityAdminLoginBinding binding;
    private final AuthRepository authRepository = new AuthRepository();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnAdminLogin.setOnClickListener(v -> attemptAdminLogin());
    }

    private void attemptAdminLogin() {
        String email = binding.etAdminEmail.getText() != null ? binding.etAdminEmail.getText().toString().trim() : "";
        String password = binding.etAdminPassword.getText() != null ? binding.etAdminPassword.getText().toString() : "";

        binding.tilAdminEmail.setError(null);
        binding.tilAdminPassword.setError(null);
        binding.tvAdminError.setVisibility(View.GONE);

        if (!ValidationUtils.isValidEmail(email)) {
            binding.tilAdminEmail.setError("Enter a valid admin email");
            return;
        }
        if (password.isEmpty()) {
            binding.tilAdminPassword.setError("Enter your password");
            return;
        }

        setLoading(true);
        authRepository.loginAdmin(email, password, new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(User user) {
                setLoading(false);
                Intent intent = new Intent(AdminLoginActivity.this, AdminDashboardActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                binding.tvAdminError.setText(message);
                binding.tvAdminError.setVisibility(View.VISIBLE);
                Toast.makeText(AdminLoginActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnAdminLogin.setEnabled(!loading);
    }
}
