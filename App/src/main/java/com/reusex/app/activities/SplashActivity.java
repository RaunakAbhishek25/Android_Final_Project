package com.reusex.app.activities;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.AnimationUtils;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.R;
import com.reusex.app.admin.AdminDashboardActivity;
import com.reusex.app.auth.AuthGuard;
import com.reusex.app.databinding.ActivitySplashBinding;
import com.reusex.app.utils.SessionManager;

@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private ActivitySplashBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.logoContainer.startAnimation(AnimationUtils.loadAnimation(this, R.anim.splash_logo_anim));

        new Handler(Looper.getMainLooper()).postDelayed(this::routeNext, 1300);
    }

    private void routeNext() {
        SessionManager sessionManager = new SessionManager(this);
        if (!sessionManager.isOnboardingDone()) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        AuthGuard.verifyCurrentSession(new AuthGuard.SessionVerifyCallback() {
            @Override
            public void onUserVerified(boolean isAdmin) {
                Intent intent = isAdmin
                        ? new Intent(SplashActivity.this, AdminDashboardActivity.class)
                        : new Intent(SplashActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            }

            @Override
            public void onUnverifiedEmail() {
                startActivity(new Intent(SplashActivity.this, EmailVerificationActivity.class));
                finish();
            }

            @Override
            public void onBlocked() {
                Toast.makeText(SplashActivity.this, R.string.account_blocked, Toast.LENGTH_LONG).show();
                startActivity(new Intent(SplashActivity.this, WelcomeActivity.class));
                finish();
            }

            @Override
            public void onSignedOut() {
                startActivity(new Intent(SplashActivity.this, WelcomeActivity.class));
                finish();
            }
        });
    }
}
