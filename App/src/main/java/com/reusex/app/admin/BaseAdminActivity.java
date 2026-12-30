package com.reusex.app.admin;

import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.R;
import com.reusex.app.auth.AuthGuard;

/**
 * Security gate inherited by every Admin Activity.
 * Prevents normal users from opening any Admin screen manually via Intent or ADB.
 */
public abstract class BaseAdminActivity extends AppCompatActivity {

    private boolean authorizedOnce = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        enforceAdminSecurity();
    }

    @Override
    protected void onResume() {
        super.onResume();
        enforceAdminSecurity();
    }

    private void enforceAdminSecurity() {
        AuthGuard.verifyAdminAccess(new AuthGuard.AdminVerifyCallback() {
            @Override
            public void onAuthorized() {
                if (!authorizedOnce) {
                    authorizedOnce = true;
                    onAdminAuthorized();
                }
            }

            @Override
            public void onDenied(String message) {
                Toast.makeText(BaseAdminActivity.this, getString(R.string.admin_access_denied), Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    protected void onAdminAuthorized() {
        // Subclasses can override to start loading privileged admin data only after verification succeeds.
    }
}
