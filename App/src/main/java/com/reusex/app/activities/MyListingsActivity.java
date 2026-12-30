package com.reusex.app.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.reusex.app.R;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityMyListingsBinding;
import com.reusex.app.databinding.ItemMyListingBinding;
import com.reusex.app.models.Product;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;

import java.util.ArrayList;
import java.util.List;

public class MyListingsActivity extends AppCompatActivity {

    private ActivityMyListingsBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private final List<Product> listings = new ArrayList<>();
    private MyListingAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMyListingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnNewListing.setOnClickListener(v ->
                startActivity(new Intent(this, ProductUploadActivity.class)));

        binding.rvMyListings.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MyListingAdapter();
        binding.rvMyListings.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadMyListings();
    }

    private void loadMyListings() {
        String uid = LocalDataStore.getInstance().getCurrentUid();
        if (uid == null) return;
        productRepo.fetchMyListings(uid, new ProductRepository.ProductListCallback() {
            @Override
            public void onLoaded(List<Product> products, int nextOffset, boolean hasMore) {
                listings.clear();
                listings.addAll(products);
                adapter.notifyDataSetChanged();
                binding.emptyState.setVisibility(listings.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(MyListingsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private class MyListingAdapter extends RecyclerView.Adapter<MyListingAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemMyListingBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Product p = listings.get(position);
            holder.binding.tvTitle.setText(p.getProductName());
            holder.binding.tvPrice.setText(CurrencyUtils.formatInr(p.getPrice()));
            holder.binding.tvApprovalBadge.setText(p.getApprovalStatus());
            holder.binding.tvAvailabilityBadge.setText(p.getAvailabilityStatus());

            if (Constants.APPROVAL_APPROVED.equals(p.getApprovalStatus())) {
                holder.binding.tvApprovalBadge.setBackgroundResource(R.drawable.bg_badge_green);
                holder.binding.tvApprovalBadge.setTextColor(ContextCompat.getColor(MyListingsActivity.this, R.color.dark_green));
            } else if (Constants.APPROVAL_REJECTED.equals(p.getApprovalStatus())) {
                holder.binding.tvApprovalBadge.setBackgroundResource(R.drawable.bg_badge_red);
                holder.binding.tvApprovalBadge.setTextColor(ContextCompat.getColor(MyListingsActivity.this, R.color.error_red));
            } else {
                holder.binding.tvApprovalBadge.setBackgroundResource(R.drawable.bg_badge_amber);
                holder.binding.tvApprovalBadge.setTextColor(ContextCompat.getColor(MyListingsActivity.this, R.color.warning_amber));
            }

            Glide.with(holder.itemView.getContext())
                    .load(p.getPrimaryImage())
                    .placeholder(R.drawable.bg_placeholder_image)
                    .centerCrop()
                    .into(holder.binding.ivThumb);

            holder.binding.btnEdit.setOnClickListener(v -> {
                Intent intent = new Intent(MyListingsActivity.this, ProductUploadActivity.class);
                intent.putExtra(Constants.EXTRA_PRODUCT_ID, p.getProductId());
                startActivity(intent);
            });

            boolean alreadySold = Constants.AVAILABILITY_SOLD.equals(p.getAvailabilityStatus());
            holder.binding.btnMarkSold.setEnabled(!alreadySold);
            holder.binding.btnMarkSold.setText(alreadySold ? "Sold" : "Mark Sold");
            holder.binding.btnMarkSold.setOnClickListener(v ->
                    productRepo.markAsSold(p.getProductId(), new ProductRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(MyListingsActivity.this, message, Toast.LENGTH_SHORT).show();
                            loadMyListings();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(MyListingsActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    })
            );

            holder.binding.btnDelete.setOnClickListener(v ->
                    new AlertDialog.Builder(MyListingsActivity.this)
                            .setTitle("Delete Listing?")
                            .setMessage("Remove " + p.getProductName() + " permanently?")
                            .setPositiveButton("Delete", (d, w) ->
                                    productRepo.deleteProduct(p.getProductId(), new ProductRepository.ActionCallback() {
                                        @Override
                                        public void onSuccess(String message) {
                                            Toast.makeText(MyListingsActivity.this, message, Toast.LENGTH_SHORT).show();
                                            loadMyListings();
                                        }

                                        @Override
                                        public void onError(String message) {
                                            Toast.makeText(MyListingsActivity.this, message, Toast.LENGTH_SHORT).show();
                                        }
                                    })
                            )
                            .setNegativeButton("Cancel", null)
                            .show()
            );
        }

        @Override
        public int getItemCount() {
            return listings.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemMyListingBinding binding;
            VH(ItemMyListingBinding b) {
                super(b.getRoot());
                this.binding = b;
            }
        }
    }
}
