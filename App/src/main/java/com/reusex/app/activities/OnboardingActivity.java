package com.reusex.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.reusex.app.R;
import com.reusex.app.adapters.OnboardingAdapter;
import com.reusex.app.databinding.ActivityOnboardingBinding;
import com.reusex.app.models.OnboardingItem;
import com.reusex.app.utils.SessionManager;
import com.reusex.app.utils.UIAnimUtils;

import java.util.Arrays;
import java.util.List;

public class OnboardingActivity extends AppCompatActivity {

    private ActivityOnboardingBinding binding;
    private List<OnboardingItem> slides;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        slides = Arrays.asList(
                new OnboardingItem(
                        "Buy & Resell in ₹",
                        "Discover verified second-hand electronics, books, furniture, and fashion at great Indian Rupee prices.",
                        R.drawable.ic_eco_leaf,
                        "ECO MARKETPLACE"
                ),
                new OnboardingItem(
                        "Donate What You Don't Need",
                        "Give away unused items for FREE to people nearby who truly need them and reduce landfill waste.",
                        R.drawable.ic_donate,
                        "FREE DONATIONS"
                ),
                new OnboardingItem(
                        "Safe Local Deals & Chat",
                        "Chat directly with buyers and sellers, track orders in real time, and trade with admin-moderated listings.",
                        R.drawable.ic_shield_admin,
                        "TRUSTED COMMUNITY"
                )
        );

        binding.viewPagerOnboarding.setAdapter(new OnboardingAdapter(slides));
        setupDots(0);

        binding.viewPagerOnboarding.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                setupDots(position);
                binding.btnNext.setText(position == slides.size() - 1 ? "Get Started" : "Next");
            }
        });

        binding.tvSkip.setOnClickListener(v -> finishOnboarding());
        binding.btnNext.setOnClickListener(v -> {
            int current = binding.viewPagerOnboarding.getCurrentItem();
            if (current < slides.size() - 1) {
                binding.viewPagerOnboarding.setCurrentItem(current + 1, true);
            } else {
                finishOnboarding();
            }
        });
    }

    private void setupDots(int activeIndex) {
        binding.dotsContainer.removeAllViews();
        for (int i = 0; i < slides.size(); i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    i == activeIndex ? 28 : 10,
                    10
            );
            params.setMargins(6, 0, 6, 0);
            dot.setLayoutParams(params);
            dot.setBackground(UIAnimUtils.createDotDrawable(ContextCompat.getColor(
                    this,
                    i == activeIndex ? R.color.primary_green : R.color.card_stroke
            )));
            binding.dotsContainer.addView(dot);
        }
    }

    private void finishOnboarding() {
        new SessionManager(this).setOnboardingDone(true);
        startActivity(new Intent(this, WelcomeActivity.class));
        finish();
    }
}
