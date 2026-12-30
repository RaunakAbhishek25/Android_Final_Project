package com.reusex.app.fragments;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.reusex.app.R;
import com.reusex.app.activities.ChatListActivity;
import com.reusex.app.activities.DonationRequestsActivity;
import com.reusex.app.activities.EditProfileActivity;
import com.reusex.app.activities.HelpSupportActivity;
import com.reusex.app.activities.MyListingsActivity;
import com.reusex.app.activities.OrdersActivity;
import com.reusex.app.activities.SettingsActivity;
import com.reusex.app.activities.WelcomeActivity;
import com.reusex.app.activities.WishlistActivity;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.databinding.FragmentProfileBinding;
import com.reusex.app.models.Order;
import com.reusex.app.models.Product;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.repositories.OrderRepository;
import com.reusex.app.repositories.ProductRepository;

import java.util.List;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private final AuthRepository authRepo = new AuthRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View.OnClickListener openEdit = v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class));
        binding.btnEditProfile.setOnClickListener(openEdit);
        binding.rowEditProfile.setOnClickListener(openEdit);

        View.OnClickListener openListings = v ->
                startActivity(new Intent(requireContext(), MyListingsActivity.class));
        binding.rowMyListings.setOnClickListener(openListings);
        binding.statListings.setOnClickListener(openListings);

        View.OnClickListener openOrders = v ->
                startActivity(new Intent(requireContext(), OrdersActivity.class));
        binding.rowOrders.setOnClickListener(openOrders);
        binding.statOrders.setOnClickListener(openOrders);

        binding.rowDonations.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DonationRequestsActivity.class)));

        View.OnClickListener openWishlist = v ->
                startActivity(new Intent(requireContext(), WishlistActivity.class));
        binding.rowWishlist.setOnClickListener(openWishlist);
        binding.statWishlist.setOnClickListener(openWishlist);

        binding.rowChats.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ChatListActivity.class)));

        binding.rowSettings.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));

        binding.rowHelp.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), HelpSupportActivity.class)));

        binding.rowLogout.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Logout")
                        .setMessage("Are you sure you want to sign out of ReuseX?")
                        .setPositiveButton("Logout", (d, w) -> {
                            authRepo.signOut();
                            Intent intent = new Intent(requireContext(), WelcomeActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                        })
                        .setNegativeButton("Cancel", null)
                        .show()
        );
    }

    @Override
    public void onResume() {
        super.onResume();
        loadUserProfile();
        loadQuickStats();
    }

    private void loadUserProfile() {
        authRepo.getCurrentUserProfile(new AuthRepository.UserCallback() {
            @Override
            public void onLoaded(User user) {
                if (binding == null) return;
                binding.tvUserName.setText(user.getFullName());
                binding.tvUserEmail.setText(user.getEmail());
                String loc = user.getCity() != null && !user.getCity().isEmpty() ? user.getCity() : "All India";
                binding.tvUserLocation.setText(loc);

                if (user.getProfileImage() != null && !user.getProfileImage().isEmpty()) {
                    Glide.with(requireContext())
                            .load(user.getProfileImage())
                            .placeholder(R.drawable.ic_person)
                            .centerCrop()
                            .into(binding.ivAvatar);
                }
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void loadQuickStats() {
        if (binding == null) return;
        LocalDataStore store = LocalDataStore.getInstance();
        String uid = store.getCurrentUid();
        if (uid == null) return;

        if (SupabaseClient.getInstance().isConfigured()) {
            ProductRepository productRepo = new ProductRepository();
            OrderRepository orderRepo = new OrderRepository();
            productRepo.fetchMyListings(uid, new ProductRepository.ProductListCallback() {
                @Override
                public void onLoaded(List<Product> products, int nextOffset, boolean hasMore) {
                    if (binding != null) binding.tvListingsCount.setText(String.valueOf(products.size()));
                }

                @Override
                public void onError(String message) {}
            });
            orderRepo.fetchBuyerOrders(uid, new OrderRepository.OrderListCallback() {
                @Override
                public void onLoaded(List<Order> orders) {
                    if (binding != null) binding.tvOrdersCount.setText(String.valueOf(orders.size()));
                }

                @Override
                public void onError(String message) {}
            });
            productRepo.fetchWishlistProducts(uid, new ProductRepository.ProductListCallback() {
                @Override
                public void onLoaded(List<Product> products, int nextOffset, boolean hasMore) {
                    if (binding != null) binding.tvWishlistCount.setText(String.valueOf(products.size()));
                }

                @Override
                public void onError(String message) {}
            });
            return;
        }

        int listings = 0;
        for (Product p : store.getProductsSnapshot()) {
            if (uid.equals(p.getSellerId())) listings++;
        }

        int orders = 0;
        for (Order o : store.getOrdersSnapshot()) {
            if (uid.equals(o.getBuyerId()) || uid.equals(o.getSellerId())) orders++;
        }

        int wishlist = store.getFavoriteProductIds(uid).size();

        binding.tvListingsCount.setText(String.valueOf(listings));
        binding.tvOrdersCount.setText(String.valueOf(orders));
        binding.tvWishlistCount.setText(String.valueOf(wishlist));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
