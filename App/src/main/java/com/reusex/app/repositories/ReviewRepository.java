package com.reusex.app.repositories;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.SellerReview;
import com.reusex.app.models.Timestamp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles seller reviews & ratings across Supabase and LocalDataStore fallback.
 */
public class ReviewRepository {

    public interface ReviewListCallback {
        void onLoaded(List<SellerReview> reviews);
    }

    public interface SingleReviewCallback {
        void onLoaded(SellerReview review);
    }

    public interface SubmitCallback {
        void onSuccess(SellerReview review);
        void onError(String message);
    }

    private final LocalDataStore store = LocalDataStore.getInstance();
    private final SupabaseClient supabase = SupabaseClient.getInstance();

    public void fetchSellerReviews(String sellerId, ReviewListCallback callback) {
        if (sellerId == null || sellerId.isEmpty()) {
            callback.onLoaded(new ArrayList<>());
            return;
        }
        if (supabase.isConfigured()) {
            String query = "seller_reviews?seller_id=eq." + SupabaseClient.encode(sellerId)
                    + "&select=*&order=created_at.desc";
            supabase.restGet(query, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    List<SellerReview> list = new ArrayList<>();
                    for (int i = 0; i < rows.length(); i++) {
                        JSONObject o = rows.optJSONObject(i);
                        if (o != null) list.add(SupabaseJsonMapper.jsonToSellerReview(o));
                    }
                    callback.onLoaded(list);
                }

                @Override
                public void onError(String message) {
                    // Gracefully show no reviews if seller_reviews table isn't created yet
                    callback.onLoaded(new ArrayList<>());
                }
            });
            return;
        }
        List<SellerReview> local = store.getReviewsForSeller(sellerId);
        store.postToMain(() -> callback.onLoaded(local));
    }

    public void fetchReviewForOrder(String orderId, SingleReviewCallback callback) {
        if (orderId == null || orderId.isEmpty()) {
            callback.onLoaded(null);
            return;
        }
        if (supabase.isConfigured()) {
            String query = "seller_reviews?order_id=eq." + SupabaseClient.encode(orderId) + "&select=*";
            supabase.restGet(query, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    SellerReview r = rows.length() > 0 && rows.optJSONObject(0) != null
                            ? SupabaseJsonMapper.jsonToSellerReview(rows.optJSONObject(0))
                            : null;
                    callback.onLoaded(r);
                }

                @Override
                public void onError(String message) {
                    callback.onLoaded(null);
                }
            });
            return;
        }
        SellerReview local = store.findReviewByOrderId(orderId);
        store.postToMain(() -> callback.onLoaded(local));
    }

    public void submitReview(SellerReview review, SubmitCallback callback) {
        if (review == null || review.getRating() < 1 || review.getRating() > 5) {
            callback.onError("Please select a rating between 1 and 5 stars.");
            return;
        }
        if (supabase.isConfigured()) {
            try {
                JSONObject payload = SupabaseJsonMapper.sellerReviewToJson(review);
                supabase.restPost("seller_reviews", payload, false, new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        SellerReview saved = rows.length() > 0 && rows.optJSONObject(0) != null
                                ? SupabaseJsonMapper.jsonToSellerReview(rows.optJSONObject(0))
                                : review;
                        callback.onSuccess(saved);
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                });
            } catch (Exception e) {
                callback.onError("Unable to submit review.");
            }
            return;
        }

        if (store.findReviewByOrderId(review.getOrderId()) != null) {
            store.postToMain(() -> callback.onError("You have already rated this order."));
            return;
        }
        review.setReviewId(store.generateId("rev"));
        review.setCreatedAt(Timestamp.now());
        store.addSellerReview(review);
        store.postToMain(() -> callback.onSuccess(review));
    }
}
