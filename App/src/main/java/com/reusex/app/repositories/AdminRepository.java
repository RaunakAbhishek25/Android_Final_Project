package com.reusex.app.repositories;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.CategoryItem;
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.models.Order;
import com.reusex.app.models.Product;
import com.reusex.app.models.Report;
import com.reusex.app.models.Timestamp;
import com.reusex.app.models.Transaction;
import com.reusex.app.models.User;
import com.reusex.app.utils.Constants;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Admin operations using Supabase (when configured) or LocalDataStore offline fallback.
 */
public class AdminRepository {

    public static class DashboardStats {
        public int totalUsers;
        public int totalProducts;
        public int approvedProducts;
        public int pendingProducts;
        public int totalOrders;
        public int totalDonations;
        public int totalTransactions;
        public double totalRevenueInr;
    }

    public interface StatsCallback {
        void onLoaded(DashboardStats stats);
        void onError(String message);
    }

    public interface UsersCallback {
        void onLoaded(List<User> users);
        void onError(String message);
    }

    public interface ProductsCallback {
        void onLoaded(List<Product> products);
        void onError(String message);
    }

    public interface OrdersCallback {
        void onLoaded(List<Order> orders);
        void onError(String message);
    }

    public interface DonationsCallback {
        void onLoaded(List<Donation> donations, List<DonationRequest> requests);
        void onError(String message);
    }

    public interface ReportsCallback {
        void onLoaded(List<Report> reports);
        void onError(String message);
    }

    public interface TransactionsCallback {
        void onLoaded(List<Transaction> transactions, double totalSalesInr);
        void onError(String message);
    }

    public interface CategoriesCallback {
        void onLoaded(List<CategoryItem> categories);
        void onError(String message);
    }

    public interface ActionCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    private final LocalDataStore store = LocalDataStore.getInstance();
    private final SupabaseClient supabase = SupabaseClient.getInstance();

    public void loadDashboardStats(StatsCallback callback) {
        if (supabase.isConfigured()) {
            loadStatsFromSupabase(callback);
            return;
        }

        DashboardStats stats = new DashboardStats();
        stats.totalUsers = store.getUsersSnapshot().size();

        List<Product> prods = store.getProductsSnapshot();
        stats.totalProducts = prods.size();
        for (Product p : prods) {
            if (Constants.APPROVAL_APPROVED.equals(p.getApprovalStatus())) stats.approvedProducts++;
            else if (Constants.APPROVAL_PENDING.equals(p.getApprovalStatus())) stats.pendingProducts++;
        }

        stats.totalOrders = store.getOrdersSnapshot().size();
        stats.totalDonations = store.getDonationsSnapshot().size();

        List<Transaction> txs = store.getTransactionsSnapshot();
        stats.totalTransactions = txs.size();
        double sum = 0;
        for (Transaction t : txs) {
            if (Constants.PAYMENT_VERIFIED.equals(t.getPaymentStatus())) {
                sum += t.getAmount();
            }
        }
        stats.totalRevenueInr = sum;
        store.postToMain(() -> callback.onLoaded(stats));
    }

    private void loadStatsFromSupabase(StatsCallback callback) {
        DashboardStats stats = new DashboardStats();
        AtomicInteger remaining = new AtomicInteger(5);
        Runnable done = () -> {
            if (remaining.decrementAndGet() == 0) {
                callback.onLoaded(stats);
            }
        };

        supabase.restGet("users?select=uid", new SupabaseClient.JsonArrayCallback() {
            @Override
            public void onSuccess(JSONArray rows) {
                stats.totalUsers = rows.length();
                done.run();
            }

            @Override
            public void onError(String message) { done.run(); }
        });

        supabase.restGet("products?select=approval_status", new SupabaseClient.JsonArrayCallback() {
            @Override
            public void onSuccess(JSONArray rows) {
                stats.totalProducts = rows.length();
                for (int i = 0; i < rows.length(); i++) {
                    String status = rows.optJSONObject(i).optString("approval_status");
                    if (Constants.APPROVAL_APPROVED.equals(status)) stats.approvedProducts++;
                    else if (Constants.APPROVAL_PENDING.equals(status)) stats.pendingProducts++;
                }
                done.run();
            }

            @Override
            public void onError(String message) { done.run(); }
        });

        supabase.restGet("orders?select=order_id", new SupabaseClient.JsonArrayCallback() {
            @Override
            public void onSuccess(JSONArray rows) {
                stats.totalOrders = rows.length();
                done.run();
            }

            @Override
            public void onError(String message) { done.run(); }
        });

        supabase.restGet("donations?select=donation_id", new SupabaseClient.JsonArrayCallback() {
            @Override
            public void onSuccess(JSONArray rows) {
                stats.totalDonations = rows.length();
                done.run();
            }

            @Override
            public void onError(String message) { done.run(); }
        });

        supabase.restGet("transactions?select=amount,payment_status", new SupabaseClient.JsonArrayCallback() {
            @Override
            public void onSuccess(JSONArray rows) {
                stats.totalTransactions = rows.length();
                double sum = 0;
                for (int i = 0; i < rows.length(); i++) {
                    JSONObject o = rows.optJSONObject(i);
                    if (Constants.PAYMENT_VERIFIED.equals(o.optString("payment_status"))) {
                        sum += o.optDouble("amount", 0);
                    }
                }
                stats.totalRevenueInr = sum;
                done.run();
            }

            @Override
            public void onError(String message) { done.run(); }
        });
    }

    public void fetchAllUsers(UsersCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("users?order=created_at.desc", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    List<User> list = new ArrayList<>();
                    for (int i = 0; i < rows.length(); i++) {
                        list.add(SupabaseJsonMapper.jsonToUser(rows.optJSONObject(i)));
                    }
                    callback.onLoaded(list);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        List<User> list = store.getUsersSnapshot();
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    public void setUserAccountStatus(String uid, String status, ActionCallback callback) {
        if (supabase.isConfigured()) {
            try {
                JSONObject updates = new JSONObject();
                updates.put("account_status", status);
                supabase.restPatch("users?uid=eq." + SupabaseClient.encode(uid), updates,
                        new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                callback.onSuccess("User status updated to " + status);
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Failed to update user");
            }
            return;
        }

        User u = store.findUserByUid(uid);
        if (u == null) {
            store.postToMain(() -> callback.onError("User not found"));
            return;
        }
        u.setAccountStatus(status);
        store.persist();
        store.postToMain(() -> callback.onSuccess("User status updated to " + status));
    }

    public void fetchAllProducts(String approvalFilter, ProductsCallback callback) {
        if (supabase.isConfigured()) {
            StringBuilder q = new StringBuilder("products?order=created_at.desc");
            if (approvalFilter != null && !"ALL".equalsIgnoreCase(approvalFilter)) {
                q.append("&approval_status=eq.").append(SupabaseClient.encode(approvalFilter));
            }
            supabase.restGet(q.toString(), new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    List<Product> list = new ArrayList<>();
                    for (int i = 0; i < rows.length(); i++) {
                        list.add(SupabaseJsonMapper.jsonToProduct(rows.optJSONObject(i)));
                    }
                    callback.onLoaded(list);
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
            if (approvalFilter == null || "ALL".equalsIgnoreCase(approvalFilter)
                    || approvalFilter.equalsIgnoreCase(p.getApprovalStatus())) {
                list.add(p);
            }
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    public void approveProduct(String productId, ActionCallback callback) {
        if (supabase.isConfigured()) {
            try {
                JSONObject updates = new JSONObject();
                updates.put("approval_status", Constants.APPROVAL_APPROVED);
                updates.put("rejection_reason", "");
                supabase.restPatch("products?product_id=eq." + SupabaseClient.encode(productId), updates,
                        new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                callback.onSuccess("Product approved and published!");
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Failed to approve product");
            }
            return;
        }

        Product p = store.findProductById(productId);
        if (p == null) {
            store.postToMain(() -> callback.onError("Product not found"));
            return;
        }
        p.setApprovalStatus(Constants.APPROVAL_APPROVED);
        p.setRejectionReason("");
        store.persist();
        store.postToMain(() -> callback.onSuccess("Product approved and published!"));
    }

    public void setProductFeatured(String productId, boolean featured, ActionCallback callback) {
        String successMsg = featured
                ? "Product added to Featured Products!"
                : "Product removed from Featured Products.";
        if (supabase.isConfigured()) {
            try {
                JSONObject updates = new JSONObject();
                updates.put("featured", featured);
                supabase.restPatch("products?product_id=eq." + SupabaseClient.encode(productId), updates,
                        new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                callback.onSuccess(successMsg);
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Failed to update featured status");
            }
            return;
        }

        Product p = store.findProductById(productId);
        if (p == null) {
            store.postToMain(() -> callback.onError("Product not found"));
            return;
        }
        p.setFeatured(featured);
        store.persist();
        store.postToMain(() -> callback.onSuccess(successMsg));
    }

    public void rejectProduct(String productId, String reason, ActionCallback callback) {
        String cleanReason = reason != null && !reason.isEmpty() ? reason : "Does not meet listing guidelines";
        if (supabase.isConfigured()) {
            try {
                JSONObject updates = new JSONObject();
                updates.put("approval_status", Constants.APPROVAL_REJECTED);
                updates.put("rejection_reason", cleanReason);
                supabase.restPatch("products?product_id=eq." + SupabaseClient.encode(productId), updates,
                        new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                callback.onSuccess("Product rejected.");
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Failed to reject product");
            }
            return;
        }

        Product p = store.findProductById(productId);
        if (p == null) {
            store.postToMain(() -> callback.onError("Product not found"));
            return;
        }
        p.setApprovalStatus(Constants.APPROVAL_REJECTED);
        p.setRejectionReason(cleanReason);
        store.persist();
        store.postToMain(() -> callback.onSuccess("Product rejected."));
    }

    public void deleteProductAsAdmin(String productId, ActionCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restDelete("products?product_id=eq." + SupabaseClient.encode(productId),
                    new SupabaseClient.SimpleCallback() {
                        @Override
                        public void onSuccess() {
                            callback.onSuccess("Product removed.");
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        if (store.deleteProduct(productId)) {
            store.postToMain(() -> callback.onSuccess("Product removed."));
        } else {
            store.postToMain(() -> callback.onError("Product not found."));
        }
    }

    public void fetchAllOrders(OrdersCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("orders?order=created_at.desc", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    List<Order> list = new ArrayList<>();
                    for (int i = 0; i < rows.length(); i++) {
                        list.add(SupabaseJsonMapper.jsonToOrder(rows.optJSONObject(i)));
                    }
                    callback.onLoaded(list);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        List<Order> list = store.getOrdersSnapshot();
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    public void fetchAllDonationsAndRequests(DonationsCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("donations?order=created_at.desc", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray donRows) {
                    List<Donation> donations = new ArrayList<>();
                    for (int i = 0; i < donRows.length(); i++) {
                        donations.add(SupabaseJsonMapper.jsonToDonation(donRows.optJSONObject(i)));
                    }
                    supabase.restGet("donation_requests?order=created_at.desc", new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray reqRows) {
                            List<DonationRequest> requests = new ArrayList<>();
                            for (int i = 0; i < reqRows.length(); i++) {
                                requests.add(SupabaseJsonMapper.jsonToDonationRequest(reqRows.optJSONObject(i)));
                            }
                            callback.onLoaded(donations, requests);
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        List<Donation> donations = store.getDonationsSnapshot();
        donations.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        List<DonationRequest> requests = store.getDonationRequestsSnapshot();
        requests.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(donations, requests));
    }

    public void fetchReports(ReportsCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("reports?order=created_at.desc", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    List<Report> list = new ArrayList<>();
                    for (int i = 0; i < rows.length(); i++) {
                        list.add(SupabaseJsonMapper.jsonToReport(rows.optJSONObject(i)));
                    }
                    callback.onLoaded(list);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        List<Report> list = store.getReportsSnapshot();
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    public void updateReportStatus(String reportId, String status, ActionCallback callback) {
        if (supabase.isConfigured()) {
            try {
                JSONObject updates = new JSONObject();
                updates.put("status", status);
                supabase.restPatch("reports?report_id=eq." + SupabaseClient.encode(reportId), updates,
                        new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                callback.onSuccess("Report marked as " + status);
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Failed to update report");
            }
            return;
        }

        Report r = store.findReportById(reportId);
        if (r == null) {
            store.postToMain(() -> callback.onError("Report not found"));
            return;
        }
        r.setStatus(status);
        store.persist();
        store.postToMain(() -> callback.onSuccess("Report marked as " + status));
    }

    public void fetchTransactions(TransactionsCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("transactions?order=created_at.desc", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    List<Transaction> list = new ArrayList<>();
                    double sum = 0;
                    for (int i = 0; i < rows.length(); i++) {
                        Transaction t = SupabaseJsonMapper.jsonToTransaction(rows.optJSONObject(i));
                        list.add(t);
                        if (Constants.PAYMENT_VERIFIED.equals(t.getPaymentStatus())) {
                            sum += t.getAmount();
                        }
                    }
                    callback.onLoaded(list, sum);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        List<Transaction> list = store.getTransactionsSnapshot();
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        double sum = 0;
        for (Transaction t : list) {
            if (Constants.PAYMENT_VERIFIED.equals(t.getPaymentStatus())) {
                sum += t.getAmount();
            }
        }
        final double totalSales = sum;
        store.postToMain(() -> callback.onLoaded(list, totalSales));
    }

    public void fetchCategories(CategoriesCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("categories?order=name.asc", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    if (rows.length() == 0) {
                        callback.onLoaded(Constants.getDefaultCategories());
                        return;
                    }
                    List<CategoryItem> list = new ArrayList<>();
                    for (int i = 0; i < rows.length(); i++) {
                        list.add(SupabaseJsonMapper.jsonToCategory(rows.optJSONObject(i)));
                    }
                    callback.onLoaded(list);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        List<CategoryItem> list = store.getCategoriesSnapshot();
        if (list.isEmpty()) {
            list = Constants.getDefaultCategories();
        }
        final List<CategoryItem> result = list;
        store.postToMain(() -> callback.onLoaded(result));
    }

    public void addOrToggleCategory(String name, String subtitle, boolean active, ActionCallback callback) {
        String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        if (supabase.isConfigured()) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("category_id", id);
                payload.put("name", name.trim());
                payload.put("subtitle", subtitle != null ? subtitle.trim() : "");
                payload.put("active", active);
                supabase.restPost("categories", payload, true, new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        callback.onSuccess("Category saved");
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                });
            } catch (Exception e) {
                callback.onError("Failed to save category");
            }
            return;
        }

        CategoryItem item = new CategoryItem();
        item.setCategoryId(id);
        item.setName(name.trim());
        item.setSubtitle(subtitle != null ? subtitle.trim() : "");
        item.setActive(active);
        store.upsertCategory(item);
        store.postToMain(() -> callback.onSuccess("Category saved"));
    }
}
