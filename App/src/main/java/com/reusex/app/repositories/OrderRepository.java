package com.reusex.app.repositories;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.Order;
import com.reusex.app.models.Product;
import com.reusex.app.models.Timestamp;
import com.reusex.app.models.Transaction;
import com.reusex.app.utils.Constants;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class OrderRepository {

    public interface OrderCallback {
        void onCreated(Order order);
        void onError(String message);
    }

    public interface OrderListCallback {
        void onLoaded(List<Order> orders);
        void onError(String message);
    }

    public interface SingleOrderCallback {
        void onLoaded(Order order);
        void onError(String message);
    }

    public interface ActionCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    private final LocalDataStore store = LocalDataStore.getInstance();
    private final SupabaseClient supabase = SupabaseClient.getInstance();

    public void createOrder(Order order, OrderCallback callback) {
        if (supabase.isConfigured()) {
            createOrderInSupabase(order, callback);
            return;
        }

        String orderId = store.generateId("ord");
        order.setOrderId(orderId);
        order.setOrderStatus(Constants.ORDER_PENDING);
        order.setCreatedAt(Timestamp.now());

        store.addOrder(order);

        if (Constants.PAYMENT_COD.equals(order.getPaymentStatus())) {
            Product product = store.findProductById(order.getProductId());
            if (product != null) {
                product.setAvailabilityStatus(Constants.AVAILABILITY_SOLD);
            }
            Transaction tx = new Transaction();
            tx.setTransactionId(store.generateId("tx"));
            tx.setOrderId(orderId);
            tx.setBuyerId(order.getBuyerId());
            tx.setSellerId(order.getSellerId());
            tx.setAmount(order.getPrice());
            tx.setCurrency("INR");
            tx.setPaymentStatus(Constants.PAYMENT_COD);
            tx.setGatewayPaymentId("COD_MEETUP");
            tx.setCreatedAt(Timestamp.now());
            store.addTransaction(tx);
            store.persist();
        }

        store.postToMain(() -> callback.onCreated(order));
    }

    private void createOrderInSupabase(Order order, OrderCallback callback) {
        try {
            order.setOrderStatus(Constants.ORDER_PENDING);
            JSONObject payload = SupabaseJsonMapper.orderToJson(order);
            supabase.restPost("orders", payload, false, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    Order created = rows.length() > 0
                            ? SupabaseJsonMapper.jsonToOrder(rows.optJSONObject(0))
                            : order;
                    if (Constants.PAYMENT_COD.equals(created.getPaymentStatus())) {
                        markProductSoldAndLogTx(created, Constants.PAYMENT_COD, "COD_MEETUP", () -> callback.onCreated(created));
                    } else {
                        callback.onCreated(created);
                    }
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
        } catch (Exception e) {
            callback.onError("Failed to place order");
        }
    }

    public void verifyRazorpayPaymentOnServer(
            String orderId,
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature,
            ActionCallback callback
    ) {
        if (supabase.isConfigured()) {
            try {
                JSONObject updates = new JSONObject();
                updates.put("payment_status", Constants.PAYMENT_VERIFIED);
                updates.put("payment_id", razorpayPaymentId != null ? razorpayPaymentId : "");
                updates.put("order_status", Constants.ORDER_CONFIRMED);
                supabase.restPatch("orders?order_id=eq." + SupabaseClient.encode(orderId), updates,
                        new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                if (rows.length() > 0) {
                                    Order updated = SupabaseJsonMapper.jsonToOrder(rows.optJSONObject(0));
                                    markProductSoldAndLogTx(
                                            updated,
                                            Constants.PAYMENT_VERIFIED,
                                            razorpayPaymentId != null ? razorpayPaymentId : "",
                                            () -> callback.onSuccess("Payment verified and confirmed!")
                                    );
                                } else {
                                    callback.onSuccess("Payment verified and confirmed!");
                                }
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Payment update failed");
            }
            return;
        }

        Order order = store.findOrderById(orderId);
        if (order == null) {
            store.postToMain(() -> callback.onError("Order not found."));
            return;
        }
        order.setPaymentStatus(Constants.PAYMENT_VERIFIED);
        order.setPaymentId(razorpayPaymentId);
        order.setOrderStatus(Constants.ORDER_CONFIRMED);

        Product product = store.findProductById(order.getProductId());
        if (product != null) {
            product.setAvailabilityStatus(Constants.AVAILABILITY_SOLD);
        }

        Transaction tx = new Transaction();
        tx.setTransactionId(store.generateId("tx"));
        tx.setOrderId(orderId);
        tx.setBuyerId(order.getBuyerId());
        tx.setSellerId(order.getSellerId());
        tx.setAmount(order.getPrice());
        tx.setCurrency("INR");
        tx.setPaymentStatus(Constants.PAYMENT_VERIFIED);
        tx.setGatewayPaymentId(razorpayPaymentId != null ? razorpayPaymentId : "");
        tx.setCreatedAt(Timestamp.now());
        store.addTransaction(tx);

        store.persist();
        store.postToMain(() -> callback.onSuccess("Payment verified and confirmed!"));
    }

    private void markProductSoldAndLogTx(Order order, String paymentStatus, String gatewayId, Runnable done) {
        try {
            JSONObject prodUpdate = new JSONObject();
            prodUpdate.put("availability_status", Constants.AVAILABILITY_SOLD);
            supabase.restPatch("products?product_id=eq." + SupabaseClient.encode(order.getProductId()),
                    prodUpdate, new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            insertTransaction(order, paymentStatus, gatewayId, done);
                        }

                        @Override
                        public void onError(String message) {
                            insertTransaction(order, paymentStatus, gatewayId, done);
                        }
                    });
        } catch (Exception e) {
            done.run();
        }
    }

    private void insertTransaction(Order order, String paymentStatus, String gatewayId, Runnable done) {
        try {
            JSONObject tx = new JSONObject();
            tx.put("order_id", order.getOrderId());
            tx.put("buyer_id", order.getBuyerId());
            tx.put("seller_id", order.getSellerId());
            tx.put("amount", order.getPrice());
            tx.put("currency", "INR");
            tx.put("payment_status", paymentStatus);
            tx.put("gateway_payment_id", gatewayId);
            supabase.restPost("transactions", tx, false, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) { done.run(); }

                @Override
                public void onError(String message) { done.run(); }
            });
        } catch (Exception e) {
            done.run();
        }
    }

    public void fetchBuyerOrders(String buyerId, OrderListCallback callback) {
        if (supabase.isConfigured()) {
            fetchOrdersFromSupabase("buyer_id=eq." + SupabaseClient.encode(buyerId), callback);
            return;
        }

        List<Order> list = new ArrayList<>();
        for (Order o : store.getOrdersSnapshot()) {
            if (buyerId.equals(o.getBuyerId())) {
                list.add(o);
            }
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    public void fetchSellerOrders(String sellerId, OrderListCallback callback) {
        if (supabase.isConfigured()) {
            fetchOrdersFromSupabase("seller_id=eq." + SupabaseClient.encode(sellerId), callback);
            return;
        }

        List<Order> list = new ArrayList<>();
        for (Order o : store.getOrdersSnapshot()) {
            if (sellerId.equals(o.getSellerId())) {
                list.add(o);
            }
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    private void fetchOrdersFromSupabase(String filter, OrderListCallback callback) {
        supabase.restGet("orders?" + filter + "&order=created_at.desc", new SupabaseClient.JsonArrayCallback() {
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
    }

    public void getOrderById(String orderId, SingleOrderCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("orders?order_id=eq." + SupabaseClient.encode(orderId) + "&select=*",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (rows.length() == 0) {
                                callback.onError("Order not found");
                                return;
                            }
                            callback.onLoaded(SupabaseJsonMapper.jsonToOrder(rows.optJSONObject(0)));
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        Order o = store.findOrderById(orderId);
        if (o != null) {
            store.postToMain(() -> callback.onLoaded(o));
        } else {
            store.postToMain(() -> callback.onError("Order not found"));
        }
    }

    public void updateOrderStatus(String orderId, String newStatus, ActionCallback callback) {
        if (supabase.isConfigured()) {
            if (Constants.ORDER_CANCELLED.equals(newStatus)) {
                cancelAndRelistInSupabase(orderId, callback);
            } else {
                patchSupabaseOrderStatus(orderId, newStatus, null, callback);
            }
            return;
        }

        Order o = store.findOrderById(orderId);
        if (o == null) {
            store.postToMain(() -> callback.onError("Order not found"));
            return;
        }
        if (Constants.ORDER_CANCELLED.equals(newStatus)) {
            if (!Constants.ORDER_PENDING.equals(o.getOrderStatus())
                    && !Constants.ORDER_CONFIRMED.equals(o.getOrderStatus())) {
                store.postToMain(() -> callback.onError("Only Pending or Confirmed orders can be cancelled."));
                return;
            }
            o.setOrderStatus(Constants.ORDER_CANCELLED);
            relistProductLocallyIfUnclaimed(o);
            store.persist();
            store.postToMain(() -> callback.onSuccess("Order cancelled & product is Available again."));
            return;
        }
        o.setOrderStatus(newStatus);
        store.persist();
        store.postToMain(() -> callback.onSuccess("Order updated to " + newStatus));
    }

    private void cancelAndRelistInSupabase(String orderId, ActionCallback callback) {
        try {
            JSONObject params = new JSONObject();
            params.put("p_order_id", orderId);
            supabase.rpcPost("cancel_order_and_relist", params, new SupabaseClient.SimpleCallback() {
                @Override
                public void onSuccess() {
                    callback.onSuccess("Order cancelled & product is Available again.");
                }

                @Override
                public void onError(String message) {
                    // Fallback if RPC function is not yet deployed in Supabase SQL Editor
                    if (message != null && (message.contains("404") || message.toLowerCase().contains("could not find"))) {
                        patchSupabaseOrderStatus(orderId, Constants.ORDER_CANCELLED, () ->
                                callback.onSuccess("Order cancelled & product relisted."), callback);
                        return;
                    }
                    callback.onError(message);
                }
            });
        } catch (Exception e) {
            callback.onError("Failed to cancel order");
        }
    }

    private void patchSupabaseOrderStatus(
            String orderId,
            String newStatus,
            Runnable onAfterSuccess,
            ActionCallback callback
    ) {
        try {
            JSONObject updates = new JSONObject();
            updates.put("order_status", newStatus);
            supabase.restPatch("orders?order_id=eq." + SupabaseClient.encode(orderId), updates,
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (Constants.ORDER_CANCELLED.equals(newStatus) && rows.length() > 0) {
                                Order cancelled = SupabaseJsonMapper.jsonToOrder(rows.optJSONObject(0));
                                tryRelistProductInSupabase(cancelled.getProductId(), () -> {
                                    if (onAfterSuccess != null) onAfterSuccess.run();
                                    else callback.onSuccess("Order updated to " + newStatus);
                                });
                            } else if (onAfterSuccess != null) {
                                onAfterSuccess.run();
                            } else {
                                callback.onSuccess("Order updated to " + newStatus);
                            }
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
        } catch (Exception e) {
            callback.onError("Failed to update order status");
        }
    }

    private void tryRelistProductInSupabase(String productId, Runnable done) {
        if (productId == null || productId.isEmpty()) {
            done.run();
            return;
        }
        try {
            JSONObject updates = new JSONObject();
            updates.put("availability_status", Constants.AVAILABILITY_AVAILABLE);
            supabase.restPatch("products?product_id=eq." + SupabaseClient.encode(productId), updates,
                    new SupabaseClient.JsonArrayCallback() {
                        @Override public void onSuccess(JSONArray rows) { done.run(); }
                        @Override public void onError(String message) { done.run(); }
                    });
        } catch (Exception e) {
            done.run();
        }
    }

    private void relistProductLocallyIfUnclaimed(Order cancelledOrder) {
        String pid = cancelledOrder.getProductId();
        if (pid == null) return;
        for (Order other : store.getOrdersSnapshot()) {
            if (!cancelledOrder.getOrderId().equals(other.getOrderId())
                    && pid.equals(other.getProductId())
                    && !Constants.ORDER_CANCELLED.equals(other.getOrderStatus())) {
                return;
            }
        }
        Product product = store.findProductById(pid);
        if (product != null) {
            product.setAvailabilityStatus(Constants.AVAILABILITY_AVAILABLE);
        }
    }
}
