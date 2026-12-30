package com.reusex.app.repositories;

import android.content.Context;
import android.net.Uri;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.Product;
import com.reusex.app.models.Report;
import com.reusex.app.models.Timestamp;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.ImageUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class ProductRepository {

    public interface ProductListCallback {
        void onLoaded(List<Product> products, int nextOffset, boolean hasMore);
        void onError(String message);
    }

    public interface SingleProductCallback {
        void onLoaded(Product product);
        void onError(String message);
    }

    public interface FavoriteStatusCallback {
        void onResult(boolean isFavorite);
    }

    public interface ActionCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    public interface ReportListCallback {
        void onLoaded(List<Report> reports);
    }

    private final LocalDataStore store = LocalDataStore.getInstance();
    private final SupabaseClient supabase = SupabaseClient.getInstance();

    public void fetchApprovedProducts(
            String category,
            String priceBracket,
            String cityFilter,
            String sortBy,
            String searchQuery,
            int offset,
            int limit,
            ProductListCallback callback
    ) {
        if (supabase.isConfigured()) {
            fetchApprovedFromSupabase(category, priceBracket, cityFilter, sortBy, searchQuery, offset, limit, callback);
            return;
        }

        List<Product> filtered = new ArrayList<>();
        for (Product p : store.getProductsSnapshot()) {
            if (!Constants.APPROVAL_APPROVED.equals(p.getApprovalStatus())) continue;
            if (!Constants.AVAILABILITY_AVAILABLE.equals(p.getAvailabilityStatus())) continue;
            if (!matchesFilters(p, category, priceBracket, cityFilter, searchQuery)) continue;
            filtered.add(p);
        }

        if (Constants.SORT_PRICE_LOW_HIGH.equals(sortBy)) {
            filtered.sort(Comparator.comparingDouble(Product::getPrice));
        } else if (Constants.SORT_PRICE_HIGH_LOW.equals(sortBy)) {
            filtered.sort((a, b) -> Double.compare(b.getPrice(), a.getPrice()));
        } else {
            filtered.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        }

        int safeOffset = Math.max(0, Math.min(offset, filtered.size()));
        int end = Math.min(filtered.size(), safeOffset + limit);
        List<Product> page = new ArrayList<>(filtered.subList(safeOffset, end));
        boolean hasMore = end < filtered.size();

        store.postToMain(() -> callback.onLoaded(page, end, hasMore));
    }

    private void fetchApprovedFromSupabase(
            String category,
            String priceBracket,
            String cityFilter,
            String sortBy,
            String searchQuery,
            int offset,
            int limit,
            ProductListCallback callback
    ) {
        StringBuilder q = new StringBuilder("products?approval_status=eq.")
                .append(Constants.APPROVAL_APPROVED)
                .append("&availability_status=eq.")
                .append(Constants.AVAILABILITY_AVAILABLE);

        if (category != null && !category.isEmpty() && !"All".equalsIgnoreCase(category)) {
            q.append("&category=eq.").append(SupabaseClient.encode(category));
        }
        if (Constants.SORT_PRICE_LOW_HIGH.equals(sortBy)) {
            q.append("&order=price.asc");
        } else if (Constants.SORT_PRICE_HIGH_LOW.equals(sortBy)) {
            q.append("&order=price.desc");
        } else {
            q.append("&order=created_at.desc");
        }
        q.append("&limit=").append(limit).append("&offset=").append(Math.max(0, offset));

        // Sync user's favorites cache in parallel if signed in
        String uid = supabase.getCurrentUid();
        if (uid != null && !uid.isEmpty()) {
            supabase.restGet("favorites?user_id=eq." + SupabaseClient.encode(uid) + "&select=product_id",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            for (int i = 0; i < rows.length(); i++) {
                                String pid = rows.optJSONObject(i).optString("product_id", "");
                                if (!pid.isEmpty()) {
                                    store.setFavoriteCached(uid, pid, true);
                                }
                            }
                        }

                        @Override
                        public void onError(String message) {}
                    });
        }

        supabase.restGet(q.toString(), new SupabaseClient.JsonArrayCallback() {
            @Override
            public void onSuccess(JSONArray rows) {
                List<Product> results = new ArrayList<>();
                for (int i = 0; i < rows.length(); i++) {
                    Product p = SupabaseJsonMapper.jsonToProduct(rows.optJSONObject(i));
                    if (matchesFilters(p, null, priceBracket, cityFilter, searchQuery)) {
                        results.add(p);
                    }
                }
                boolean hasMore = rows.length() >= limit;
                callback.onLoaded(results, offset + rows.length(), hasMore);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    private boolean matchesFilters(Product p, String category, String priceBracket, String cityFilter, String searchQuery) {
        if (category != null && !category.isEmpty() && !"All".equalsIgnoreCase(category)) {
            if (!category.equalsIgnoreCase(p.getCategory())) return false;
        }
        if (!CurrencyUtils.matchesPriceBracket(p.getPrice(), priceBracket)) {
            return false;
        }
        if (cityFilter != null && !cityFilter.isEmpty() && !"All India".equalsIgnoreCase(cityFilter)) {
            String cityToken = cityFilter.split(",")[0].trim().toLowerCase(Locale.ROOT);
            String loc = (p.getLocation() + " " + p.getCity() + " " + p.getState()).toLowerCase(Locale.ROOT);
            if (!loc.contains(cityToken)) return false;
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String q = searchQuery.trim().toLowerCase(Locale.ROOT);
            String haystack = (p.getProductName() + " " + p.getDescription() + " " + p.getCategory()).toLowerCase(Locale.ROOT);
            if (!haystack.contains(q)) return false;
        }
        return true;
    }

    public void getProductById(String productId, SingleProductCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("products?product_id=eq." + SupabaseClient.encode(productId) + "&select=*",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (rows.length() == 0) {
                                callback.onError("Product not found");
                                return;
                            }
                            callback.onLoaded(SupabaseJsonMapper.jsonToProduct(rows.optJSONObject(0)));
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        Product p = store.findProductById(productId);
        if (p != null) {
            store.postToMain(() -> callback.onLoaded(p));
        } else {
            store.postToMain(() -> callback.onError("Product not found"));
        }
    }

    public void incrementProductView(String productId) {
        if (productId == null || productId.trim().isEmpty()) return;
        if (supabase.isConfigured()) {
            try {
                JSONObject params = new JSONObject();
                params.put("p_product_id", productId);
                supabase.rpcPost("increment_product_view", params, null);
            } catch (Exception ignored) {
            }
            return;
        }
        store.incrementProductView(productId);
    }

    public void fetchMyListings(String sellerId, ProductListCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("products?seller_id=eq." + SupabaseClient.encode(sellerId) + "&order=created_at.desc",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            List<Product> list = new ArrayList<>();
                            for (int i = 0; i < rows.length(); i++) {
                                list.add(SupabaseJsonMapper.jsonToProduct(rows.optJSONObject(i)));
                            }
                            callback.onLoaded(list, list.size(), false);
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        List<Product> list = new ArrayList<>();
        for (Product p : store.getProductsSnapshot()) {
            if (sellerId.equals(p.getSellerId())) {
                list.add(p);
            }
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list, list.size(), false));
    }

    public void saveProduct(
            Context context,
            Product product,
            List<Uri> newImageUris,
            boolean isEditMode,
            ActionCallback callback
    ) {
        if (supabase.isConfigured()) {
            saveProductToSupabase(context, product, newImageUris, isEditMode, callback);
            return;
        }

        String uid = store.getCurrentUid();
        if (uid == null) {
            store.postToMain(() -> callback.onError("Please log in first."));
            return;
        }
        String productId = isEditMode && product.getProductId() != null
                ? product.getProductId()
                : store.generateId("prod");
        product.setProductId(productId);
        product.setSellerId(uid);

        if (!isEditMode) {
            product.setApprovalStatus(Constants.APPROVAL_APPROVED);
            product.setAvailabilityStatus(Constants.AVAILABILITY_AVAILABLE);
            product.setCreatedAt(Timestamp.now());
        } else if (product.getApprovalStatus() == null) {
            product.setApprovalStatus(Constants.APPROVAL_APPROVED);
        }

        if (newImageUris != null && !newImageUris.isEmpty()) {
            List<String> combined = new ArrayList<>(product.getImages());
            for (Uri uri : newImageUris) {
                try {
                    String localUrl = ImageUtils.saveCompressedImageLocally(
                            context,
                            uri,
                            "products/" + productId,
                            UUID.randomUUID().toString() + ".jpg"
                    );
                    combined.add(localUrl);
                } catch (Exception e) {
                    String msg = e.getMessage() != null ? e.getMessage() : "Image compression failed";
                    store.postToMain(() -> callback.onError(msg));
                    return;
                }
            }
            product.setImages(combined);
        }

        store.upsertProduct(product);
        String successMsg = isEditMode
                ? "Product updated successfully!"
                : "Product listed successfully!";
        store.postToMain(() -> callback.onSuccess(successMsg));
    }

    private void saveProductToSupabase(
            Context context,
            Product product,
            List<Uri> newImageUris,
            boolean isEditMode,
            ActionCallback callback
    ) {
        String uid = supabase.getCurrentUid();
        if (uid == null || uid.isEmpty()) {
            supabase.postToMain(() -> callback.onError("Please log in first."));
            return;
        }
        String productId = isEditMode && product.getProductId() != null
                ? product.getProductId()
                : UUID.randomUUID().toString();
        product.setProductId(productId);
        product.setSellerId(uid);
        if (!isEditMode) {
            product.setApprovalStatus(Constants.APPROVAL_APPROVED);
            product.setAvailabilityStatus(Constants.AVAILABILITY_AVAILABLE);
        } else if (product.getApprovalStatus() == null) {
            product.setApprovalStatus(Constants.APPROVAL_APPROVED);
        }

        if (newImageUris == null || newImageUris.isEmpty()) {
            upsertSupabaseProductRow(product, isEditMode, callback);
            return;
        }

        List<String> uploadedUrls = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger remaining = new AtomicInteger(newImageUris.size());
        AtomicInteger failed = new AtomicInteger(0);

        for (Uri uri : newImageUris) {
            String path = "products/" + uid + "/" + productId + "/" + UUID.randomUUID().toString() + ".jpg";
            supabase.uploadImage(context, uri, path, new SupabaseClient.UploadCallback() {
                @Override
                public void onUploaded(String publicUrl) {
                    uploadedUrls.add(publicUrl);
                    if (remaining.decrementAndGet() == 0) {
                        if (failed.get() > 0 && uploadedUrls.isEmpty()) {
                            callback.onError("Failed to upload product images.");
                        } else {
                            List<String> combined = new ArrayList<>(product.getImages());
                            combined.addAll(uploadedUrls);
                            product.setImages(combined);
                            upsertSupabaseProductRow(product, isEditMode, callback);
                        }
                    }
                }

                @Override
                public void onError(String message) {
                    failed.incrementAndGet();
                    if (remaining.decrementAndGet() == 0) {
                        if (uploadedUrls.isEmpty()) {
                            callback.onError(message);
                        } else {
                            List<String> combined = new ArrayList<>(product.getImages());
                            combined.addAll(uploadedUrls);
                            product.setImages(combined);
                            upsertSupabaseProductRow(product, isEditMode, callback);
                        }
                    }
                }
            });
        }
    }

    private void upsertSupabaseProductRow(Product product, boolean isEditMode, ActionCallback callback) {
        try {
            JSONObject payload = SupabaseJsonMapper.productToJson(product, true);
            supabase.restPost("products", payload, true, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    callback.onSuccess(isEditMode
                            ? "Product updated successfully!"
                            : "Product listed successfully!");
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
        } catch (Exception e) {
            callback.onError("Failed to prepare product data");
        }
    }

    public void markAsSold(String productId, ActionCallback callback) {
        if (supabase.isConfigured()) {
            try {
                JSONObject updates = new JSONObject();
                updates.put("availability_status", Constants.AVAILABILITY_SOLD);
                supabase.restPatch("products?product_id=eq." + SupabaseClient.encode(productId), updates,
                        new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                callback.onSuccess("Listing marked as SOLD.");
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Failed to update status");
            }
            return;
        }

        Product p = store.findProductById(productId);
        if (p == null) {
            store.postToMain(() -> callback.onError("Product not found"));
            return;
        }
        p.setAvailabilityStatus(Constants.AVAILABILITY_SOLD);
        store.persist();
        store.postToMain(() -> callback.onSuccess("Listing marked as SOLD."));
    }

    public void deleteProduct(String productId, ActionCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restDelete("products?product_id=eq." + SupabaseClient.encode(productId),
                    new SupabaseClient.SimpleCallback() {
                        @Override
                        public void onSuccess() {
                            callback.onSuccess("Product deleted.");
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        if (store.deleteProduct(productId)) {
            store.postToMain(() -> callback.onSuccess("Product deleted."));
        } else {
            store.postToMain(() -> callback.onError("Product not found."));
        }
    }

    public void toggleFavorite(String userId, String productId, FavoriteStatusCallback callback) {
        if (supabase.isConfigured()) {
            String favId = userId + "_" + productId;
            supabase.restGet("favorites?favorite_id=eq." + SupabaseClient.encode(favId) + "&select=favorite_id",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (rows.length() > 0) {
                                supabase.restDelete("favorites?favorite_id=eq." + SupabaseClient.encode(favId),
                                        new SupabaseClient.SimpleCallback() {
                                            @Override
                                            public void onSuccess() {
                                                store.setFavoriteCached(userId, productId, false);
                                                callback.onResult(false);
                                            }

                                            @Override
                                            public void onError(String message) {
                                                callback.onResult(true);
                                            }
                                        });
                            } else {
                                try {
                                    JSONObject payload = new JSONObject();
                                    payload.put("favorite_id", favId);
                                    payload.put("user_id", userId);
                                    payload.put("product_id", productId);
                                    supabase.restPost("favorites", payload, true, new SupabaseClient.JsonArrayCallback() {
                                        @Override
                                        public void onSuccess(JSONArray r) {
                                            store.setFavoriteCached(userId, productId, true);
                                            callback.onResult(true);
                                        }

                                        @Override
                                        public void onError(String message) {
                                            callback.onResult(false);
                                        }
                                    });
                                } catch (Exception e) {
                                    callback.onResult(false);
                                }
                            }
                        }

                        @Override
                        public void onError(String message) {
                            callback.onResult(false);
                        }
                    });
            return;
        }

        boolean isFav = store.toggleFavorite(userId, productId);
        store.postToMain(() -> callback.onResult(isFav));
    }

    public void checkFavorite(String userId, String productId, FavoriteStatusCallback callback) {
        if (userId == null) {
            store.postToMain(() -> callback.onResult(false));
            return;
        }
        if (supabase.isConfigured()) {
            String favId = userId + "_" + productId;
            supabase.restGet("favorites?favorite_id=eq." + SupabaseClient.encode(favId) + "&select=favorite_id",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            boolean isFav = rows.length() > 0;
                            store.setFavoriteCached(userId, productId, isFav);
                            callback.onResult(isFav);
                        }

                        @Override
                        public void onError(String message) {
                            callback.onResult(store.isFavorite(userId, productId));
                        }
                    });
            return;
        }
        boolean isFav = store.isFavorite(userId, productId);
        store.postToMain(() -> callback.onResult(isFav));
    }

    public void fetchWishlistProducts(String userId, ProductListCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("favorites?user_id=eq." + SupabaseClient.encode(userId) + "&select=product_id,products(*)",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            List<Product> products = new ArrayList<>();
                            for (int i = 0; i < rows.length(); i++) {
                                JSONObject row = rows.optJSONObject(i);
                                if (row == null) continue;
                                JSONObject prodObj = row.optJSONObject("products");
                                if (prodObj != null) {
                                    Product p = SupabaseJsonMapper.jsonToProduct(prodObj);
                                    products.add(p);
                                    store.setFavoriteCached(userId, p.getProductId(), true);
                                }
                            }
                            callback.onLoaded(products, products.size(), false);
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        List<String> ids = store.getFavoriteProductIds(userId);
        List<Product> products = new ArrayList<>();
        for (String pid : ids) {
            Product p = store.findProductById(pid);
            if (p != null) {
                products.add(p);
            }
        }
        store.postToMain(() -> callback.onLoaded(products, products.size(), false));
    }

    public void submitReport(Report report, ActionCallback callback) {
        if (supabase.isConfigured()) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("reporter_id", report.getReporterId());
                payload.put("reported_user_id", report.getReportedUserId() != null ? report.getReportedUserId() : "");
                payload.put("product_id", report.getProductId() != null ? report.getProductId() : "");
                payload.put("product_name", report.getProductName() != null ? report.getProductName() : "");
                payload.put("reason", report.getReason());
                payload.put("status", Constants.REPORT_OPEN);
                supabase.restPost("reports", payload, false, new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        callback.onSuccess("Report submitted to ReuseX Admin team.");
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                });
            } catch (Exception e) {
                callback.onError("Failed to submit report");
            }
            return;
        }

        String id = store.generateId("rep");
        report.setReportId(id);
        report.setStatus(Constants.REPORT_OPEN);
        report.setCreatedAt(Timestamp.now());
        store.addReport(report);
        store.postToMain(() -> callback.onSuccess("Report submitted to ReuseX Admin team."));
    }

    public void fetchSupportTickets(String userId, ReportListCallback callback) {
        if (userId == null || userId.isEmpty()) {
            callback.onLoaded(new ArrayList<>());
            return;
        }
        if (supabase.isConfigured()) {
            String query = "reports?reporter_id=eq." + SupabaseClient.encode(userId)
                    + "&product_id=eq.SUPPORT&order=created_at.desc";
            supabase.restGet(query, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    List<Report> list = new ArrayList<>();
                    for (int i = 0; i < rows.length(); i++) {
                        JSONObject o = rows.optJSONObject(i);
                        if (o != null) list.add(SupabaseJsonMapper.jsonToReport(o));
                    }
                    callback.onLoaded(list);
                }

                @Override
                public void onError(String message) {
                    callback.onLoaded(new ArrayList<>());
                }
            });
            return;
        }

        List<Report> list = new ArrayList<>();
        for (Report r : store.getReportsSnapshot()) {
            if (userId.equals(r.getReporterId()) && "SUPPORT".equals(r.getProductId())) {
                list.add(r);
            }
        }
        store.postToMain(() -> callback.onLoaded(list));
    }
}
