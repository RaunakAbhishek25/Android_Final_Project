package com.reusex.app.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.reusex.app.R;
import com.reusex.app.auth.AuthGuard;
import com.reusex.app.databinding.ActivityMainBinding;
import com.reusex.app.fragments.CategoriesFragment;
import com.reusex.app.fragments.DonationsFragment;
import com.reusex.app.fragments.HomeFragment;
import com.reusex.app.fragments.ProfileFragment;
import com.reusex.app.utils.UIAnimUtils;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private int currentTabId = R.id.nav_home;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {});

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        askNotificationPermissionIfNeeded();
        switchFragment(new HomeFragment());

        UIAnimUtils.attachPressEffect(binding.btnSellCenter);
        binding.btnSellCenter.setOnClickListener(v -> showSellOrDonateSheet());
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNav, (v, insets) -> WindowInsetsCompat.CONSUMED);

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_sell) {
                showSellOrDonateSheet();
                return false; // Keep current tab highlighted
            }
            if (id == currentTabId) return true;
            currentTabId = id;
            if (id == R.id.nav_home) {
                switchFragment(new HomeFragment());
            } else if (id == R.id.nav_categories) {
                switchFragment(new CategoriesFragment());
            } else if (id == R.id.nav_donations) {
                switchFragment(new DonationsFragment());
            } else if (id == R.id.nav_profile) {
                switchFragment(new ProfileFragment());
            }
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        AuthGuard.verifyCurrentSession(new AuthGuard.SessionVerifyCallback() {
            @Override
            public void onUserVerified(boolean isAdmin) {}

            @Override
            public void onUnverifiedEmail() {
                startActivity(new Intent(MainActivity.this, EmailVerificationActivity.class));
                finish();
            }

            @Override
            public void onBlocked() {
                Toast.makeText(MainActivity.this, R.string.account_blocked, Toast.LENGTH_LONG).show();
                startActivity(new Intent(MainActivity.this, WelcomeActivity.class));
                finish();
            }

            @Override
            public void onSignedOut() {
                startActivity(new Intent(MainActivity.this, WelcomeActivity.class));
                finish();
            }
        });
    }

    public void selectTab(int menuItemId) {
        binding.bottomNav.setSelectedItemId(menuItemId);
    }

    private void switchFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.anim.fade_in, R.anim.fade_out)
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    private void showSellOrDonateSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.bottom_sheet_sell_donate, null);
        view.findViewById(R.id.cardSellProduct).setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, ProductUploadActivity.class));
        });
        view.findViewById(R.id.cardDonateItem).setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, DonateProductActivity.class));
        });
        dialog.setContentView(view);
        dialog.show();
    }

    private void askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }
}
