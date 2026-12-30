package com.reusex.app.data;

import com.reusex.app.models.CategoryItem;
import com.reusex.app.models.Chat;
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.models.Message;
import com.reusex.app.models.Order;
import com.reusex.app.models.Product;
import com.reusex.app.models.Report;
import com.reusex.app.models.SellerReview;
import com.reusex.app.models.Timestamp;
import com.reusex.app.models.Transaction;
import com.reusex.app.models.User;
import com.reusex.app.utils.Constants;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Bidirectional JSON mapper between Supabase snake_case PostgreSQL rows and ReuseX POJOs.
 */
public final class SupabaseJsonMapper {

    private SupabaseJsonMapper() {}

    public static Timestamp parseTimestamp(String isoString) {
        if (isoString == null || isoString.trim().isEmpty()) {
            return Timestamp.now();
        }
        String clean = isoString.trim();
        // Normalize fractional seconds and timezone offsets from Postgres timestamptz
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"
        };
        for (String pattern : patterns) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.US);
                sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
                Date d = sdf.parse(clean);
                if (d != null) return new Timestamp(d);
            } catch (Exception ignored) {
            }
        }
        return Timestamp.now();
    }

    public static String formatTimestamp(Timestamp ts) {
        long ms = ts != null ? ts.toMillis() : System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date(ms));
    }

    public static JSONObject userToJson(User u) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("uid", u.getUid());
        o.put("full_name", u.getFullName());
        o.put("email", u.getEmail());
        o.put("mobile", u.getMobile());
        o.put("profile_image", u.getProfileImage() != null ? u.getProfileImage() : "");
        o.put("role", u.getRole() != null ? u.getRole() : Constants.ROLE_USER);
        o.put("account_status", u.getAccountStatus() != null ? u.getAccountStatus() : Constants.STATUS_ACTIVE);
        o.put("city", u.getCity() != null ? u.getCity() : "All India");
        o.put("state", u.getState() != null ? u.getState() : "All India");
        return o;
    }

    public static User jsonToUser(JSONObject o) {
        User u = new User();
        u.setUid(o.optString("uid"));
        u.setFullName(o.optString("full_name"));
        u.setEmail(o.optString("email"));
        u.setMobile(o.optString("mobile"));
        u.setProfileImage(o.optString("profile_image", ""));
        u.setRole(o.optString("role", Constants.ROLE_USER));
        u.setAccountStatus(o.optString("account_status", Constants.STATUS_ACTIVE));
        u.setCity(o.optString("city", "All India"));
        u.setState(o.optString("state", "All India"));
        u.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return u;
    }

    public static JSONObject productToJson(Product p, boolean includeId) throws JSONException {
        JSONObject o = new JSONObject();
        if (includeId && p.getProductId() != null && !p.getProductId().isEmpty()) {
            o.put("product_id", p.getProductId());
        }
        o.put("seller_id", p.getSellerId());
        o.put("seller_name", p.getSellerName() != null ? p.getSellerName() : "");
        o.put("seller_mobile", p.getSellerMobile() != null ? p.getSellerMobile() : "");
        o.put("product_name", p.getProductName());
        o.put("description", p.getDescription() != null ? p.getDescription() : "");
        o.put("category", p.getCategory());
        o.put("price", p.getPrice());
        o.put("condition", p.getCondition() != null ? p.getCondition() : "Good");
        o.put("images", new JSONArray(p.getImages()));
        o.put("location", p.getLocation() != null ? p.getLocation() : "All India");
        o.put("city", p.getCity() != null ? p.getCity() : "All India");
        o.put("state", p.getState() != null ? p.getState() : "All India");
        o.put("contact_info", p.getContactInfo() != null ? p.getContactInfo() : "");
        o.put("approval_status", p.getApprovalStatus() != null ? p.getApprovalStatus() : Constants.APPROVAL_APPROVED);
        o.put("availability_status", p.getAvailabilityStatus() != null ? p.getAvailabilityStatus() : Constants.AVAILABILITY_AVAILABLE);
        o.put("rejection_reason", p.getRejectionReason() != null ? p.getRejectionReason() : "");
        o.put("view_count", p.getViewCount());
        o.put("featured", p.isFeatured());
        return o;
    }

    public static Product jsonToProduct(JSONObject o) {
        Product p = new Product();
        p.setProductId(o.optString("product_id"));
        p.setSellerId(o.optString("seller_id"));
        p.setSellerName(o.optString("seller_name"));
        p.setSellerMobile(o.optString("seller_mobile"));
        p.setProductName(o.optString("product_name"));
        p.setDescription(o.optString("description"));
        p.setCategory(o.optString("category"));
        p.setPrice(o.optDouble("price", 0));
        p.setCondition(o.optString("condition"));
        p.setImages(jsonArrayToStringList(o.optJSONArray("images")));
        p.setLocation(o.optString("location"));
        p.setCity(o.optString("city"));
        p.setState(o.optString("state"));
        p.setContactInfo(o.optString("contact_info"));
        p.setApprovalStatus(o.optString("approval_status", Constants.APPROVAL_APPROVED));
        p.setAvailabilityStatus(o.optString("availability_status", Constants.AVAILABILITY_AVAILABLE));
        p.setRejectionReason(o.optString("rejection_reason", ""));
        p.setViewCount(o.optLong("view_count", 0));
        p.setFeatured(o.optBoolean("featured", false));
        p.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return p;
    }

    public static JSONObject donationToJson(Donation d) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("donor_id", d.getDonorId());
        o.put("donor_name", d.getDonorName() != null ? d.getDonorName() : "");
        o.put("product_name", d.getProductName());
        o.put("description", d.getDescription() != null ? d.getDescription() : "");
        o.put("category", d.getCategory() != null ? d.getCategory() : "Other Products");
        o.put("condition", d.getCondition() != null ? d.getCondition() : "Good");
        o.put("images", new JSONArray(d.getImages()));
        o.put("location", d.getLocation() != null ? d.getLocation() : "All India");
        o.put("city", d.getCity() != null ? d.getCity() : "All India");
        o.put("state", d.getState() != null ? d.getState() : "All India");
        o.put("donation_status", d.getDonationStatus() != null ? d.getDonationStatus() : Constants.DONATION_AVAILABLE);
        return o;
    }

    public static Donation jsonToDonation(JSONObject o) {
        Donation d = new Donation();
        d.setDonationId(o.optString("donation_id"));
        d.setDonorId(o.optString("donor_id"));
        d.setDonorName(o.optString("donor_name"));
        d.setProductName(o.optString("product_name"));
        d.setDescription(o.optString("description"));
        d.setCategory(o.optString("category"));
        d.setCondition(o.optString("condition"));
        d.setImages(jsonArrayToStringList(o.optJSONArray("images")));
        d.setLocation(o.optString("location"));
        d.setCity(o.optString("city"));
        d.setState(o.optString("state"));
        d.setDonationStatus(o.optString("donation_status", Constants.DONATION_AVAILABLE));
        d.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return d;
    }

    public static JSONObject donationRequestToJson(DonationRequest r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("donation_id", r.getDonationId());
        o.put("donation_title", r.getDonationTitle() != null ? r.getDonationTitle() : "");
        o.put("donation_image", r.getDonationImage() != null ? r.getDonationImage() : "");
        o.put("donor_id", r.getDonorId());
        o.put("requester_id", r.getRequesterId());
        o.put("requester_name", r.getRequesterName() != null ? r.getRequesterName() : "");
        o.put("requester_mobile", r.getRequesterMobile() != null ? r.getRequesterMobile() : "");
        o.put("message", r.getMessage() != null ? r.getMessage() : "");
        o.put("request_status", r.getRequestStatus() != null ? r.getRequestStatus() : Constants.REQUEST_PENDING);
        return o;
    }

    public static DonationRequest jsonToDonationRequest(JSONObject o) {
        DonationRequest r = new DonationRequest();
        r.setRequestId(o.optString("request_id"));
        r.setDonationId(o.optString("donation_id"));
        r.setDonationTitle(o.optString("donation_title"));
        r.setDonationImage(o.optString("donation_image", null));
        r.setDonorId(o.optString("donor_id"));
        r.setRequesterId(o.optString("requester_id"));
        r.setRequesterName(o.optString("requester_name"));
        r.setRequesterMobile(o.optString("requester_mobile"));
        r.setMessage(o.optString("message"));
        r.setRequestStatus(o.optString("request_status", Constants.REQUEST_PENDING));
        r.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return r;
    }

    public static JSONObject orderToJson(Order ord) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("buyer_id", ord.getBuyerId());
        o.put("buyer_name", ord.getBuyerName() != null ? ord.getBuyerName() : "");
        o.put("seller_id", ord.getSellerId());
        o.put("seller_name", ord.getSellerName() != null ? ord.getSellerName() : "");
        o.put("product_id", ord.getProductId());
        o.put("product_name", ord.getProductName() != null ? ord.getProductName() : "");
        o.put("product_image", ord.getProductImage() != null ? ord.getProductImage() : "");
        o.put("price", ord.getPrice());
        o.put("order_status", ord.getOrderStatus() != null ? ord.getOrderStatus() : Constants.ORDER_PENDING);
        o.put("payment_status", ord.getPaymentStatus() != null ? ord.getPaymentStatus() : Constants.PAYMENT_COD);
        o.put("payment_method", ord.getPaymentMethod() != null ? ord.getPaymentMethod() : "PAY_ON_DELIVERY");
        o.put("payment_id", ord.getPaymentId() != null ? ord.getPaymentId() : "");
        o.put("shipping_address", ord.getShippingAddress() != null ? ord.getShippingAddress() : "");
        o.put("buyer_mobile", ord.getBuyerMobile() != null ? ord.getBuyerMobile() : "");
        return o;
    }

    public static Order jsonToOrder(JSONObject o) {
        Order ord = new Order();
        ord.setOrderId(o.optString("order_id"));
        ord.setBuyerId(o.optString("buyer_id"));
        ord.setBuyerName(o.optString("buyer_name"));
        ord.setSellerId(o.optString("seller_id"));
        ord.setSellerName(o.optString("seller_name"));
        ord.setProductId(o.optString("product_id"));
        ord.setProductName(o.optString("product_name"));
        ord.setProductImage(o.optString("product_image", null));
        ord.setPrice(o.optDouble("price", 0));
        ord.setOrderStatus(o.optString("order_status", Constants.ORDER_PENDING));
        ord.setPaymentStatus(o.optString("payment_status", Constants.PAYMENT_COD));
        ord.setPaymentMethod(o.optString("payment_method", "PAY_ON_DELIVERY"));
        ord.setPaymentId(o.optString("payment_id", null));
        ord.setShippingAddress(o.optString("shipping_address"));
        ord.setBuyerMobile(o.optString("buyer_mobile"));
        ord.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return ord;
    }

    public static JSONObject chatToJson(Chat c) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("chat_id", c.getChatId());
        o.put("participants", new JSONArray(c.getParticipants()));
        o.put("participant_names", new JSONObject(c.getParticipantNames()));
        o.put("product_id", c.getProductId() != null ? c.getProductId() : "");
        o.put("product_title", c.getProductTitle() != null ? c.getProductTitle() : "");
        o.put("last_message", c.getLastMessage() != null ? c.getLastMessage() : "");
        o.put("last_sender_id", c.getLastSenderId() != null ? c.getLastSenderId() : "");
        JSONObject unread = new JSONObject();
        for (Map.Entry<String, Long> e : c.getUnreadCounts().entrySet()) {
            unread.put(e.getKey(), e.getValue());
        }
        o.put("unread_counts", unread);
        o.put("updated_at", formatTimestamp(c.getUpdatedAt()));
        return o;
    }

    public static Chat jsonToChat(JSONObject o) {
        Chat c = new Chat();
        c.setChatId(o.optString("chat_id"));
        c.setParticipants(jsonArrayToStringList(o.optJSONArray("participants")));
        Map<String, String> names = new HashMap<>();
        JSONObject namesObj = o.optJSONObject("participant_names");
        if (namesObj != null) {
            Iterator<String> keys = namesObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                names.put(k, namesObj.optString(k));
            }
        }
        c.setParticipantNames(names);
        c.setProductId(o.optString("product_id"));
        c.setProductTitle(o.optString("product_title"));
        c.setLastMessage(o.optString("last_message"));
        c.setLastSenderId(o.optString("last_sender_id"));
        Map<String, Long> unread = new HashMap<>();
        JSONObject unreadObj = o.optJSONObject("unread_counts");
        if (unreadObj != null) {
            Iterator<String> keys = unreadObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                unread.put(k, unreadObj.optLong(k, 0L));
            }
        }
        c.setUnreadCounts(unread);
        c.setUpdatedAt(parseTimestamp(o.optString("updated_at", "")));
        return c;
    }

    public static Message jsonToMessage(JSONObject o) {
        Message m = new Message();
        m.setMessageId(o.optString("message_id"));
        m.setSenderId(o.optString("sender_id"));
        m.setMessage(o.optString("message"));
        m.setTimestamp(parseTimestamp(o.optString("timestamp", "")));
        return m;
    }

    public static Report jsonToReport(JSONObject o) {
        Report r = new Report();
        r.setReportId(o.optString("report_id"));
        r.setReporterId(o.optString("reporter_id"));
        r.setReportedUserId(o.optString("reported_user_id"));
        r.setProductId(o.optString("product_id"));
        r.setProductName(o.optString("product_name"));
        r.setReason(o.optString("reason"));
        r.setStatus(o.optString("status", Constants.REPORT_OPEN));
        r.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return r;
    }

    public static Transaction jsonToTransaction(JSONObject o) {
        Transaction t = new Transaction();
        t.setTransactionId(o.optString("transaction_id"));
        t.setOrderId(o.optString("order_id"));
        t.setBuyerId(o.optString("buyer_id"));
        t.setSellerId(o.optString("seller_id"));
        t.setAmount(o.optDouble("amount", 0));
        t.setCurrency(o.optString("currency", "INR"));
        t.setPaymentStatus(o.optString("payment_status"));
        t.setGatewayPaymentId(o.optString("gateway_payment_id"));
        t.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return t;
    }

    public static CategoryItem jsonToCategory(JSONObject o) {
        CategoryItem c = new CategoryItem();
        c.setCategoryId(o.optString("category_id"));
        c.setName(o.optString("name"));
        c.setSubtitle(o.optString("subtitle"));
        c.setActive(o.optBoolean("active", true));
        return c;
    }

    public static JSONObject sellerReviewToJson(SellerReview r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("order_id", r.getOrderId());
        o.put("product_id", r.getProductId());
        o.put("seller_id", r.getSellerId());
        o.put("buyer_id", r.getBuyerId());
        o.put("buyer_name", r.getBuyerName() != null ? r.getBuyerName() : "");
        o.put("rating", r.getRating());
        o.put("comment", r.getComment() != null ? r.getComment() : "");
        return o;
    }

    public static SellerReview jsonToSellerReview(JSONObject o) {
        SellerReview r = new SellerReview();
        r.setReviewId(o.optString("review_id"));
        r.setOrderId(o.optString("order_id"));
        r.setProductId(o.optString("product_id"));
        r.setSellerId(o.optString("seller_id"));
        r.setBuyerId(o.optString("buyer_id"));
        r.setBuyerName(o.optString("buyer_name"));
        r.setRating(o.optInt("rating", 0));
        r.setComment(o.optString("comment"));
        r.setCreatedAt(parseTimestamp(o.optString("created_at", "")));
        return r;
    }

    private static List<String> jsonArrayToStringList(JSONArray arr) {
        List<String> list = new ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, null);
                if (s != null && !s.isEmpty()) list.add(s);
            }
        }
        return list;
    }
}
