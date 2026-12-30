package com.reusex.app.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivitySettingsBinding;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.utils.SessionManager;
import com.reusex.app.utils.ValidationUtils;

public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivitySettingsBinding binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        SessionManager sessionManager = new SessionManager(this);
        binding.btnBack.setOnClickListener(v -> finish());

        binding.switchNotifications.setChecked(sessionManager.isNotificationsEnabled());
        binding.switchNotifications.setOnCheckedChangeListener((buttonView, isChecked) ->
                sessionManager.setNotificationsEnabled(isChecked));

        binding.tvChangeLocation.setOnClickListener(v ->
                startActivity(new Intent(this, LocationPickerActivity.class)));

        binding.tvResetPassword.setOnClickListener(v -> {
            User user = LocalDataStore.getInstance().getCurrentUser();
            if (user == null || user.getEmail() == null) return;

            EditText input = new EditText(this);
            input.setHint("New password (min 8 characters)");
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

            new AlertDialog.Builder(this)
                    .setTitle("Change Password")
                    .setMessage("Enter a new password for " + user.getEmail())
                    .setView(input)
                    .setPositiveButton("Update", (d, w) -> {
                        String newPass = input.getText().toString();
                        if (!ValidationUtils.isValidPassword(newPass)) {
                            Toast.makeText(this, "Password must be at least 8 characters", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        new AuthRepository().resetPasswordLocally(user.getEmail(), newPass, new AuthRepository.SimpleCallback() {
                            @Override
                            public void onSuccess() {
                                Toast.makeText(SettingsActivity.this, "Password updated successfully!", Toast.LENGTH_LONG).show();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(SettingsActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        });
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }
}
