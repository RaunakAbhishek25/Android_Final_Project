package com.reusex.app.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.databinding.ActivityForgotPasswordBinding;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.utils.ValidationUtils;

import java.util.Map;

public class ForgotPasswordActivity extends AppCompatActivity {

    private ActivityForgotPasswordBinding binding;
    private final AuthRepository authRepository = new AuthRepository();

    private String recoveryAccessToken = "";
    private String recoveryRefreshToken = "";
    private long recoveryExpiresIn = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityForgotPasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSendReset.setOnClickListener(v -> handleResetRequest());
        binding.btnUpdatePassword.setOnClickListener(v -> handlePasswordUpdate());
        binding.tvUseCodeOrLink.setOnClickListener(v -> showResetStep(false,
                "Paste the reset link URL from your browser or enter your 6-digit email code."));
        binding.tvBackToRequest.setOnClickListener(v -> showRequestStep());

        if (!SupabaseClient.getInstance().isConfigured()) {
            binding.tvUseCodeOrLink.setVisibility(View.GONE);
        }

        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        Uri data = intent.getData();
        if (data == null) return;

        Map<String, String> params = SupabaseClient.parseRecoveryParams(data);
        String errorDesc = params.get("error_description");
        if (errorDesc == null || errorDesc.isEmpty()) {
            errorDesc = params.get("error");
        }
        if (errorDesc != null && !errorDesc.isEmpty()) {
            showRequestStep();
            Toast.makeText(this, errorDesc + " Please request a new reset link.", Toast.LENGTH_LONG).show();
            return;
        }

        String accessToken = params.get("access_token");
        if (accessToken != null && !accessToken.isEmpty()) {
            recoveryAccessToken = accessToken;
            recoveryRefreshToken = params.get("refresh_token") != null ? params.get("refresh_token") : "";
            try {
                String exp = params.get("expires_in");
                recoveryExpiresIn = exp != null && !exp.isEmpty() ? Long.parseLong(exp) : 3600L;
            } catch (NumberFormatException ignored) {
                recoveryExpiresIn = 3600L;
            }
            showResetStep(true, "Email verified! Set your new password below.");
        }
    }

    private void handleResetRequest() {
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
        binding.tilEmail.setError(null);
        if (!ValidationUtils.isValidEmail(email)) {
            binding.tilEmail.setError("Enter a valid registered email");
            return;
        }

        if (SupabaseClient.getInstance().isConfigured()) {
            setLoading(true);
            authRepository.sendSupabasePasswordReset(email, new AuthRepository.SimpleCallback() {
                @Override
                public void onSuccess() {
                    setLoading(false);
                    showResetStep(false,
                            "Reset email sent to " + email + ". Tap the link in your inbox (or paste the link/code below).");
                }

                @Override
                public void onError(String message) {
                    setLoading(false);
                    Toast.makeText(ForgotPasswordActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
            return;
        }

        handleOfflineReset(email);
    }

    private void handlePasswordUpdate() {
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
        String codeOrLink = binding.etCodeOrLink.getText() != null
                ? binding.etCodeOrLink.getText().toString().trim() : "";
        String newPass = binding.etNewPassword.getText() != null
                ? binding.etNewPassword.getText().toString() : "";
        String confirmPass = binding.etConfirmPassword.getText() != null
                ? binding.etConfirmPassword.getText().toString() : "";

        binding.tilEmail.setError(null);
        binding.tilCodeOrLink.setError(null);
        binding.tilNewPassword.setError(null);
        binding.tilConfirmPassword.setError(null);

        if (!ValidationUtils.isValidPassword(newPass)) {
            binding.tilNewPassword.setError("Password must be at least 8 characters");
            return;
        }
        if (!newPass.equals(confirmPass)) {
            binding.tilConfirmPassword.setError("Passwords do not match");
            return;
        }

        if (!recoveryAccessToken.isEmpty()) {
            updateUsingAccessToken(recoveryAccessToken, recoveryRefreshToken, recoveryExpiresIn, newPass);
            return;
        }

        if (codeOrLink.isEmpty()) {
            binding.tilCodeOrLink.setError("Paste the reset link URL or enter the 6-digit code");
            return;
        }

        if (codeOrLink.contains("access_token=")) {
            Map<String, String> params = SupabaseClient.parseRecoveryParamsFromUrl(codeOrLink);
            String token = params.get("access_token");
            if (token == null || token.isEmpty()) {
                binding.tilCodeOrLink.setError("Could not find a valid reset token in that link");
                return;
            }
            String refresh = params.get("refresh_token") != null ? params.get("refresh_token") : "";
            long exp = 3600L;
            try {
                if (params.get("expires_in") != null) {
                    exp = Long.parseLong(params.get("expires_in"));
                }
            } catch (NumberFormatException ignored) {
            }
            updateUsingAccessToken(token, refresh, exp, newPass);
            return;
        }

        if (!ValidationUtils.isValidEmail(email)) {
            binding.tilEmail.setError("Enter the registered email address");
            return;
        }

        setLoading(true);
        authRepository.verifySupabaseRecoveryOtpAndReset(email, codeOrLink, newPass, new AuthRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                onPasswordResetComplete();
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(ForgotPasswordActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateUsingAccessToken(String accessToken, String refreshToken, long expiresIn, String newPass) {
        setLoading(true);
        authRepository.updateRecoveredSupabasePassword(
                accessToken,
                refreshToken,
                expiresIn,
                newPass,
                new AuthRepository.SimpleCallback() {
                    @Override
                    public void onSuccess() {
                        onPasswordResetComplete();
                    }

                    @Override
                    public void onError(String message) {
                        setLoading(false);
                        Toast.makeText(ForgotPasswordActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    private void onPasswordResetComplete() {
        setLoading(false);
        recoveryAccessToken = "";
        recoveryRefreshToken = "";
        recoveryExpiresIn = 0L;
        Toast.makeText(
                ForgotPasswordActivity.this,
                "Password updated! Please sign in with your new password.",
                Toast.LENGTH_LONG
        ).show();
        Intent login = new Intent(ForgotPasswordActivity.this, LoginActivity.class);
        login.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(login);
        finish();
    }

    private void showResetStep(boolean hasDeepLinkToken, String statusMessage) {
        binding.tvScreenTitle.setText("Set New Password");
        binding.tvScreenSubtitle.setText("Choose a strong new password for your ReuseX account.");
        binding.stepRequestContainer.setVisibility(View.GONE);
        binding.stepResetContainer.setVisibility(View.VISIBLE);
        binding.tilEmail.setVisibility(hasDeepLinkToken ? View.GONE : View.VISIBLE);
        binding.tilCodeOrLink.setVisibility(hasDeepLinkToken ? View.GONE : View.VISIBLE);
        binding.tvRecoveryStatus.setText(statusMessage);
    }

    private void showRequestStep() {
        recoveryAccessToken = "";
        recoveryRefreshToken = "";
        recoveryExpiresIn = 0L;
        binding.tvScreenTitle.setText("Reset Password");
        binding.tvScreenSubtitle.setText("Enter your registered email address and we will send a password reset link.");
        binding.tilEmail.setVisibility(View.VISIBLE);
        binding.stepRequestContainer.setVisibility(View.VISIBLE);
        binding.stepResetContainer.setVisibility(View.GONE);
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSendReset.setEnabled(!loading);
        binding.btnUpdatePassword.setEnabled(!loading);
    }

    private void handleOfflineReset(String email) {
        if (LocalDataStore.getInstance().findUserByEmail(email) == null) {
            binding.tilEmail.setError("No account found for this email address");
            return;
        }

        EditText input = new EditText(this);
        input.setHint("New password (min 8 characters)");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        new AlertDialog.Builder(this)
                .setTitle("Set New Password")
                .setMessage("Enter a new password for " + email)
                .setView(input)
                .setPositiveButton("Update Password", (dialog, which) -> {
                    String newPass = input.getText().toString();
                    if (!ValidationUtils.isValidPassword(newPass)) {
                        Toast.makeText(this, "Password must be at least 8 characters", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    setLoading(true);
                    authRepository.resetPasswordLocally(email, newPass, new AuthRepository.SimpleCallback() {
                        @Override
                        public void onSuccess() {
                            setLoading(false);
                            Toast.makeText(
                                    ForgotPasswordActivity.this,
                                    "Password updated successfully! You can now sign in.",
                                    Toast.LENGTH_LONG
                            ).show();
                            finish();
                        }

                        @Override
                        public void onError(String message) {
                            setLoading(false);
                            Toast.makeText(ForgotPasswordActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
