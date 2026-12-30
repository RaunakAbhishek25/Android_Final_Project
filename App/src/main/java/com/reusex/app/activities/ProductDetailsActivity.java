package com.reusex.app.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.reusex.app.R;
import com.reusex.app.adapters.ImageSliderAdapter;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.databinding.ActivityProductDetailsBinding;
import com.reusex.app.models.Product;
import com.reusex.app.models.Report;
import com.reusex.app.models.User;
import com.reusex.app.repositories.ChatRepository;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.repositories.ReviewRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.SellerRatingUtils;
import com.reusex.app.utils.UIAnimUtils;

public class ProductDetailsActivity extends AppCompatActivity {

    private ActivityProductDetailsBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private final ChatRepository chatRepo = new ChatRepository();
    private final ReviewRepository reviewRepo = new ReviewRepository();

    private String productId;
    private Product currentProduct;
    private boolean isFavorite = false;
    private boolean viewRecorded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProductDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        productId = getIntent().getStringExtra(Constants.EXTRA_PRODUCT_ID);
        if (productId == null) {
            finish();
            return;
        }

        binding.btnBack.setOnClickListener(v -> finish());
        loadProduct();
    }

    private void loadProduct() {
        productRepo.getProductById(productId, new ProductRepository.SingleProductCallback() {
            @Override
            public void onLoaded(Product product) {
                currentProduct = product;
                if (!viewRecorded) {
                    viewRecorded = true;
                    productRepo.incrementProductView(product.getProductId());
                }
                bindProduct(product);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(ProductDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void bindProduct(Product p) {
        binding.tvPrice.setText(CurrencyUtils.formatInr(p.getPrice()));
        binding.tvProductName.setText(p.getProductName());
        binding.tvDescription.setText(p.getDescription());
        binding.tvCategoryBadge.setText(p.getCategory());
        binding.tvConditionBadge.setText(p.getCondition());
        binding.tvAvailability.setText(p.getAvailabilityStatus());
        binding.tvLocation.setText(p.getLocation() != null ? p.getLocation() : "India");
        binding.tvSellerName.setText(p.getSellerName() != null ? p.getSellerName() : "ReuseX Seller");
        binding.tvSellerLocation.setText((p.getLocation() != null ? p.getLocation() : "India") + " • Chat in-app");
        binding.tvSellerRating.setText("New");
        reviewRepo.fetchSellerReviews(p.getSellerId(), reviews -> {
            if (!isFinishing() && !isDestroyed()) {
                binding.tvSellerRating.setText(SellerRatingUtils.formatRatingBadge(reviews));
            }
        });

        int imgCount = Math.max(1, p.getImages().size());
        binding.vpProductImages.setAdapter(new ImageSliderAdapter(p.getImages()));
        binding.tvImageCounter.setText("1 / " + imgCount);
        binding.vpProductImages.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                binding.tvImageCounter.setText((position + 1) + " / " + imgCount);
            }
        });

        String myUid = LocalDataStore.getInstance().getCurrentUid();
        productRepo.checkFavorite(myUid, p.getProductId(), fav -> {
            isFavorite = fav;
            binding.btnWishlist.setImageResource(fav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
        });

        binding.btnWishlist.setOnClickListener(v -> {
            if (myUid == null) return;
            UIAnimUtils.animateHeartPop(binding.btnWishlist);
            productRepo.toggleFavorite(myUid, p.getProductId(), fav -> {
                isFavorite = fav;
                binding.btnWishlist.setImageResource(fav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
                Toast.makeText(this, fav ? "Added to Wishlist" : "Removed from Wishlist", Toast.LENGTH_SHORT).show();
            });
        });

        binding.btnShare.setOnClickListener(v -> {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, "Check out " + p.getProductName()
                    + " for " + CurrencyUtils.formatInr(p.getPrice()) + " on ReuseX! (" + p.getLocation() + ")");
            startActivity(Intent.createChooser(share, "Share Listing"));
        });

        binding.btnReport.setOnClickListener(v -> showReportDialog(p));

        UIAnimUtils.attachPressEffect(binding.btnBuyNow);
        UIAnimUtils.attachPressEffect(binding.btnContactSeller);

        boolean isOwnListing = myUid != null && myUid.equals(p.getSellerId());
        boolean isAvailable = Constants.AVAILABILITY_AVAILABLE.equals(p.getAvailabilityStatus());

        binding.btnBuyNow.setEnabled(!isOwnListing && isAvailable);
        binding.btnBuyNow.setText(isOwnListing ? "Your Listing" : (isAvailable ? "Buy Now" : "Sold Out"));

        binding.btnContactSeller.setEnabled(!isOwnListing);
        binding.btnContactSeller.setOnClickListener(v -> openChatWithSeller(p));

        binding.btnBuyNow.setOnClickListener(v -> {
            Intent intent = new Intent(this, CheckoutActivity.class);
            intent.putExtra(Constants.EXTRA_PRODUCT_ID, p.getProductId());
            startActivity(intent);
        });
    }

    private void openChatWithSeller(Product p) {
        String myUid = LocalDataStore.getInstance().getCurrentUid();
        if (myUid == null) return;
        User currentUser = LocalDataStore.getInstance().getCurrentUser();
        String fallbackEmail = SupabaseClient.getInstance().getCurrentEmail();
        String myName = currentUser != null && currentUser.getFullName() != null && !currentUser.getFullName().isEmpty()
                ? currentUser.getFullName()
                : (fallbackEmail != null && !fallbackEmail.isEmpty() ? fallbackEmail : "Buyer");

        chatRepo.getOrCreateChat(
                myUid,
                myName,
                p.getSellerId(),
                p.getSellerName(),
                p.getProductId(),
                p.getProductName(),
                new ChatRepository.ChatInitCallback() {
                    @Override
                    public void onReady(String chatId) {
                        Intent intent = new Intent(ProductDetailsActivity.this, ChatActivity.class);
                        intent.putExtra(Constants.EXTRA_CHAT_ID, chatId);
                        intent.putExtra(Constants.EXTRA_OTHER_USER_ID, p.getSellerId());
                        intent.putExtra(Constants.EXTRA_OTHER_USER_NAME, p.getSellerName());
                        intent.putExtra(Constants.EXTRA_PRODUCT_TITLE, p.getProductName());
                        startActivity(intent);
                    }

                    @Override
                    public void onError(String message) {
                        Toast.makeText(ProductDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void showReportDialog(Product p) {
        EditText input = new EditText(this);
        input.setHint("Reason (e.g., Fake item, inappropriate, spam)");
        new AlertDialog.Builder(this)
                .setTitle("Report Listing")
                .setView(input)
                .setPositiveButton("Submit Report", (d, w) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Toast.makeText(this, "Please enter a reason", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Report r = new Report();
                    r.setReporterId(LocalDataStore.getInstance().getCurrentUid());
                    r.setReportedUserId(p.getSellerId());
                    r.setProductId(p.getProductId());
                    r.setProductName(p.getProductName());
                    r.setReason(reason);
                    productRepo.submitReport(r, new ProductRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(ProductDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(ProductDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
