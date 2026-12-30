package com.reusex.app.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.razorpay.Checkout;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;
import com.reusex.app.BuildConfig;
import com.reusex.app.R;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityCheckoutBinding;
import com.reusex.app.models.Order;
import com.reusex.app.models.Product;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.repositories.OrderRepository;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.ValidationUtils;

import org.json.JSONObject;

public class CheckoutActivity extends AppCompatActivity implements PaymentResultWithDataListener {

    private ActivityCheckoutBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private final OrderRepository orderRepo = new OrderRepository();
    private final AuthRepository authRepo = new AuthRepository();

    private Product product;
    private User buyer;
    private Order pendingOnlineOrder;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCheckoutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        Checkout.preload(getApplicationContext());

        binding.btnBack.setOnClickListener(v -> finish());
        String productId = getIntent().getStringExtra(Constants.EXTRA_PRODUCT_ID);
        if (productId == null) {
            finish();
            return;
        }

        authRepo.getCurrentUserProfile(new AuthRepository.UserCallback() {
            @Override
            public void onLoaded(User user) {
                buyer = user;
                if (user.getMobile() != null) binding.etMobile.setText(user.getMobile());
            }

            @Override
            public void onError(String message) {}
        });

        productRepo.getProductById(productId, new ProductRepository.SingleProductCallback() {
            @Override
            public void onLoaded(Product loaded) {
                product = loaded;
                bindProduct();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(CheckoutActivity.this, message, Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        binding.btnConfirmOrder.setOnClickListener(v -> placeOrder());
    }

    private void bindProduct() {
        binding.tvProductTitle.setText(product.getProductName());
        binding.tvSellerInfo.setText("Seller: " + (product.getSellerName() != null ? product.getSellerName() : "ReuseX Seller"));
        String priceInr = CurrencyUtils.formatInr(product.getPrice());
        binding.tvProductPrice.setText(priceInr);
        binding.tvTotalAmount.setText(priceInr);

        Glide.with(this)
                .load(product.getPrimaryImage())
                .placeholder(R.drawable.bg_placeholder_image)
                .centerCrop()
                .into(binding.ivProductThumb);
    }

    private void placeOrder() {
        if (product == null) return;
        String address = binding.etAddress.getText() != null ? binding.etAddress.getText().toString().trim() : "";
        String mobile = binding.etMobile.getText() != null ? binding.etMobile.getText().toString().trim() : "";

        if (address.length() < 8) {
            binding.tilAddress.setError("Enter a complete delivery or meetup address");
            return;
        }
        binding.tilAddress.setError(null);

        if (!ValidationUtils.isValidIndianMobile(mobile)) {
            binding.tilMobile.setError("Enter a valid 10-digit Indian mobile number");
            return;
        }
        binding.tilMobile.setError(null);

        boolean isOnlineRazorpay = binding.rbRazorpay.isChecked();
        if (isOnlineRazorpay && (BuildConfig.RAZORPAY_KEY_ID == null || BuildConfig.RAZORPAY_KEY_ID.isEmpty())) {
            new AlertDialog.Builder(this)
                    .setTitle("Razorpay Merchant Setup Required")
                    .setMessage("Online payment requires a configured Razorpay Merchant Key (RAZORPAY_KEY_ID). Please configure your merchant credentials or select 'Pay on Delivery / Local Meetup'.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        Order order = new Order();
        order.setBuyerId(LocalDataStore.getInstance().getCurrentUid());
        order.setBuyerName(buyer != null ? buyer.getFullName() : "Buyer");
        order.setBuyerMobile(ValidationUtils.normalizeIndianMobile(mobile));
        order.setSellerId(product.getSellerId());
        order.setSellerName(product.getSellerName());
        order.setProductId(product.getProductId());
        order.setProductName(product.getProductName());
        order.setProductImage(product.getPrimaryImage());
        order.setPrice(product.getPrice());
        order.setShippingAddress(address);
        order.setPaymentMethod(isOnlineRazorpay ? "RAZORPAY" : "PAY_ON_DELIVERY");
        order.setPaymentStatus(isOnlineRazorpay ? Constants.PAYMENT_UNPAID : Constants.PAYMENT_COD);

        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnConfirmOrder.setEnabled(false);

        orderRepo.createOrder(order, new OrderRepository.OrderCallback() {
            @Override
            public void onCreated(Order created) {
                binding.progressBar.setVisibility(View.GONE);
                binding.btnConfirmOrder.setEnabled(true);
                if (isOnlineRazorpay) {
                    pendingOnlineOrder = created;
                    launchRazorpayCheckout(created);
                } else {
                    Toast.makeText(CheckoutActivity.this, "Order placed! Pay on Delivery / Meetup.", Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(CheckoutActivity.this, OrderDetailsActivity.class);
                    intent.putExtra(Constants.EXTRA_ORDER_ID, created.getOrderId());
                    startActivity(intent);
                    finish();
                }
            }

            @Override
            public void onError(String message) {
                binding.progressBar.setVisibility(View.GONE);
                binding.btnConfirmOrder.setEnabled(true);
                Toast.makeText(CheckoutActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void launchRazorpayCheckout(Order order) {
        Checkout checkout = new Checkout();
        checkout.setKeyID(BuildConfig.RAZORPAY_KEY_ID);
        try {
            JSONObject options = new JSONObject();
            options.put("name", "ReuseX Marketplace");
            options.put("description", order.getProductName());
            options.put("currency", "INR");
            options.put("amount", Math.round(order.getPrice() * 100)); // paise
            JSONObject prefill = new JSONObject();
            if (buyer != null && buyer.getEmail() != null) prefill.put("email", buyer.getEmail());
            prefill.put("contact", order.getBuyerMobile());
            options.put("prefill", prefill);
            checkout.open(this, options);
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open Razorpay checkout: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onPaymentSuccess(String razorpayPaymentId, PaymentData paymentData) {
        if (pendingOnlineOrder == null) return;
        binding.progressBar.setVisibility(View.VISIBLE);
        orderRepo.verifyRazorpayPaymentOnServer(
                pendingOnlineOrder.getOrderId(),
                paymentData != null ? paymentData.getOrderId() : "",
                razorpayPaymentId,
                paymentData != null ? paymentData.getSignature() : "",
                new OrderRepository.ActionCallback() {
                    @Override
                    public void onSuccess(String message) {
                        binding.progressBar.setVisibility(View.GONE);
                        Toast.makeText(CheckoutActivity.this, message, Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(CheckoutActivity.this, OrderDetailsActivity.class);
                        intent.putExtra(Constants.EXTRA_ORDER_ID, pendingOnlineOrder.getOrderId());
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onError(String message) {
                        binding.progressBar.setVisibility(View.GONE);
                        Toast.makeText(CheckoutActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    @Override
    public void onPaymentError(int code, String response, PaymentData paymentData) {
        Toast.makeText(this, "Payment cancelled or failed. Order remains unpaid.", Toast.LENGTH_LONG).show();
    }
}
