package com.reusex.app.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.R;
import com.reusex.app.adapters.ProductAdapter;
import com.reusex.app.databinding.ActivityMarketplaceBinding;
import com.reusex.app.models.Product;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class MarketplaceActivity extends AppCompatActivity {

    private ActivityMarketplaceBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private final List<Product> products = new ArrayList<>();
    private ProductAdapter adapter;

    private String selectedCategory = "All";
    private String selectedPrice = Constants.PRICE_ALL;
    private String selectedLocation = "All India";
    private String selectedSort = Constants.SORT_NEWEST;
    private String searchQuery = "";

    private int nextOffset = 0;
    private boolean hasMore = false;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMarketplaceBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getIntent().hasExtra(Constants.EXTRA_CATEGORY)) {
            selectedCategory = getIntent().getStringExtra(Constants.EXTRA_CATEGORY);
        }
        if (getIntent().hasExtra(Constants.EXTRA_PRICE_FILTER)) {
            String price = getIntent().getStringExtra(Constants.EXTRA_PRICE_FILTER);
            if (price != null && !price.isEmpty()) {
                selectedPrice = price;
            }
        }
        if (getIntent().hasExtra(Constants.EXTRA_SEARCH_QUERY)) {
            String q = getIntent().getStringExtra(Constants.EXTRA_SEARCH_QUERY);
            if (q != null) {
                searchQuery = q;
                binding.etSearch.setText(q);
            }
        }
        selectedLocation = new SessionManager(this).getSelectedCity();
        updateFilterChips();

        binding.btnBack.setOnClickListener(v -> finish());
        setupRecycler();
        setupFilters();
        loadProducts(true);
    }

    private void setupRecycler() {
        GridLayoutManager glm = new GridLayoutManager(this, 2);
        binding.rvMarketplace.setLayoutManager(glm);
        adapter = new ProductAdapter(products, true, product -> {
            Intent intent = new Intent(this, ProductDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_PRODUCT_ID, product.getProductId());
            startActivity(intent);
        });
        binding.rvMarketplace.setAdapter(adapter);

        binding.rvMarketplace.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 0 && !isLoading && hasMore) {
                    int lastVisible = glm.findLastVisibleItemPosition();
                    if (lastVisible >= products.size() - 4) {
                        loadProducts(false);
                    }
                }
            }
        });

        binding.swipeRefresh.setColorSchemeResources(R.color.dark_green, R.color.primary_green);
        binding.swipeRefresh.setOnRefreshListener(() -> loadProducts(true));
    }

    private void setupFilters() {
        binding.etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                searchQuery = binding.etSearch.getText() != null ? binding.etSearch.getText().toString().trim() : "";
                loadProducts(true);
                return true;
            }
            return false;
        });

        binding.chipCategoryFilter.setOnClickListener(v -> showCategoryDialog());
        binding.chipPriceFilter.setOnClickListener(v -> showPriceDialog());
        binding.chipLocationFilter.setOnClickListener(v -> showLocationDialog());
        binding.chipSortLabel.setOnClickListener(v -> showSortDialog());
        binding.btnSort.setOnClickListener(v -> showSortDialog());
    }

    private void showCategoryDialog() {
        List<String> cats = new ArrayList<>();
        cats.add("All");
        cats.addAll(Constants.CATEGORY_NAMES);
        String[] arr = cats.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Select Category")
                .setItems(arr, (d, which) -> {
                    selectedCategory = arr[which];
                    updateFilterChips();
                    loadProducts(true);
                })
                .show();
    }

    private void showPriceDialog() {
        String[] arr = Constants.PRICE_FILTERS.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Filter by Price (₹)")
                .setItems(arr, (d, which) -> {
                    selectedPrice = arr[which];
                    updateFilterChips();
                    loadProducts(true);
                })
                .show();
    }

    private void showLocationDialog() {
        String[] arr = Constants.POPULAR_CITIES.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Filter by Location")
                .setItems(arr, (d, which) -> {
                    selectedLocation = arr[which];
                    updateFilterChips();
                    loadProducts(true);
                })
                .show();
    }

    private void showSortDialog() {
        String[] arr = {
                Constants.SORT_NEWEST,
                Constants.SORT_PRICE_LOW_HIGH,
                Constants.SORT_PRICE_HIGH_LOW
        };
        new AlertDialog.Builder(this)
                .setTitle("Sort Products")
                .setItems(arr, (d, which) -> {
                    selectedSort = arr[which];
                    updateFilterChips();
                    loadProducts(true);
                })
                .show();
    }

    private void updateFilterChips() {
        binding.chipCategoryFilter.setText("Category: " + selectedCategory);
        binding.chipPriceFilter.setText("Price: " + selectedPrice);
        binding.chipLocationFilter.setText("Location: " + selectedLocation);
        binding.chipSortLabel.setText("Sort: " + selectedSort);
    }

    private void loadProducts(boolean reset) {
        isLoading = true;
        if (reset) {
            nextOffset = 0;
            binding.shimmerLayout.getRoot().setVisibility(View.VISIBLE);
            binding.emptyState.setVisibility(View.GONE);
        }

        productRepo.fetchApprovedProducts(
                selectedCategory,
                selectedPrice,
                selectedLocation,
                selectedSort,
                searchQuery,
                reset ? 0 : nextOffset,
                Constants.PAGE_SIZE,
                new ProductRepository.ProductListCallback() {
                    @Override
                    public void onLoaded(List<Product> result, int nextOff, boolean more) {
                        isLoading = false;
                        binding.shimmerLayout.getRoot().setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);

                        if (reset) products.clear();
                        products.addAll(result);
                        nextOffset = nextOff;
                        hasMore = more;
                        adapter.notifyDataSetChanged();

                        binding.emptyState.setVisibility(products.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message) {
                        isLoading = false;
                        binding.shimmerLayout.getRoot().setVisibility(View.GONE);
                        binding.swipeRefresh.setRefreshing(false);
                        Toast.makeText(MarketplaceActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }
}
