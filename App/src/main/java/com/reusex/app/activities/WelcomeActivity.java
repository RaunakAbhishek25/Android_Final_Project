package com.reusex.app.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.reusex.app.databinding.ActivityWelcomeBinding;
import com.reusex.app.utils.UIAnimUtils;

public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityWelcomeBinding binding = ActivityWelcomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        UIAnimUtils.attachPressEffect(binding.btnCreateAccount);
        UIAnimUtils.attachPressEffect(binding.btnSignIn);

        binding.btnCreateAccount.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        binding.btnSignIn.setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));
    }
}
