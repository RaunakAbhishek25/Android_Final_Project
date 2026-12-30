package com.reusex.app.activities;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.reusex.app.R;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityOrderDetailsBinding;
import com.reusex.app.models.Order;
import com.reusex.app.models.SellerReview;
import com.reusex.app.repositories.OrderRepository;
import com.reusex.app.repositories.ReviewRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.DateUtils;

public class OrderDetailsActivity extends AppCompatActivity {

    private ActivityOrderDetailsBinding binding;
    private final OrderRepository orderRepo = new OrderRepository();
    private final ReviewRepository reviewRepo = new ReviewRepository();
    private String orderId;
    private Order currentOrder;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrderDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        orderId = getIntent().getStringExtra(Constants.EXTRA_ORDER_ID);
        if (orderId == null) {
            finish();
            return;
        }
        loadOrder();
    }

    private void loadOrder() {
        orderRepo.getOrderById(orderId, new OrderRepository.SingleOrderCallback() {
            @Override
            public void onLoaded(Order order) {
                currentOrder = order;
                bindOrder(order);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(OrderDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void bindOrder(Order o) {
        binding.tvOrderId.setText("Order #" + o.getOrderId());
        binding.tvProductName.setText(o.getProductName());
        binding.tvPrice.setText(CurrencyUtils.formatInr(o.getPrice()));
        binding.tvOrderStatus.setText(o.getOrderStatus());
        binding.tvPaymentStatus.setText(o.getPaymentStatus());

        binding.tvBuyerSellerInfo.setText(
                "Buyer: " + o.getBuyerName() + " (" + o.getBuyerMobile() + ")\n"
                        + "Seller: " + o.getSellerName() + "\n"
                        + "Address: " + o.getShippingAddress() + "\n"
                        + "Placed: " + DateUtils.formatDateTime(o.getCreatedAt())
        );

        String myUid = LocalDataStore.getInstance().getCurrentUid();
        boolean isBuyer = myUid != null && myUid.equals(o.getBuyerId());
        boolean isSeller = myUid != null && myUid.equals(o.getSellerId());

        boolean canCancel = (isBuyer || isSeller)
                && (Constants.ORDER_PENDING.equals(o.getOrderStatus())
                || Constants.ORDER_CONFIRMED.equals(o.getOrderStatus()));

        binding.btnCancelOrder.setVisibility(canCancel ? View.VISIBLE : View.GONE);
        binding.btnCancelOrder.setOnClickListener(v -> updateStatus(Constants.ORDER_CANCELLED));

        String nextStatus = nextSellerStatus(o.getOrderStatus());
        if (isSeller && nextStatus != null) {
            binding.btnAdvanceStatus.setVisibility(View.VISIBLE);
            binding.btnAdvanceStatus.setText("Mark as " + nextStatus);
            binding.btnAdvanceStatus.setOnClickListener(v -> updateStatus(nextStatus));
        } else {
            binding.btnAdvanceStatus.setVisibility(View.GONE);
        }

        bindTrackingStepper(o.getOrderStatus());
        bindSellerRatingSection(o, isBuyer);
    }

    private void bindSellerRatingSection(Order o, boolean isBuyer) {
        if (!isBuyer || !Constants.ORDER_DELIVERED.equals(o.getOrderStatus())) {
            binding.cardRateSeller.setVisibility(View.GONE);
            return;
        }
        binding.cardRateSeller.setVisibility(View.VISIBLE);
        binding.tvRatePrompt.setText("Rate your experience with " + (o.getSellerName() != null ? o.getSellerName() : "the seller"));
        reviewRepo.fetchReviewForOrder(o.getOrderId(), existing -> {
            if (existing != null) {
                showSubmittedReview(existing);
            } else {
                binding.rateInputGroup.setVisibility(View.VISIBLE);
                binding.tvSubmittedReview.setVisibility(View.GONE);
                binding.btnSubmitReview.setEnabled(true);
                binding.btnSubmitReview.setOnClickListener(v -> submitSellerReview(o));
            }
        });
    }

    private void submitSellerReview(Order o) {
        int stars = Math.round(binding.ratingBarSeller.getRating());
        if (stars < 1 || stars > 5) {
            Toast.makeText(this, "Please select at least 1 star.", Toast.LENGTH_SHORT).show();
            return;
        }
        String comment = binding.etReviewComment.getText() != null
                ? binding.etReviewComment.getText().toString().trim() : "";

        SellerReview review = new SellerReview();
        review.setOrderId(o.getOrderId());
        review.setProductId(o.getProductId());
        review.setSellerId(o.getSellerId());
        review.setBuyerId(o.getBuyerId());
        review.setBuyerName(o.getBuyerName());
        review.setRating(stars);
        review.setComment(comment);

        binding.btnSubmitReview.setEnabled(false);
        reviewRepo.submitReview(review, new ReviewRepository.SubmitCallback() {
            @Override
            public void onSuccess(SellerReview saved) {
                showSubmittedReview(saved);
                Toast.makeText(OrderDetailsActivity.this, "Thank you for rating the seller!", Toast.LENGTH_LONG).show();
            }

            @Override
            public void onError(String message) {
                binding.btnSubmitReview.setEnabled(true);
                Toast.makeText(OrderDetailsActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showSubmittedReview(SellerReview r) {
        binding.rateInputGroup.setVisibility(View.GONE);
        binding.tvSubmittedReview.setVisibility(View.VISIBLE);
        String msg = "Your Rating: ★ " + r.getRating() + " / 5";
        if (r.getComment() != null && !r.getComment().trim().isEmpty()) {
            msg += "\n\"" + r.getComment().trim() + "\"";
        }
        binding.tvSubmittedReview.setText(msg);
    }

    private void bindTrackingStepper(String status) {
        if (Constants.ORDER_CANCELLED.equals(status)) {
            binding.cardTracking.setVisibility(View.GONE);
            return;
        }
        binding.cardTracking.setVisibility(View.VISIBLE);
        int stage = 1;
        if (Constants.ORDER_CONFIRMED.equals(status)) stage = 2;
        else if (Constants.ORDER_PROCESSING.equals(status)) stage = 3;
        else if (Constants.ORDER_SHIPPED.equals(status)) stage = 4;
        else if (Constants.ORDER_DELIVERED.equals(status)) stage = 5;

        binding.progressTracking.setProgress(stage);
        TextView[] steps = {
                binding.stepPending,
                binding.stepConfirmed,
                binding.stepProcessing,
                binding.stepShipped,
                binding.stepDelivered
        };
        int activeColor = ContextCompat.getColor(this, R.color.dark_green);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_hint);
        for (int i = 0; i < steps.length; i++) {
            boolean done = (i + 1) <= stage;
            steps[i].setTextColor(done ? activeColor : inactiveColor);
            steps[i].setTypeface(null, done ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private String nextSellerStatus(String current) {
        if (Constants.ORDER_PENDING.equals(current)) return Constants.ORDER_CONFIRMED;
        if (Constants.ORDER_CONFIRMED.equals(current)) return Constants.ORDER_PROCESSING;
        if (Constants.ORDER_PROCESSING.equals(current)) return Constants.ORDER_SHIPPED;
        if (Constants.ORDER_SHIPPED.equals(current)) return Constants.ORDER_DELIVERED;
        return null;
    }

    private void updateStatus(String status) {
        orderRepo.updateOrderStatus(orderId, status, new OrderRepository.ActionCallback() {
            @Override
            public void onSuccess(String message) {
                Toast.makeText(OrderDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                loadOrder();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(OrderDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
