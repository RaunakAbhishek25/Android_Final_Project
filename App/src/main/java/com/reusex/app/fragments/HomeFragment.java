package com.reusex.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.viewpager2.widget.ViewPager2;

import com.reusex.app.R;
import com.reusex.app.activities.ChatListActivity;
import com.reusex.app.activities.DonateProductActivity;
import com.reusex.app.activities.DonationDetailsActivity;
import com.reusex.app.activities.LocationPickerActivity;
import com.reusex.app.activities.MainActivity;
import com.reusex.app.activities.MarketplaceActivity;
import com.reusex.app.activities.NotificationsActivity;
import com.reusex.app.activities.ProductDetailsActivity;
import com.reusex.app.activities.ProductUploadActivity;
import com.reusex.app.adapters.BannerCarouselAdapter;
import com.reusex.app.adapters.CategoryAdapter;
import com.reusex.app.adapters.DonationAdapter;
import com.reusex.app.adapters.ProductAdapter;
import com.reusex.app.databinding.FragmentHomeBinding;
import com.reusex.app.models.BannerSlide;
import com.reusex.app.models.Donation;
import com.reusex.app.models.Product;
import com.reusex.app.repositories.DonationRepository;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.HomeSectionUtils;
import com.reusex.app.utils.SessionManager;
import com.reusex.app.utils.UIAnimUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class HomeFragment extends Fragment {

    private static final long BANNER_AUTO_SCROLL_MS = 4200L;

    private FragmentHomeBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private final DonationRepository donationRepo = new DonationRepository();
    private SessionManager sessionManager;

    private final List<Product> featuredList = new ArrayList<>();
    private final List<Product> recentList = new ArrayList<>();
    private final List<Product> recommendedList = new ArrayList<>();
    private final List<Product> popularList = new ArrayList<>();
    private final List<Donation> donationList = new ArrayList<>();

    private ProductAdapter featuredAdapter;
    private ProductAdapter recentAdapter;
    private ProductAdapter recommendedAdapter;
    private ProductAdapter popularAdapter;
    private DonationAdapter donationAdapter;

    private final List<BannerSlide> bannerSlides = Arrays.asList(
            new BannerSlide(
                    "REUSE MORE. WASTE LESS.",
                    "Give Unused Items a Second Life",
                    "Buy verified pre-owned deals in ₹ from trusted sellers nearby.",
                    "Explore Deals",
                    R.drawable.bg_banner_eco,
                    0
            ),
            new BannerSlide(
                    "SELL IN 30 SECONDS",
                    "Turn Clutter into Instant ₹",
                    "List phones, laptops, books & furniture with zero listing fees.",
                    "+ Sell Now",
                    R.drawable.bg_banner_accent,
                    1
            ),
            new BannerSlide(
                    "100% FREE • ₹0",
                    "Share Kindness with Community",
                    "Donate unused essentials or claim free items in your city.",
                    "Donate Now",
                    R.drawable.bg_banner_donate,
                    2
            )
    );

    private final Handler bannerHandler = new Handler(Looper.getMainLooper());
    private final Runnable bannerScrollRunnable = new Runnable() {
        @Override
        public void run() {
            if (binding == null) return;
            int next = (binding.vpBannerCarousel.getCurrentItem() + 1) % bannerSlides.size();
            binding.vpBannerCarousel.setCurrentItem(next, true);
            bannerHandler.postDelayed(this, BANNER_AUTO_SCROLL_MS);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionManager = new SessionManager(requireContext());

        setupBannerCarousel();
        setupRecyclerViews();
        setupClicks();
        loadHomeData();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && sessionManager != null) {
            binding.tvSelectedLocation.setText(sessionManager.getSelectedLocationLabel());
        }
        loadHomeData();
        bannerHandler.removeCallbacks(bannerScrollRunnable);
        bannerHandler.postDelayed(bannerScrollRunnable, BANNER_AUTO_SCROLL_MS);
    }

    @Override
    public void onPause() {
        super.onPause();
        bannerHandler.removeCallbacks(bannerScrollRunnable);
    }

    private void setupBannerCarousel() {
        binding.vpBannerCarousel.setAdapter(new BannerCarouselAdapter(bannerSlides, slide -> {
            if (slide.actionType == 0) {
                startActivity(new Intent(requireContext(), MarketplaceActivity.class));
            } else if (slide.actionType == 1) {
                startActivity(new Intent(requireContext(), ProductUploadActivity.class));
            } else {
                startActivity(new Intent(requireContext(), DonateProductActivity.class));
            }
        }));
        setupBannerDots(0);
        binding.vpBannerCarousel.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                setupBannerDots(position);
            }
        });
    }

    private void setupBannerDots(int activeIndex) {
        if (binding == null) return;
        binding.bannerDots.removeAllViews();
        for (int i = 0; i < bannerSlides.size(); i++) {
            View dot = new View(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    i == activeIndex ? 24 : 8,
                    8
            );
            params.setMargins(5, 0, 5, 0);
            dot.setLayoutParams(params);
            dot.setBackground(UIAnimUtils.createDotDrawable(ContextCompat.getColor(
                    requireContext(),
                    i == activeIndex ? R.color.dark_green : R.color.card_stroke
            )));
            binding.bannerDots.addView(dot);
        }
    }

    private void setupRecyclerViews() {
        binding.rvCategories.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvCategories.setAdapter(new CategoryAdapter(Constants.getDefaultCategories(), false, item -> {
            Intent intent = new Intent(requireContext(), MarketplaceActivity.class);
            intent.putExtra(Constants.EXTRA_CATEGORY, item.getName());
            startActivity(intent);
        }));

        ProductAdapter.OnProductClickListener openProduct = product -> {
            Intent intent = new Intent(requireContext(), ProductDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_PRODUCT_ID, product.getProductId());
            startActivity(intent);
        };

        featuredAdapter = new ProductAdapter(featuredList, false, openProduct);
        recentAdapter = new ProductAdapter(recentList, false, openProduct);
        recommendedAdapter = new ProductAdapter(recommendedList, false, openProduct);
        popularAdapter = new ProductAdapter(popularList, false, openProduct);

        binding.rvFeatured.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvFeatured.setAdapter(featuredAdapter);

        binding.rvRecent.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvRecent.setAdapter(recentAdapter);

        binding.rvRecommended.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvRecommended.setAdapter(recommendedAdapter);

        binding.rvPopular.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvPopular.setAdapter(popularAdapter);

        donationAdapter = new DonationAdapter(donationList, false, donation -> {
            Intent intent = new Intent(requireContext(), DonationDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donation.getDonationId());
            startActivity(intent);
        });
        binding.rvHomeDonations.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvHomeDonations.setAdapter(donationAdapter);
    }

    private void setupClicks() {
        binding.btnLocationSelector.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LocationPickerActivity.class)));

        binding.btnNotifications.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), NotificationsActivity.class)));

        binding.btnChatInbox.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ChatListActivity.class)));

        binding.searchBarBox.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MarketplaceActivity.class)));

        binding.tvViewAllFeatured.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MarketplaceActivity.class)));

        binding.tvSeeAllCategories.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(R.id.nav_categories);
            }
        });

        binding.btnHomeBrowseDonations.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(R.id.nav_donations);
            }
        });

        binding.btnHomeDonateNow.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DonateProductActivity.class)));

        binding.swipeRefresh.setColorSchemeResources(R.color.dark_green, R.color.primary_green);
        binding.swipeRefresh.setOnRefreshListener(this::loadHomeData);
    }

    private void loadHomeData() {
        if (binding == null) return;
        binding.shimmerLayout.getRoot().setVisibility(View.VISIBLE);
        binding.emptyHomeState.setVisibility(View.GONE);
        String locationFilter = sessionManager.getSelectedCity();

        productRepo.fetchApprovedProducts(
                "All",
                Constants.PRICE_ALL,
                locationFilter,
                Constants.SORT_NEWEST,
                null,
                0,
                20,
                new ProductRepository.ProductListCallback() {
                    @Override
                    public void onLoaded(List<Product> products, int nextOffset, boolean hasMore) {
                        if (binding == null) return;
                        binding.shimmerLayout.getRoot().setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);

                        HomeSectionUtils.Sections sections = HomeSectionUtils.buildSections(products);

                        recentList.clear();
                        recentList.addAll(sections.recent);
                        recentAdapter.notifyDataSetChanged();

                        featuredList.clear();
                        featuredList.addAll(sections.featured);
                        featuredAdapter.notifyDataSetChanged();

                        recommendedList.clear();
                        recommendedList.addAll(sections.recommended);
                        recommendedAdapter.notifyDataSetChanged();

                        popularList.clear();
                        popularList.addAll(sections.popular);
                        popularAdapter.notifyDataSetChanged();

                        boolean empty = products.isEmpty();
                        binding.sectionFeatured.setVisibility(sections.featured.isEmpty() ? View.GONE : View.VISIBLE);
                        binding.sectionRecent.setVisibility(sections.recent.isEmpty() ? View.GONE : View.VISIBLE);
                        binding.sectionRecommended.setVisibility(sections.recommended.isEmpty() ? View.GONE : View.VISIBLE);
                        binding.sectionPopular.setVisibility(sections.popular.isEmpty() ? View.GONE : View.VISIBLE);
                        binding.emptyHomeState.setVisibility(empty ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message) {
                        if (binding == null) return;
                        binding.shimmerLayout.getRoot().setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        binding.emptyHomeState.setVisibility(View.VISIBLE);
                    }
                }
        );

        donationRepo.fetchAvailableDonations(locationFilter, null, new DonationRepository.DonationListCallback() {
            @Override
            public void onLoaded(List<Donation> donations) {
                if (binding == null) return;
                donationList.clear();
                donationList.addAll(donations);
                donationAdapter.notifyDataSetChanged();
            }

            @Override
            public void onError(String message) {}
        });
    }

    @Override
    public void onDestroyView() {
        bannerHandler.removeCallbacks(bannerScrollRunnable);
        super.onDestroyView();
        binding = null;
    }
}
