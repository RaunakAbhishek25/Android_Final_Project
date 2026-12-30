package com.reusex.app;

import com.reusex.app.auth.AuthGuard;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.LocalListenerRegistration;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.models.CategoryItem;
import com.reusex.app.models.Chat;
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.models.Message;
import com.reusex.app.models.Order;
import com.reusex.app.models.Product;
import com.reusex.app.models.Report;
import com.reusex.app.models.SellerReview;
import com.reusex.app.models.Transaction;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AdminRepository;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.repositories.ChatRepository;
import com.reusex.app.repositories.OrderRepository;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.repositories.ReviewRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.HomeSectionUtils;
import com.reusex.app.utils.SellerRatingUtils;

import org.junit.Before;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LocalRepositoriesTest {

    private AuthRepository authRepo;
    private ProductRepository productRepo;
    private OrderRepository orderRepo;
    private ChatRepository chatRepo;
    private AdminRepository adminRepo;

    @Before
    public void setUp() {
        SupabaseClient.getInstance().setForceOfflineForTesting(true);
        LocalDataStore.getInstance().setCurrentUid(null);
        authRepo = new AuthRepository();
        productRepo = new ProductRepository();
        orderRepo = new OrderRepository();
        chatRepo = new ChatRepository();
        adminRepo = new AdminRepository();
    }

    @Test
    public void registersLogsInAndEnforcesAdminSeparation() {
        String email = "student_" + System.nanoTime() + "@marwadiuniversity.ac.in";
        AtomicReference<User> createdUser = new AtomicReference<>();
        AtomicReference<String> errorMsg = new AtomicReference<>();

        authRepo.registerUser(null, "Raunak Abhishek", email, "7004138830", "Raunak@1516", null,
                new AuthRepository.AuthCallback() {
                    @Override
                    public void onSuccess(User user) {
                        createdUser.set(user);
                    }

                    @Override
                    public void onError(String message) {
                        errorMsg.set(message);
                    }
                });

        assertNull(errorMsg.get());
        assertNotNull(createdUser.get());
        assertEquals(Constants.ROLE_USER, createdUser.get().getRole());

        // Normal user must be denied Admin access
        AtomicBoolean denied = new AtomicBoolean(false);
        AuthGuard.verifyAdminAccess(new AuthGuard.AdminVerifyCallback() {
            @Override
            public void onAuthorized() {}

            @Override
            public void onDenied(String message) {
                denied.set(true);
            }
        });
        assertTrue(denied.get());

        // Admin login works with seeded admin credentials
        AtomicReference<User> adminUser = new AtomicReference<>();
        authRepo.loginAdmin("admin@reusex.com", "Admin@123", new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(User user) {
                adminUser.set(user);
            }

            @Override
            public void onError(String message) {}
        });
        assertNotNull(adminUser.get());
        assertEquals(Constants.ROLE_ADMIN, adminUser.get().getRole());

        // Unified loginAndRouteByRole routes both USER and ADMIN by verified role
        AtomicReference<User> routedAdmin = new AtomicReference<>();
        authRepo.loginAndRouteByRole("admin@reusex.com", "Admin@123", new AuthRepository.AuthCallback() {
            @Override public void onSuccess(User user) { routedAdmin.set(user); }
            @Override public void onError(String message) {}
        });
        assertNotNull(routedAdmin.get());
        assertEquals(Constants.ROLE_ADMIN, routedAdmin.get().getRole());

        AtomicReference<User> routedUser = new AtomicReference<>();
        authRepo.loginAndRouteByRole("aarav@reusex.in", "User@123", new AuthRepository.AuthCallback() {
            @Override public void onSuccess(User user) { routedUser.set(user); }
            @Override public void onError(String message) {}
        });
        assertNotNull(routedUser.get());
        assertEquals(Constants.ROLE_USER, routedUser.get().getRole());
    }

    @Test
    public void loadsSeededProductsAndSupportsFavoritesOrdersAndChat() {
        // Sign in as demo user
        AtomicReference<User> signedIn = new AtomicReference<>();
        authRepo.loginUser("aarav@reusex.in", "User@123", new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(User user) { signedIn.set(user); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(signedIn.get());

        // Fetch approved products
        AtomicReference<List<Product>> loadedProducts = new AtomicReference<>();
        productRepo.fetchApprovedProducts("All", Constants.PRICE_ALL, "All India",
                Constants.SORT_NEWEST, null, 0, Constants.PAGE_SIZE,
                new ProductRepository.ProductListCallback() {
                    @Override
                    public void onLoaded(List<Product> products, int nextOffset, boolean hasMore) {
                        loadedProducts.set(products);
                    }

                    @Override
                    public void onError(String message) {}
                });
        assertNotNull(loadedProducts.get());
        assertFalse(loadedProducts.get().isEmpty());

        // Toggle favorite
        String pid = loadedProducts.get().get(0).getProductId();
        AtomicBoolean favState = new AtomicBoolean(false);
        productRepo.toggleFavorite(signedIn.get().getUid(), pid, favState::set);
        assertTrue(favState.get());

        // Create COD order
        Order order = new Order();
        order.setBuyerId(signedIn.get().getUid());
        order.setBuyerName(signedIn.get().getFullName());
        order.setBuyerMobile("9820112233");
        order.setSellerId("user_priya");
        order.setSellerName("Priya Patel");
        order.setProductId(pid);
        order.setProductName("Test Item");
        order.setPrice(500);
        order.setShippingAddress("Mumbai, Maharashtra");
        order.setPaymentMethod("PAY_ON_DELIVERY");
        order.setPaymentStatus(Constants.PAYMENT_COD);

        AtomicReference<Order> createdOrder = new AtomicReference<>();
        orderRepo.createOrder(order, new OrderRepository.OrderCallback() {
            @Override
            public void onCreated(Order o) { createdOrder.set(o); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(createdOrder.get());
        assertNotNull(createdOrder.get().getOrderId());

        // Chat flow
        AtomicReference<String> chatIdRef = new AtomicReference<>();
        chatRepo.getOrCreateChat(signedIn.get().getUid(), "Aarav", "user_priya", "Priya",
                pid, "Test Item", new ChatRepository.ChatInitCallback() {
                    @Override
                    public void onReady(String chatId) { chatIdRef.set(chatId); }
                    @Override
                    public void onError(String message) {}
                });
        assertNotNull(chatIdRef.get());

        AtomicReference<List<Message>> messagesRef = new AtomicReference<>(Collections.emptyList());
        LocalListenerRegistration reg = chatRepo.listenToMessages(chatIdRef.get(), new ChatRepository.MessagesCallback() {
            @Override
            public void onUpdated(List<Message> messages) { messagesRef.set(messages); }
            @Override
            public void onError(String message) {}
        });
        chatRepo.sendMessage(chatIdRef.get(), signedIn.get().getUid(), "user_priya", "Is this still available?");
        assertEquals(1, messagesRef.get().size());
        assertEquals("Is this still available?", messagesRef.get().get(0).getMessage());
        reg.remove();

        // Admin stats check
        AtomicReference<AdminRepository.DashboardStats> statsRef = new AtomicReference<>();
        adminRepo.loadDashboardStats(new AdminRepository.StatsCallback() {
            @Override
            public void onLoaded(AdminRepository.DashboardStats stats) { statsRef.set(stats); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(statsRef.get());
        assertTrue(statsRef.get().totalUsers >= 3);
        assertTrue(statsRef.get().totalProducts >= 6);
    }

    @Test
    public void verifiesAllSevenAdminManagementModules() {
        // 1. Product Management (approve, reject, fetch)
        AtomicReference<List<Product>> pendingProducts = new AtomicReference<>();
        adminRepo.fetchAllProducts(Constants.APPROVAL_PENDING, new AdminRepository.ProductsCallback() {
            @Override
            public void onLoaded(List<Product> products) { pendingProducts.set(products); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(pendingProducts.get());
        assertFalse(pendingProducts.get().isEmpty());
        String targetPid = pendingProducts.get().get(0).getProductId();
        AtomicBoolean approvedOk = new AtomicBoolean(false);
        adminRepo.approveProduct(targetPid, new AdminRepository.ActionCallback() {
            @Override
            public void onSuccess(String message) { approvedOk.set(true); }
            @Override
            public void onError(String message) {}
        });
        assertTrue(approvedOk.get());

        // 2. User Management (fetch, block, unblock)
        AtomicReference<List<User>> usersRef = new AtomicReference<>();
        adminRepo.fetchAllUsers(new AdminRepository.UsersCallback() {
            @Override
            public void onLoaded(List<User> users) { usersRef.set(users); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(usersRef.get());
        assertTrue(usersRef.get().size() >= 3);
        AtomicBoolean statusUpdated = new AtomicBoolean(false);
        adminRepo.setUserAccountStatus("user_priya", Constants.STATUS_BLOCKED, new AdminRepository.ActionCallback() {
            @Override
            public void onSuccess(String message) { statusUpdated.set(true); }
            @Override
            public void onError(String message) {}
        });
        assertTrue(statusUpdated.get());
        adminRepo.setUserAccountStatus("user_priya", Constants.STATUS_ACTIVE, new AdminRepository.ActionCallback() {
            @Override public void onSuccess(String message) {}
            @Override public void onError(String message) {}
        });

        // 3. Order Management
        AtomicReference<List<Order>> ordersRef = new AtomicReference<>();
        adminRepo.fetchAllOrders(new AdminRepository.OrdersCallback() {
            @Override
            public void onLoaded(List<Order> orders) { ordersRef.set(orders); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(ordersRef.get());
        assertFalse(ordersRef.get().isEmpty());

        // 4. Donation Management
        AtomicReference<List<Donation>> donationsRef = new AtomicReference<>();
        adminRepo.fetchAllDonationsAndRequests(new AdminRepository.DonationsCallback() {
            @Override
            public void onLoaded(List<Donation> donations, List<DonationRequest> requests) {
                donationsRef.set(donations);
            }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(donationsRef.get());
        assertFalse(donationsRef.get().isEmpty());

        // 5. Reports & Analytics
        Report report = new Report();
        report.setReporterId("user_aarav");
        report.setReportedUserId("user_priya");
        report.setProductId(targetPid);
        report.setProductName("Test Listing");
        report.setReason("Test report");
        productRepo.submitReport(report, new ProductRepository.ActionCallback() {
            @Override public void onSuccess(String message) {}
            @Override public void onError(String message) {}
        });
        AtomicReference<List<Report>> reportsRef = new AtomicReference<>();
        adminRepo.fetchReports(new AdminRepository.ReportsCallback() {
            @Override
            public void onLoaded(List<Report> reports) { reportsRef.set(reports); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(reportsRef.get());
        assertFalse(reportsRef.get().isEmpty());

        // 6. Transaction History
        AtomicReference<List<Transaction>> txRef = new AtomicReference<>();
        adminRepo.fetchTransactions(new AdminRepository.TransactionsCallback() {
            @Override
            public void onLoaded(List<Transaction> transactions, double totalSalesInr) {
                txRef.set(transactions);
            }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(txRef.get());
        assertFalse(txRef.get().isEmpty());

        // 7. Category Management
        AtomicReference<List<CategoryItem>> catRef = new AtomicReference<>();
        adminRepo.fetchCategories(new AdminRepository.CategoriesCallback() {
            @Override
            public void onLoaded(List<CategoryItem> categories) { catRef.set(categories); }
            @Override
            public void onError(String message) {}
        });
        assertNotNull(catRef.get());
        assertEquals(11, catRef.get().size());
    }

    @Test
    public void submitsAndAggregatesSellerReviews() {
        ReviewRepository reviewRepo = new ReviewRepository();
        String sellerId = "seller_" + System.nanoTime();
        String ord1 = "ord1_" + System.nanoTime();
        String ord2 = "ord2_" + System.nanoTime();

        assertEquals("New", SellerRatingUtils.formatRatingBadge(Collections.emptyList()));

        SellerReview r1 = new SellerReview();
        r1.setOrderId(ord1);
        r1.setProductId("p1");
        r1.setSellerId(sellerId);
        r1.setBuyerId("buyer_1");
        r1.setBuyerName("Aarav");
        r1.setRating(5);
        r1.setComment("Great quality");

        AtomicReference<SellerReview> saved1 = new AtomicReference<>();
        reviewRepo.submitReview(r1, new ReviewRepository.SubmitCallback() {
            @Override public void onSuccess(SellerReview review) { saved1.set(review); }
            @Override public void onError(String message) {}
        });
        assertNotNull(saved1.get());

        // Duplicate order review must be rejected
        AtomicReference<String> dupError = new AtomicReference<>();
        reviewRepo.submitReview(r1, new ReviewRepository.SubmitCallback() {
            @Override public void onSuccess(SellerReview review) {}
            @Override public void onError(String message) { dupError.set(message); }
        });
        assertNotNull(dupError.get());

        SellerReview r2 = new SellerReview();
        r2.setOrderId(ord2);
        r2.setProductId("p2");
        r2.setSellerId(sellerId);
        r2.setBuyerId("buyer_2");
        r2.setBuyerName("Priya");
        r2.setRating(4);
        reviewRepo.submitReview(r2, new ReviewRepository.SubmitCallback() {
            @Override public void onSuccess(SellerReview review) {}
            @Override public void onError(String message) {}
        });

        AtomicReference<List<SellerReview>> loaded = new AtomicReference<>();
        reviewRepo.fetchSellerReviews(sellerId, loaded::set);
        assertNotNull(loaded.get());
        assertEquals(2, loaded.get().size());
        assertEquals("4.5 (2)", SellerRatingUtils.formatRatingBadge(loaded.get()));
    }

    @Test
    public void buildsNonRepetitiveHomeSectionsAndTracksViewsAndFeatured() {
        Product p1 = new Product();
        p1.setProductId("prod_home_1");
        p1.setProductName("Phone");
        p1.setFeatured(false);
        p1.setViewCount(0);

        // Single non-featured unviewed product: only Recently Added shows
        HomeSectionUtils.Sections single = HomeSectionUtils.buildSections(Collections.singletonList(p1));
        assertEquals(1, single.recent.size());
        assertTrue(single.featured.isEmpty());
        assertTrue(single.recommended.isEmpty());
        assertTrue(single.popular.isEmpty());

        Product p2 = new Product();
        p2.setProductId("prod_home_2");
        p2.setProductName("Laptop");
        p2.setFeatured(true);
        p2.setViewCount(7);

        Product p3 = new Product();
        p3.setProductId("prod_home_3");
        p3.setProductName("Book");
        p3.setFeatured(false);
        p3.setViewCount(2);

        java.util.List<Product> three = java.util.Arrays.asList(p1, p2, p3);
        HomeSectionUtils.Sections multi = HomeSectionUtils.buildSections(three);
        assertEquals(1, multi.featured.size());
        assertEquals("prod_home_2", multi.featured.get(0).getProductId());
        assertEquals(3, multi.recent.size());
        assertEquals(3, multi.recommended.size());
        assertEquals(2, multi.popular.size());
        assertEquals("prod_home_2", multi.popular.get(0).getProductId());
        assertEquals("prod_home_3", multi.popular.get(1).getProductId());

        // Verify repository view increment and admin feature toggle on LocalDataStore
        String existingPid = LocalDataStore.getInstance().getProductsSnapshot().get(0).getProductId();
        long beforeViews = LocalDataStore.getInstance().findProductById(existingPid).getViewCount();
        productRepo.incrementProductView(existingPid);
        assertEquals(beforeViews + 1, LocalDataStore.getInstance().findProductById(existingPid).getViewCount());

        AtomicReference<String> featureMsg = new AtomicReference<>();
        adminRepo.setProductFeatured(existingPid, true, new AdminRepository.ActionCallback() {
            @Override public void onSuccess(String message) { featureMsg.set(message); }
            @Override public void onError(String message) {}
        });
        assertNotNull(featureMsg.get());
        assertTrue(LocalDataStore.getInstance().findProductById(existingPid).isFeatured());
    }

    @Test
    public void submitsAndFetchesUserSupportTickets() {
        String reporterId = "user_support_" + System.nanoTime();
        Report ticket = new Report();
        ticket.setReporterId(reporterId);
        ticket.setReportedUserId("ADMIN_SUPPORT");
        ticket.setProductId("SUPPORT");
        ticket.setProductName("Support: Order Issue");
        ticket.setReason("[Order Issue] Need delivery update for order");

        AtomicReference<String> ok = new AtomicReference<>();
        productRepo.submitReport(ticket, new ProductRepository.ActionCallback() {
            @Override public void onSuccess(String message) { ok.set(message); }
            @Override public void onError(String message) {}
        });
        assertNotNull(ok.get());

        AtomicReference<List<Report>> fetched = new AtomicReference<>();
        productRepo.fetchSupportTickets(reporterId, fetched::set);
        assertNotNull(fetched.get());
        assertEquals(1, fetched.get().size());
        assertEquals(Constants.REPORT_OPEN, fetched.get().get(0).getStatus());
    }

    @Test
    public void cancellingPendingOrderRelistsSoldProduct() {
        String pid = "prod_relist_" + System.nanoTime();
        Product product = new Product();
        product.setProductId(pid);
        product.setSellerId("user_priya");
        product.setSellerName("Priya Patel");
        product.setProductName("Relist Test Keyboard");
        product.setPrice(999);
        product.setApprovalStatus(Constants.APPROVAL_APPROVED);
        product.setAvailabilityStatus(Constants.AVAILABILITY_AVAILABLE);
        LocalDataStore.getInstance().upsertProduct(product);

        Order order = new Order();
        order.setBuyerId("user_aarav");
        order.setBuyerName("Aarav");
        order.setBuyerMobile("9820112233");
        order.setSellerId(product.getSellerId());
        order.setSellerName(product.getSellerName());
        order.setProductId(pid);
        order.setProductName(product.getProductName());
        order.setPrice(product.getPrice());
        order.setShippingAddress("Rajkot, Gujarat");
        order.setPaymentMethod("PAY_ON_DELIVERY");
        order.setPaymentStatus(Constants.PAYMENT_COD);

        AtomicReference<Order> createdRef = new AtomicReference<>();
        orderRepo.createOrder(order, new OrderRepository.OrderCallback() {
            @Override public void onCreated(Order created) { createdRef.set(created); }
            @Override public void onError(String message) {}
        });
        assertNotNull(createdRef.get());
        assertEquals(Constants.AVAILABILITY_SOLD, product.getAvailabilityStatus());

        AtomicReference<String> cancelMsg = new AtomicReference<>();
        orderRepo.updateOrderStatus(createdRef.get().getOrderId(), Constants.ORDER_CANCELLED,
                new OrderRepository.ActionCallback() {
                    @Override public void onSuccess(String message) { cancelMsg.set(message); }
                    @Override public void onError(String message) {}
                });
        assertNotNull(cancelMsg.get());
        assertEquals(Constants.ORDER_CANCELLED, createdRef.get().getOrderStatus());
        assertEquals(Constants.AVAILABILITY_AVAILABLE, product.getAvailabilityStatus());
    }
}
