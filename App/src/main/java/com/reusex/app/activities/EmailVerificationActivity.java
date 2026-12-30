package com.reusex.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityEmailVerificationBinding;
import com.reusex.app.models.User;

public class EmailVerificationActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityEmailVerificationBinding binding = ActivityEmailVerificationBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        LocalDataStore store = LocalDataStore.getInstance();
        User user = store.getCurrentUser();
        if (user != null && user.getEmail() != null) {
            binding.tvEmailInfo.setText(
                    "Confirm your local ReuseX account (" + user.getEmail() + ") to continue."
            );
        }

        binding.btnCheckVerified.setOnClickListener(v -> {
            User current = store.getCurrentUser();
            if (current == null) {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
                return;
            }
            store.markEmailVerified(current.getUid());
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });

        binding.btnResend.setOnClickListener(v ->
                Toast.makeText(this, "Local account ready — tap 'I Have Verified My Email' to continue.", Toast.LENGTH_SHORT).show()
        );

        binding.btnSignOut.setOnClickListener(v -> {
            store.setCurrentUid(null);
            Intent intent = new Intent(this, WelcomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }
}
