package com.reusex.app.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.reusex.app.models.CategoryItem;
import com.reusex.app.models.Chat;
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.models.Favorite;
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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Thread-safe on-device JSON data store replacing Firebase Auth, Firestore, Storage, and Functions.
 * Persists all users, listings, donations, orders, chats, favorites, reports, and categories locally.
 */
public final class LocalDataStore {

    private static final String DB_FILE_NAME = "reusex_db.json";
    private static volatile LocalDataStore instance;

    private final File dbFile;
    private final Handler mainHandler;

    private String currentUid;
    private User cachedRemoteUser;
    private final List<User> users = new ArrayList<>();
    private final Map<String, String> passwordHashes = new HashMap<>();
    private final Set<String> verifiedUids = new HashSet<>();
    private final List<Product> products = new ArrayList<>();
    private final List<Donation> donations = new ArrayList<>();
    private final List<DonationRequest> donationRequests = new ArrayList<>();
    private final List<Order> orders = new ArrayList<>();
    private final List<Favorite> favorites = new ArrayList<>();
    private final List<Chat> chats = new ArrayList<>();
    private final Map<String, List<Message>> messagesByChat = new HashMap<>();
    private final List<Report> reports = new ArrayList<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<CategoryItem> categories = new ArrayList<>();
    private final List<SellerReview> sellerReviews = new ArrayList<>();

    private final List<Runnable> chatListeners = new ArrayList<>();
    private final Map<String, List<Runnable>> messageListeners = new HashMap<>();

    private LocalDataStore(Context context) {
        this.dbFile = context != null ? new File(context.getFilesDir(), DB_FILE_NAME) : null;
        Handler handler = null;
        try {
            Looper mainLooper = Looper.getMainLooper();
            if (mainLooper != null) {
                handler = new Handler(mainLooper);
            }
        } catch (RuntimeException ignored) {
            // Plain JVM unit test environment without Android Looper
        }
        this.mainHandler = handler;
        if (dbFile != null && dbFile.exists()) {
            loadFromDisk();
        }
        if (users.isEmpty()) {
            seedInitialData();
            saveToDisk();
        }
    }

    public static void init(Context context) {
        if (instance == null) {
            synchronized (LocalDataStore.class) {
                if (instance == null) {
                    instance = new LocalDataStore(context.getApplicationContext());
                }
            }
        }
    }

    public static LocalDataStore getInstance() {
        if (instance == null) {
            synchronized (LocalDataStore.class) {
                if (instance == null) {
                    instance = new LocalDataStore(null);
                }
            }
        }
        return instance;
    }

    public void postToMain(Runnable action) {
        if (mainHandler != null) {
            mainHandler.post(action);
        } else {
            action.run();
        }
    }

    public synchronized String generateId(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    // --- Auth & Users ---

    public synchronized String getCurrentUid() {
        if (SupabaseClient.getInstance().isConfigured()) {
            return SupabaseClient.getInstance().getCurrentUid();
        }
        return currentUid;
    }

    public synchronized User getCurrentUser() {
        if (SupabaseClient.getInstance().isConfigured()) {
            String remoteUid = SupabaseClient.getInstance().getCurrentUid();
            if (remoteUid == null) return null;
            if (cachedRemoteUser != null && remoteUid.equals(cachedRemoteUser.getUid())) {
                return cachedRemoteUser;
            }
            return null;
        }
        return currentUid != null ? findUserByUid(currentUid) : null;
    }

    public synchronized void cacheRemoteUser(User user) {
        this.cachedRemoteUser = user;
    }

    public synchronized void setFavoriteCached(String userId, String productId, boolean isFav) {
        if (userId == null || productId == null) return;
        String favId = userId + "_" + productId;
        favorites.removeIf(f -> favId.equals(f.getFavoriteId()));
        if (isFav) {
            Favorite fav = new Favorite();
            fav.setFavoriteId(favId);
            fav.setUserId(userId);
            fav.setProductId(productId);
            fav.setCreatedAt(Timestamp.now());
            favorites.add(fav);
        }
    }

    public synchronized void setCurrentUid(String uid) {
        this.currentUid = uid;
        saveToDisk();
    }

    public synchronized User findUserByUid(String uid) {
        if (uid == null) return null;
        for (User u : users) {
            if (uid.equals(u.getUid())) return u;
        }
        return null;
    }

    public synchronized User findUserByEmail(String email) {
        if (email == null) return null;
        String norm = email.trim().toLowerCase(Locale.ROOT);
        for (User u : users) {
            if (u.getEmail() != null && u.getEmail().trim().toLowerCase(Locale.ROOT).equals(norm)) {
                return u;
            }
        }
        return null;
    }

    public synchronized void addUser(User user, String rawPassword, boolean verified) {
        users.add(0, user);
        passwordHashes.put(user.getUid(), hashPassword(rawPassword));
        if (verified) {
            verifiedUids.add(user.getUid());
        }
        saveToDisk();
    }

    public synchronized boolean verifyPassword(String uid, String rawPassword) {
        String stored = passwordHashes.get(uid);
        return stored != null && stored.equals(hashPassword(rawPassword));
    }

    public synchronized void updatePassword(String uid, String newRawPassword) {
        passwordHashes.put(uid, hashPassword(newRawPassword));
        saveToDisk();
    }

    public synchronized boolean isEmailVerified(String uid) {
        return uid != null && verifiedUids.contains(uid);
    }

    public synchronized void markEmailVerified(String uid) {
        if (uid != null) {
            verifiedUids.add(uid);
            saveToDisk();
        }
    }

    public synchronized List<User> getUsersSnapshot() {
        return new ArrayList<>(users);
    }

    public synchronized void persist() {
        saveToDisk();
    }

    // --- Products ---

    public synchronized List<Product> getProductsSnapshot() {
        return new ArrayList<>(products);
    }

    public synchronized Product findProductById(String productId) {
        if (productId == null) return null;
        for (Product p : products) {
            if (productId.equals(p.getProductId())) return p;
        }
        return null;
    }

    public synchronized void incrementProductView(String productId) {
        Product p = findProductById(productId);
        if (p != null) {
            p.setViewCount(p.getViewCount() + 1);
            saveToDisk();
        }
    }

    public synchronized void upsertProduct(Product product) {
        for (int i = 0; i < products.size(); i++) {
            if (product.getProductId().equals(products.get(i).getProductId())) {
                products.set(i, product);
                saveToDisk();
                return;
            }
        }
        products.add(0, product);
        saveToDisk();
    }

    public synchronized boolean deleteProduct(String productId) {
        Iterator<Product> it = products.iterator();
        while (it.hasNext()) {
            if (productId.equals(it.next().getProductId())) {
                it.remove();
                saveToDisk();
                return true;
            }
        }
        return false;
    }

    // --- Favorites ---

    public synchronized boolean isFavorite(String userId, String productId) {
        String favId = userId + "_" + productId;
        for (Favorite f : favorites) {
            if (favId.equals(f.getFavoriteId())) return true;
        }
        return false;
    }

    public synchronized boolean toggleFavorite(String userId, String productId) {
        String favId = userId + "_" + productId;
        Iterator<Favorite> it = favorites.iterator();
        while (it.hasNext()) {
            if (favId.equals(it.next().getFavoriteId())) {
                it.remove();
                saveToDisk();
                return false;
            }
        }
        Favorite fav = new Favorite();
        fav.setFavoriteId(favId);
        fav.setUserId(userId);
        fav.setProductId(productId);
        fav.setCreatedAt(Timestamp.now());
        favorites.add(fav);
        saveToDisk();
        return true;
    }

    public synchronized List<String> getFavoriteProductIds(String userId) {
        List<String> ids = new ArrayList<>();
        for (Favorite f : favorites) {
            if (userId.equals(f.getUserId())) {
                ids.add(f.getProductId());
            }
        }
        return ids;
    }

    // --- Donations & Requests ---

    public synchronized List<Donation> getDonationsSnapshot() {
        return new ArrayList<>(donations);
    }

    public synchronized Donation findDonationById(String donationId) {
        if (donationId == null) return null;
        for (Donation d : donations) {
            if (donationId.equals(d.getDonationId())) return d;
        }
        return null;
    }

    public synchronized void addDonation(Donation donation) {
        donations.add(0, donation);
        saveToDisk();
    }

    public synchronized List<DonationRequest> getDonationRequestsSnapshot() {
        return new ArrayList<>(donationRequests);
    }

    public synchronized DonationRequest findDonationRequestById(String requestId) {
        for (DonationRequest r : donationRequests) {
            if (requestId.equals(r.getRequestId())) return r;
        }
        return null;
    }

    public synchronized void addDonationRequest(DonationRequest request) {
        donationRequests.add(0, request);
        saveToDisk();
    }

    // --- Orders & Transactions ---

    public synchronized List<Order> getOrdersSnapshot() {
        return new ArrayList<>(orders);
    }

    public synchronized Order findOrderById(String orderId) {
        if (orderId == null) return null;
        for (Order o : orders) {
            if (orderId.equals(o.getOrderId())) return o;
        }
        return null;
    }

    public synchronized void addOrder(Order order) {
        orders.add(0, order);
        saveToDisk();
    }

    public synchronized List<Transaction> getTransactionsSnapshot() {
        return new ArrayList<>(transactions);
    }

    public synchronized void addTransaction(Transaction tx) {
        transactions.add(0, tx);
        saveToDisk();
    }

    // --- Reports ---

    public synchronized List<Report> getReportsSnapshot() {
        return new ArrayList<>(reports);
    }

    public synchronized Report findReportById(String reportId) {
        for (Report r : reports) {
            if (reportId.equals(r.getReportId())) return r;
        }
        return null;
    }

    public synchronized void addReport(Report report) {
        reports.add(0, report);
        saveToDisk();
    }

    // --- Categories ---

    public synchronized List<CategoryItem> getCategoriesSnapshot() {
        return new ArrayList<>(categories);
    }

    public synchronized void upsertCategory(CategoryItem item) {
        for (int i = 0; i < categories.size(); i++) {
            CategoryItem existing = categories.get(i);
            if (item.getCategoryId() != null && item.getCategoryId().equals(existing.getCategoryId())) {
                existing.setName(item.getName());
                existing.setSubtitle(item.getSubtitle());
                existing.setActive(item.isActive());
                saveToDisk();
                return;
            }
        }
        categories.add(item);
        saveToDisk();
    }

    // --- Chats & Messages ---

    public synchronized Chat findChatById(String chatId) {
        for (Chat c : chats) {
            if (chatId.equals(c.getChatId())) return c;
        }
        return null;
    }

    public synchronized List<Chat> getChatsForUser(String uid) {
        List<Chat> result = new ArrayList<>();
        for (Chat c : chats) {
            if (c.getParticipants().contains(uid)) {
                result.add(c);
            }
        }
        result.sort((a, b) -> {
            if (a.getUpdatedAt() == null && b.getUpdatedAt() == null) return 0;
            if (a.getUpdatedAt() == null) return 1;
            if (b.getUpdatedAt() == null) return -1;
            return b.getUpdatedAt().compareTo(a.getUpdatedAt());
        });
        return result;
    }

    public synchronized void addChat(Chat chat) {
        chats.add(0, chat);
        saveToDisk();
        notifyChatListListeners();
    }

    public synchronized List<Message> getMessages(String chatId) {
        List<Message> list = messagesByChat.get(chatId);
        return list != null ? new ArrayList<>(list) : new ArrayList<>();
    }

    public synchronized void addMessage(String chatId, Message msg, String recipientId) {
        List<Message> list = messagesByChat.computeIfAbsent(chatId, k -> new ArrayList<>());
        list.add(msg);
        Chat chat = findChatById(chatId);
        if (chat != null) {
            chat.setLastMessage(msg.getMessage());
            chat.setLastSenderId(msg.getSenderId());
            chat.setUpdatedAt(msg.getTimestamp());
            Map<String, Long> unread = chat.getUnreadCounts();
            unread.put(msg.getSenderId(), 0L);
            if (recipientId != null && !recipientId.isEmpty()) {
                Long prev = unread.get(recipientId);
                unread.put(recipientId, (prev != null ? prev : 0L) + 1L);
            }
            chat.setUnreadCounts(unread);
        }
        saveToDisk();
        notifyMessageListeners(chatId);
        notifyChatListListeners();
    }

    public synchronized void markChatAsRead(String chatId, String myUid) {
        Chat chat = findChatById(chatId);
        if (chat != null) {
            Map<String, Long> unread = chat.getUnreadCounts();
            unread.put(myUid, 0L);
            chat.setUnreadCounts(unread);
            saveToDisk();
            notifyChatListListeners();
        }
    }

    public synchronized LocalListenerRegistration registerChatListListener(Runnable listener) {
        chatListeners.add(listener);
        postToMain(listener);
        return () -> {
            synchronized (LocalDataStore.this) {
                chatListeners.remove(listener);
            }
        };
    }

    public synchronized LocalListenerRegistration registerMessageListener(String chatId, Runnable listener) {
        List<Runnable> list = messageListeners.computeIfAbsent(chatId, k -> new ArrayList<>());
        list.add(listener);
        postToMain(listener);
        return () -> {
            synchronized (LocalDataStore.this) {
                List<Runnable> current = messageListeners.get(chatId);
                if (current != null) current.remove(listener);
            }
        };
    }

    private void notifyChatListListeners() {
        List<Runnable> snapshot = new ArrayList<>(chatListeners);
        postToMain(() -> {
            for (Runnable r : snapshot) r.run();
        });
    }

    private void notifyMessageListeners(String chatId) {
        List<Runnable> list = messageListeners.get(chatId);
        if (list == null) return;
        List<Runnable> snapshot = new ArrayList<>(list);
        postToMain(() -> {
            for (Runnable r : snapshot) r.run();
        });
    }

    public synchronized List<SellerReview> getReviewsForSeller(String sellerId) {
        List<SellerReview> out = new ArrayList<>();
        for (SellerReview r : sellerReviews) {
            if (sellerId != null && sellerId.equals(r.getSellerId())) {
                out.add(r);
            }
        }
        return out;
    }

    public synchronized SellerReview findReviewByOrderId(String orderId) {
        for (SellerReview r : sellerReviews) {
            if (orderId != null && orderId.equals(r.getOrderId())) {
                return r;
            }
        }
        return null;
    }

    public synchronized void addSellerReview(SellerReview review) {
        sellerReviews.add(0, review);
        saveToDisk();
    }

    // --- Seeding ---

    private void seedInitialData() {
        long now = System.currentTimeMillis();

        // Admin user
        User admin = new User();
        admin.setUid("admin_1");
        admin.setFullName("ReuseX Admin");
        admin.setEmail("admin@reusex.com");
        admin.setMobile("9876543210");
        admin.setRole(Constants.ROLE_ADMIN);
        admin.setAccountStatus(Constants.STATUS_ACTIVE);
        admin.setCity("Mumbai");
        admin.setState("Maharashtra");
        admin.setCreatedAt(new Timestamp(now - 86400_000L * 30));
        users.add(admin);
        passwordHashes.put(admin.getUid(), hashPassword("Admin@123"));
        verifiedUids.add(admin.getUid());

        // Demo Users
        User aarav = new User();
        aarav.setUid("user_aarav");
        aarav.setFullName("Aarav Sharma");
        aarav.setEmail("aarav@reusex.in");
        aarav.setMobile("9820112233");
        aarav.setRole(Constants.ROLE_USER);
        aarav.setAccountStatus(Constants.STATUS_ACTIVE);
        aarav.setCity("Mumbai");
        aarav.setState("Maharashtra");
        aarav.setCreatedAt(new Timestamp(now - 86400_000L * 14));
        users.add(aarav);
        passwordHashes.put(aarav.getUid(), hashPassword("User@123"));
        verifiedUids.add(aarav.getUid());

        User priya = new User();
        priya.setUid("user_priya");
        priya.setFullName("Priya Patel");
        priya.setEmail("priya@reusex.in");
        priya.setMobile("9898445566");
        priya.setRole(Constants.ROLE_USER);
        priya.setAccountStatus(Constants.STATUS_ACTIVE);
        priya.setCity("Ahmedabad");
        priya.setState("Gujarat");
        priya.setCreatedAt(new Timestamp(now - 86400_000L * 10));
        users.add(priya);
        passwordHashes.put(priya.getUid(), hashPassword("User@123"));
        verifiedUids.add(priya.getUid());

        // Sample Products
        products.add(makeProduct("prod_1", aarav, "Apple MacBook Air M1 (256GB)",
                "8GB RAM, 256GB SSD, Space Grey. Battery health 92%, includes original 30W charger and box.",
                "Laptops", 48500, "Like New", "Mumbai, Maharashtra", "Mumbai", "Maharashtra",
                Constants.APPROVAL_APPROVED, true, 145, now - 3600_000L * 5));

        products.add(makeProduct("prod_2", priya, "OnePlus 11R 5G (128GB)",
                "Galactic Silver, 8GB/128GB. Tempered glass applied since day one, 100W SuperVOOC charger included.",
                "Smartphones", 24500, "Like New", "Bengaluru, Karnataka", "Bengaluru", "Karnataka",
                Constants.APPROVAL_APPROVED, true, 118, now - 3600_000L * 12));

        products.add(makeProduct("prod_3", aarav, "Wooden Study Desk & Ergonomic Chair",
                "Solid sheesham wood desk (4ft x 2ft) with mesh office chair. Ideal for students and WFH.",
                "Furniture", 4200, "Good", "Pune, Maharashtra", "Pune", "Maharashtra",
                Constants.APPROVAL_APPROVED, false, 64, now - 86400_000L));

        products.add(makeProduct("prod_4", priya, "GATE & DSA Engineering Textbooks",
                "Set of 6 clean CS/IT reference books including Cormen CLRS, Operating Systems, and DBMS.",
                "Books", 650, "Good", "Ahmedabad, Gujarat", "Ahmedabad", "Gujarat",
                Constants.APPROVAL_APPROVED, true, 89, now - 86400_000L * 2));

        products.add(makeProduct("prod_5", aarav, "Sony WH-1000XM4 Headphones",
                "Active noise cancelling wireless headphones with carry case and airline adapter. Gently used.",
                "Electronics", 12500, "Like New", "New Delhi, Delhi", "New Delhi", "Delhi",
                Constants.APPROVAL_APPROVED, false, 132, now - 86400_000L * 3));

        products.add(makeProduct("prod_6", priya, "Hero Sprint 26T Mountain Bicycle",
                "21-speed Shimano gears, front disc brake, recently serviced. Ready to ride.",
                "Sports Equipment", 5800, "Good", "Jaipur, Rajasthan", "Jaipur", "Rajasthan",
                Constants.APPROVAL_APPROVED, false, 53, now - 86400_000L * 4));

        products.add(makeProduct("prod_7", aarav, "Philips Air Fryer HD9200",
                "4.1L Rapid Air technology, used twice. Pending admin approval.",
                "Home Appliances", 3900, "Brand New", "Mumbai, Maharashtra", "Mumbai", "Maharashtra",
                Constants.APPROVAL_PENDING, false, 0, now - 1800_000L));

        // Sample Donations
        donations.add(makeDonation("don_1", priya, "B.Tech CSE Semester Books (8 Books)",
                "Clean engineering textbooks with handwritten notes. Free for any student who needs them.",
                "Books", "Good", "Ahmedabad, Gujarat", "Ahmedabad", "Gujarat", now - 3600_000L * 8));

        donations.add(makeDonation("don_2", aarav, "Kids Winter Jackets (Age 8–10)",
                "Two warm fleece-lined jackets, freshly washed and in great condition.",
                "Clothing", "Like New", "Mumbai, Maharashtra", "Mumbai", "Maharashtra", now - 86400_000L * 2));

        donations.add(makeDonation("don_3", aarav, "LED Study Desk Lamp",
                "USB rechargeable flexible gooseneck LED lamp with 3 brightness modes.",
                "Electronics", "Good", "Pune, Maharashtra", "Pune", "Maharashtra", now - 86400_000L * 3));

        // Sample Order & Transaction
        Order order = new Order();
        order.setOrderId("ord_sample_1");
        order.setBuyerId(aarav.getUid());
        order.setBuyerName(aarav.getFullName());
        order.setBuyerMobile(aarav.getMobile());
        order.setSellerId(priya.getUid());
        order.setSellerName(priya.getFullName());
        order.setProductId("prod_4");
        order.setProductName("GATE & DSA Engineering Textbooks");
        order.setPrice(650);
        order.setOrderStatus(Constants.ORDER_DELIVERED);
        order.setPaymentStatus(Constants.PAYMENT_COD);
        order.setPaymentMethod("PAY_ON_DELIVERY");
        order.setShippingAddress("Andheri West, Mumbai, Maharashtra");
        order.setCreatedAt(new Timestamp(now - 86400_000L));
        orders.add(order);

        Transaction tx = new Transaction();
        tx.setTransactionId("tx_sample_1");
        tx.setOrderId(order.getOrderId());
        tx.setBuyerId(aarav.getUid());
        tx.setSellerId(priya.getUid());
        tx.setAmount(650);
        tx.setCurrency("INR");
        tx.setPaymentStatus(Constants.PAYMENT_VERIFIED);
        tx.setGatewayPaymentId("LOCAL_MEETUP_001");
        tx.setCreatedAt(new Timestamp(now - 86400_000L));
        transactions.add(tx);

        // Categories
        for (CategoryItem c : Constants.getDefaultCategories()) {
            c.setCategoryId(c.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"));
            categories.add(c);
        }
    }

    private Product makeProduct(String id, User seller, String name, String desc, String category,
                                double price, String condition, String loc, String city, String state,
                                String approval, boolean featured, long views, long createdAtMs) {
        Product p = new Product();
        p.setProductId(id);
        p.setSellerId(seller.getUid());
        p.setSellerName(seller.getFullName());
        p.setSellerMobile(seller.getMobile());
        p.setProductName(name);
        p.setDescription(desc);
        p.setCategory(category);
        p.setPrice(price);
        p.setCondition(condition);
        p.setLocation(loc);
        p.setCity(city);
        p.setState(state);
        p.setContactInfo(seller.getMobile());
        p.setApprovalStatus(approval);
        p.setAvailabilityStatus(Constants.AVAILABILITY_AVAILABLE);
        p.setFeatured(featured);
        p.setViewCount(views);
        p.setCreatedAt(new Timestamp(createdAtMs));
        return p;
    }

    private Donation makeDonation(String id, User donor, String name, String desc, String category,
                                  String condition, String loc, String city, String state, long createdAtMs) {
        Donation d = new Donation();
        d.setDonationId(id);
        d.setDonorId(donor.getUid());
        d.setDonorName(donor.getFullName());
        d.setProductName(name);
        d.setDescription(desc);
        d.setCategory(category);
        d.setCondition(condition);
        d.setLocation(loc);
        d.setCity(city);
        d.setState(state);
        d.setDonationStatus(Constants.DONATION_AVAILABLE);
        d.setCreatedAt(new Timestamp(createdAtMs));
        return d;
    }

    private static String hashPassword(String raw) {
        if (raw == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return raw;
        }
    }

    // --- JSON Persistence ---

    private void saveToDisk() {
        if (dbFile == null) return;
        try {
            JSONObject root = new JSONObject();
            root.put("currentUid", currentUid != null ? currentUid : JSONObject.NULL);

            JSONArray usersArr = new JSONArray();
            for (User u : users) usersArr.put(userToJson(u));
            root.put("users", usersArr);

            JSONObject passObj = new JSONObject();
            for (Map.Entry<String, String> e : passwordHashes.entrySet()) {
                passObj.put(e.getKey(), e.getValue());
            }
            root.put("passwordHashes", passObj);

            JSONArray verArr = new JSONArray();
            for (String uid : verifiedUids) verArr.put(uid);
            root.put("verifiedUids", verArr);

            JSONArray prodArr = new JSONArray();
            for (Product p : products) prodArr.put(productToJson(p));
            root.put("products", prodArr);

            JSONArray donArr = new JSONArray();
            for (Donation d : donations) donArr.put(donationToJson(d));
            root.put("donations", donArr);

            JSONArray reqArr = new JSONArray();
            for (DonationRequest r : donationRequests) reqArr.put(donationReqToJson(r));
            root.put("donationRequests", reqArr);

            JSONArray ordArr = new JSONArray();
            for (Order o : orders) ordArr.put(orderToJson(o));
            root.put("orders", ordArr);

            JSONArray favArr = new JSONArray();
            for (Favorite f : favorites) favArr.put(favoriteToJson(f));
            root.put("favorites", favArr);

            JSONArray chatArr = new JSONArray();
            for (Chat c : chats) chatArr.put(chatToJson(c));
            root.put("chats", chatArr);

            JSONObject msgMapObj = new JSONObject();
            for (Map.Entry<String, List<Message>> e : messagesByChat.entrySet()) {
                JSONArray mArr = new JSONArray();
                for (Message m : e.getValue()) mArr.put(messageToJson(m));
                msgMapObj.put(e.getKey(), mArr);
            }
            root.put("messagesByChat", msgMapObj);

            JSONArray repArr = new JSONArray();
            for (Report r : reports) repArr.put(reportToJson(r));
            root.put("reports", repArr);

            JSONArray txArr = new JSONArray();
            for (Transaction t : transactions) txArr.put(transactionToJson(t));
            root.put("transactions", txArr);

            JSONArray catArr = new JSONArray();
            for (CategoryItem c : categories) catArr.put(categoryToJson(c));
            root.put("categories", catArr);

            JSONArray revArr = new JSONArray();
            for (SellerReview sr : sellerReviews) revArr.put(sellerReviewToJson(sr));
            root.put("sellerReviews", revArr);

            try (FileOutputStream fos = new FileOutputStream(dbFile)) {
                fos.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
        }
    }

    private void loadFromDisk() {
        try (FileInputStream fis = new FileInputStream(dbFile);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) {
                baos.write(buf, 0, n);
            }
            JSONObject root = new JSONObject(baos.toString(StandardCharsets.UTF_8.name()));
            currentUid = root.isNull("currentUid") ? null : root.optString("currentUid", null);

            users.clear();
            JSONArray usersArr = root.optJSONArray("users");
            if (usersArr != null) {
                for (int i = 0; i < usersArr.length(); i++) {
                    users.add(jsonToUser(usersArr.getJSONObject(i)));
                }
            }

            passwordHashes.clear();
            JSONObject passObj = root.optJSONObject("passwordHashes");
            if (passObj != null) {
                Iterator<String> keys = passObj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    passwordHashes.put(k, passObj.optString(k));
                }
            }

            verifiedUids.clear();
            JSONArray verArr = root.optJSONArray("verifiedUids");
            if (verArr != null) {
                for (int i = 0; i < verArr.length(); i++) {
                    verifiedUids.add(verArr.getString(i));
                }
            }

            products.clear();
            JSONArray prodArr = root.optJSONArray("products");
            if (prodArr != null) {
                for (int i = 0; i < prodArr.length(); i++) {
                    products.add(jsonToProduct(prodArr.getJSONObject(i)));
                }
            }

            donations.clear();
            JSONArray donArr = root.optJSONArray("donations");
            if (donArr != null) {
                for (int i = 0; i < donArr.length(); i++) {
                    donations.add(jsonToDonation(donArr.getJSONObject(i)));
                }
            }

            donationRequests.clear();
            JSONArray reqArr = root.optJSONArray("donationRequests");
            if (reqArr != null) {
                for (int i = 0; i < reqArr.length(); i++) {
                    donationRequests.add(jsonToDonationReq(reqArr.getJSONObject(i)));
                }
            }

            orders.clear();
            JSONArray ordArr = root.optJSONArray("orders");
            if (ordArr != null) {
                for (int i = 0; i < ordArr.length(); i++) {
                    orders.add(jsonToOrder(ordArr.getJSONObject(i)));
                }
            }

            favorites.clear();
            JSONArray favArr = root.optJSONArray("favorites");
            if (favArr != null) {
                for (int i = 0; i < favArr.length(); i++) {
                    favorites.add(jsonToFavorite(favArr.getJSONObject(i)));
                }
            }

            chats.clear();
            JSONArray chatArr = root.optJSONArray("chats");
            if (chatArr != null) {
                for (int i = 0; i < chatArr.length(); i++) {
                    chats.add(jsonToChat(chatArr.getJSONObject(i)));
                }
            }

            messagesByChat.clear();
            JSONObject msgMapObj = root.optJSONObject("messagesByChat");
            if (msgMapObj != null) {
                Iterator<String> keys = msgMapObj.keys();
                while (keys.hasNext()) {
                    String chatId = keys.next();
                    JSONArray mArr = msgMapObj.getJSONArray(chatId);
                    List<Message> list = new ArrayList<>();
                    for (int i = 0; i < mArr.length(); i++) {
                        list.add(jsonToMessage(mArr.getJSONObject(i)));
                    }
                    messagesByChat.put(chatId, list);
                }
            }

            reports.clear();
            JSONArray repArr = root.optJSONArray("reports");
            if (repArr != null) {
                for (int i = 0; i < repArr.length(); i++) {
                    reports.add(jsonToReport(repArr.getJSONObject(i)));
                }
            }

            transactions.clear();
            JSONArray txArr = root.optJSONArray("transactions");
            if (txArr != null) {
                for (int i = 0; i < txArr.length(); i++) {
                    transactions.add(jsonToTransaction(txArr.getJSONObject(i)));
                }
            }

            categories.clear();
            JSONArray catArr = root.optJSONArray("categories");
            if (catArr != null) {
                for (int i = 0; i < catArr.length(); i++) {
                    categories.add(jsonToCategory(catArr.getJSONObject(i)));
                }
            }

            sellerReviews.clear();
            JSONArray revArr = root.optJSONArray("sellerReviews");
            if (revArr != null) {
                for (int i = 0; i < revArr.length(); i++) {
                    sellerReviews.add(jsonToSellerReview(revArr.getJSONObject(i)));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static JSONObject userToJson(User u) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("uid", u.getUid());
        o.put("fullName", u.getFullName());
        o.put("email", u.getEmail());
        o.put("mobile", u.getMobile());
        o.put("profileImage", u.getProfileImage());
        o.put("role", u.getRole());
        o.put("accountStatus", u.getAccountStatus());
        o.put("city", u.getCity());
        o.put("state", u.getState());
        o.put("createdAt", u.getCreatedAt() != null ? u.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static User jsonToUser(JSONObject o) {
        User u = new User();
        u.setUid(o.optString("uid"));
        u.setFullName(o.optString("fullName"));
        u.setEmail(o.optString("email"));
        u.setMobile(o.optString("mobile"));
        u.setProfileImage(o.optString("profileImage", ""));
        u.setRole(o.optString("role", Constants.ROLE_USER));
        u.setAccountStatus(o.optString("accountStatus", Constants.STATUS_ACTIVE));
        u.setCity(o.optString("city", "All India"));
        u.setState(o.optString("state", "All India"));
        u.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return u;
    }

    private static JSONObject productToJson(Product p) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("productId", p.getProductId());
        o.put("sellerId", p.getSellerId());
        o.put("sellerName", p.getSellerName());
        o.put("sellerMobile", p.getSellerMobile());
        o.put("productName", p.getProductName());
        o.put("description", p.getDescription());
        o.put("category", p.getCategory());
        o.put("price", p.getPrice());
        o.put("condition", p.getCondition());
        o.put("images", new JSONArray(p.getImages()));
        o.put("location", p.getLocation());
        o.put("city", p.getCity());
        o.put("state", p.getState());
        o.put("contactInfo", p.getContactInfo());
        o.put("approvalStatus", p.getApprovalStatus());
        o.put("availabilityStatus", p.getAvailabilityStatus());
        o.put("rejectionReason", p.getRejectionReason());
        o.put("viewCount", p.getViewCount());
        o.put("featured", p.isFeatured());
        o.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Product jsonToProduct(JSONObject o) {
        Product p = new Product();
        p.setProductId(o.optString("productId"));
        p.setSellerId(o.optString("sellerId"));
        p.setSellerName(o.optString("sellerName"));
        p.setSellerMobile(o.optString("sellerMobile"));
        p.setProductName(o.optString("productName"));
        p.setDescription(o.optString("description"));
        p.setCategory(o.optString("category"));
        p.setPrice(o.optDouble("price", 0));
        p.setCondition(o.optString("condition"));
        p.setImages(jsonArrayToStringList(o.optJSONArray("images")));
        p.setLocation(o.optString("location"));
        p.setCity(o.optString("city"));
        p.setState(o.optString("state"));
        p.setContactInfo(o.optString("contactInfo"));
        p.setApprovalStatus(o.optString("approvalStatus"));
        p.setAvailabilityStatus(o.optString("availabilityStatus"));
        p.setRejectionReason(o.optString("rejectionReason", ""));
        p.setViewCount(o.optLong("viewCount", 0));
        p.setFeatured(o.optBoolean("featured", false));
        p.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return p;
    }

    private static JSONObject donationToJson(Donation d) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("donationId", d.getDonationId());
        o.put("donorId", d.getDonorId());
        o.put("donorName", d.getDonorName());
        o.put("productName", d.getProductName());
        o.put("description", d.getDescription());
        o.put("category", d.getCategory());
        o.put("condition", d.getCondition());
        o.put("images", new JSONArray(d.getImages()));
        o.put("location", d.getLocation());
        o.put("city", d.getCity());
        o.put("state", d.getState());
        o.put("donationStatus", d.getDonationStatus());
        o.put("createdAt", d.getCreatedAt() != null ? d.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Donation jsonToDonation(JSONObject o) {
        Donation d = new Donation();
        d.setDonationId(o.optString("donationId"));
        d.setDonorId(o.optString("donorId"));
        d.setDonorName(o.optString("donorName"));
        d.setProductName(o.optString("productName"));
        d.setDescription(o.optString("description"));
        d.setCategory(o.optString("category"));
        d.setCondition(o.optString("condition"));
        d.setImages(jsonArrayToStringList(o.optJSONArray("images")));
        d.setLocation(o.optString("location"));
        d.setCity(o.optString("city"));
        d.setState(o.optString("state"));
        d.setDonationStatus(o.optString("donationStatus"));
        d.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return d;
    }

    private static JSONObject donationReqToJson(DonationRequest r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("requestId", r.getRequestId());
        o.put("donationId", r.getDonationId());
        o.put("donationTitle", r.getDonationTitle());
        o.put("donationImage", r.getDonationImage());
        o.put("donorId", r.getDonorId());
        o.put("requesterId", r.getRequesterId());
        o.put("requesterName", r.getRequesterName());
        o.put("requesterMobile", r.getRequesterMobile());
        o.put("message", r.getMessage());
        o.put("requestStatus", r.getRequestStatus());
        o.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static DonationRequest jsonToDonationReq(JSONObject o) {
        DonationRequest r = new DonationRequest();
        r.setRequestId(o.optString("requestId"));
        r.setDonationId(o.optString("donationId"));
        r.setDonationTitle(o.optString("donationTitle"));
        r.setDonationImage(o.optString("donationImage", null));
        r.setDonorId(o.optString("donorId"));
        r.setRequesterId(o.optString("requesterId"));
        r.setRequesterName(o.optString("requesterName"));
        r.setRequesterMobile(o.optString("requesterMobile"));
        r.setMessage(o.optString("message"));
        r.setRequestStatus(o.optString("requestStatus"));
        r.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return r;
    }

    private static JSONObject orderToJson(Order ord) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("orderId", ord.getOrderId());
        o.put("buyerId", ord.getBuyerId());
        o.put("buyerName", ord.getBuyerName());
        o.put("sellerId", ord.getSellerId());
        o.put("sellerName", ord.getSellerName());
        o.put("productId", ord.getProductId());
        o.put("productName", ord.getProductName());
        o.put("productImage", ord.getProductImage());
        o.put("price", ord.getPrice());
        o.put("orderStatus", ord.getOrderStatus());
        o.put("paymentStatus", ord.getPaymentStatus());
        o.put("paymentMethod", ord.getPaymentMethod());
        o.put("paymentId", ord.getPaymentId());
        o.put("shippingAddress", ord.getShippingAddress());
        o.put("buyerMobile", ord.getBuyerMobile());
        o.put("createdAt", ord.getCreatedAt() != null ? ord.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Order jsonToOrder(JSONObject o) {
        Order ord = new Order();
        ord.setOrderId(o.optString("orderId"));
        ord.setBuyerId(o.optString("buyerId"));
        ord.setBuyerName(o.optString("buyerName"));
        ord.setSellerId(o.optString("sellerId"));
        ord.setSellerName(o.optString("sellerName"));
        ord.setProductId(o.optString("productId"));
        ord.setProductName(o.optString("productName"));
        ord.setProductImage(o.optString("productImage", null));
        ord.setPrice(o.optDouble("price", 0));
        ord.setOrderStatus(o.optString("orderStatus"));
        ord.setPaymentStatus(o.optString("paymentStatus"));
        ord.setPaymentMethod(o.optString("paymentMethod"));
        ord.setPaymentId(o.optString("paymentId", null));
        ord.setShippingAddress(o.optString("shippingAddress"));
        ord.setBuyerMobile(o.optString("buyerMobile"));
        ord.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return ord;
    }

    private static JSONObject favoriteToJson(Favorite f) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("favoriteId", f.getFavoriteId());
        o.put("userId", f.getUserId());
        o.put("productId", f.getProductId());
        o.put("createdAt", f.getCreatedAt() != null ? f.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Favorite jsonToFavorite(JSONObject o) {
        Favorite f = new Favorite();
        f.setFavoriteId(o.optString("favoriteId"));
        f.setUserId(o.optString("userId"));
        f.setProductId(o.optString("productId"));
        f.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return f;
    }

    private static JSONObject chatToJson(Chat c) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("chatId", c.getChatId());
        o.put("participants", new JSONArray(c.getParticipants()));
        JSONObject names = new JSONObject();
        for (Map.Entry<String, String> e : c.getParticipantNames().entrySet()) {
            names.put(e.getKey(), e.getValue());
        }
        o.put("participantNames", names);
        o.put("productId", c.getProductId());
        o.put("productTitle", c.getProductTitle());
        o.put("lastMessage", c.getLastMessage());
        o.put("lastSenderId", c.getLastSenderId());
        JSONObject unread = new JSONObject();
        for (Map.Entry<String, Long> e : c.getUnreadCounts().entrySet()) {
            unread.put(e.getKey(), e.getValue());
        }
        o.put("unreadCounts", unread);
        o.put("updatedAt", c.getUpdatedAt() != null ? c.getUpdatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Chat jsonToChat(JSONObject o) {
        Chat c = new Chat();
        c.setChatId(o.optString("chatId"));
        c.setParticipants(jsonArrayToStringList(o.optJSONArray("participants")));
        Map<String, String> names = new HashMap<>();
        JSONObject namesObj = o.optJSONObject("participantNames");
        if (namesObj != null) {
            Iterator<String> keys = namesObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                names.put(k, namesObj.optString(k));
            }
        }
        c.setParticipantNames(names);
        c.setProductId(o.optString("productId"));
        c.setProductTitle(o.optString("productTitle"));
        c.setLastMessage(o.optString("lastMessage"));
        c.setLastSenderId(o.optString("lastSenderId"));
        Map<String, Long> unread = new HashMap<>();
        JSONObject unreadObj = o.optJSONObject("unreadCounts");
        if (unreadObj != null) {
            Iterator<String> keys = unreadObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                unread.put(k, unreadObj.optLong(k, 0L));
            }
        }
        c.setUnreadCounts(unread);
        c.setUpdatedAt(new Timestamp(o.optLong("updatedAt", System.currentTimeMillis())));
        return c;
    }

    private static JSONObject messageToJson(Message m) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("messageId", m.getMessageId());
        o.put("senderId", m.getSenderId());
        o.put("message", m.getMessage());
        o.put("timestamp", m.getTimestamp() != null ? m.getTimestamp().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Message jsonToMessage(JSONObject o) {
        Message m = new Message();
        m.setMessageId(o.optString("messageId"));
        m.setSenderId(o.optString("senderId"));
        m.setMessage(o.optString("message"));
        m.setTimestamp(new Timestamp(o.optLong("timestamp", System.currentTimeMillis())));
        return m;
    }

    private static JSONObject reportToJson(Report r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("reportId", r.getReportId());
        o.put("reporterId", r.getReporterId());
        o.put("reportedUserId", r.getReportedUserId());
        o.put("productId", r.getProductId());
        o.put("productName", r.getProductName());
        o.put("reason", r.getReason());
        o.put("status", r.getStatus());
        o.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Report jsonToReport(JSONObject o) {
        Report r = new Report();
        r.setReportId(o.optString("reportId"));
        r.setReporterId(o.optString("reporterId"));
        r.setReportedUserId(o.optString("reportedUserId"));
        r.setProductId(o.optString("productId"));
        r.setProductName(o.optString("productName"));
        r.setReason(o.optString("reason"));
        r.setStatus(o.optString("status"));
        r.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return r;
    }

    private static JSONObject transactionToJson(Transaction t) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("transactionId", t.getTransactionId());
        o.put("orderId", t.getOrderId());
        o.put("buyerId", t.getBuyerId());
        o.put("sellerId", t.getSellerId());
        o.put("amount", t.getAmount());
        o.put("currency", t.getCurrency());
        o.put("paymentStatus", t.getPaymentStatus());
        o.put("gatewayPaymentId", t.getGatewayPaymentId());
        o.put("createdAt", t.getCreatedAt() != null ? t.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static Transaction jsonToTransaction(JSONObject o) {
        Transaction t = new Transaction();
        t.setTransactionId(o.optString("transactionId"));
        t.setOrderId(o.optString("orderId"));
        t.setBuyerId(o.optString("buyerId"));
        t.setSellerId(o.optString("sellerId"));
        t.setAmount(o.optDouble("amount", 0));
        t.setCurrency(o.optString("currency", "INR"));
        t.setPaymentStatus(o.optString("paymentStatus"));
        t.setGatewayPaymentId(o.optString("gatewayPaymentId"));
        t.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return t;
    }

    private static JSONObject categoryToJson(CategoryItem c) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("categoryId", c.getCategoryId());
        o.put("name", c.getName());
        o.put("iconRes", c.getIconRes());
        o.put("bgColorRes", c.getBgColorRes());
        o.put("subtitle", c.getSubtitle());
        o.put("active", c.isActive());
        return o;
    }

    private static CategoryItem jsonToCategory(JSONObject o) {
        CategoryItem c = new CategoryItem();
        c.setCategoryId(o.optString("categoryId"));
        c.setName(o.optString("name"));
        c.setIconRes(o.optInt("iconRes", 0));
        c.setBgColorRes(o.optInt("bgColorRes", 0));
        c.setSubtitle(o.optString("subtitle"));
        c.setActive(o.optBoolean("active", true));
        return c;
    }

    private static JSONObject sellerReviewToJson(SellerReview r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("reviewId", r.getReviewId());
        o.put("orderId", r.getOrderId());
        o.put("productId", r.getProductId());
        o.put("sellerId", r.getSellerId());
        o.put("buyerId", r.getBuyerId());
        o.put("buyerName", r.getBuyerName());
        o.put("rating", r.getRating());
        o.put("comment", r.getComment());
        o.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toMillis() : System.currentTimeMillis());
        return o;
    }

    private static SellerReview jsonToSellerReview(JSONObject o) {
        SellerReview r = new SellerReview();
        r.setReviewId(o.optString("reviewId"));
        r.setOrderId(o.optString("orderId"));
        r.setProductId(o.optString("productId"));
        r.setSellerId(o.optString("sellerId"));
        r.setBuyerId(o.optString("buyerId"));
        r.setBuyerName(o.optString("buyerName"));
        r.setRating(o.optInt("rating", 0));
        r.setComment(o.optString("comment"));
        r.setCreatedAt(new Timestamp(o.optLong("createdAt", System.currentTimeMillis())));
        return r;
    }

    private static List<String> jsonArrayToStringList(JSONArray arr) {
        List<String> list = new ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, null);
                if (s != null) list.add(s);
            }
        }
        return list;
    }
}
