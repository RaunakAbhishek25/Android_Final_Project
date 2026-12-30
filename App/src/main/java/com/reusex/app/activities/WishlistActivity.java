package com.reusex.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;

import com.reusex.app.adapters.ProductAdapter;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityWishlistBinding;
import com.reusex.app.models.Product;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;

public class WishlistActivity extends AppCompatActivity {

    private ActivityWishlistBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private final List<Product> list = new ArrayList<>();
    private ProductAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWishlistBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvWishlist.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new ProductAdapter(list, true, product -> {
            Intent intent = new Intent(this, ProductDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_PRODUCT_ID, product.getProductId());
            startActivity(intent);
        });
        binding.rvWishlist.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadWishlist();
    }

    private void loadWishlist() {
        String uid = LocalDataStore.getInstance().getCurrentUid();
        if (uid == null) return;
        productRepo.fetchWishlistProducts(uid, new ProductRepository.ProductListCallback() {
            @Override
            public void onLoaded(List<Product> products, int nextOffset, boolean hasMore) {
                list.clear();
                list.addAll(products);
                adapter.notifyDataSetChanged();
                binding.emptyState.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(WishlistActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
