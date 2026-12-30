package com.reusex.app.utils;

import com.reusex.app.R;
import com.reusex.app.models.CategoryItem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Central application constants for collections, categories, and statuses.
 */
public final class Constants {

    private Constants() {}

    // Data Collections
    public static final String COL_USERS = "users";
    public static final String COL_PRODUCTS = "products";
    public static final String COL_ORDERS = "orders";
    public static final String COL_DONATIONS = "donations";
    public static final String COL_DONATION_REQUESTS = "donation_requests";
    public static final String COL_FAVORITES = "favorites";
    public static final String COL_CHATS = "chats";
    public static final String COL_MESSAGES = "messages";
    public static final String COL_REPORTS = "reports";
    public static final String COL_TRANSACTIONS = "transactions";
    public static final String COL_CATEGORIES = "categories";

    // Roles & Account Status
    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_BLOCKED = "BLOCKED";

    // Product Approval & Availability Statuses
    public static final String APPROVAL_PENDING = "PENDING";
    public static final String APPROVAL_APPROVED = "APPROVED";
    public static final String APPROVAL_REJECTED = "REJECTED";

    public static final String AVAILABILITY_AVAILABLE = "AVAILABLE";
    public static final String AVAILABILITY_SOLD = "SOLD";

    // Donation Statuses
    public static final String DONATION_AVAILABLE = "AVAILABLE";
    public static final String DONATION_CLAIMED = "CLAIMED";
    public static final String REQUEST_PENDING = "PENDING";
    public static final String REQUEST_ACCEPTED = "ACCEPTED";
    public static final String REQUEST_REJECTED = "REJECTED";

    // Order & Payment Statuses
    public static final String ORDER_PENDING = "Pending";
    public static final String ORDER_CONFIRMED = "Confirmed";
    public static final String ORDER_PROCESSING = "Processing";
    public static final String ORDER_SHIPPED = "Shipped";
    public static final String ORDER_DELIVERED = "Delivered";
    public static final String ORDER_CANCELLED = "Cancelled";

    public static final String PAYMENT_UNPAID = "UNPAID";
    public static final String PAYMENT_COD = "PAY_ON_DELIVERY";
    public static final String PAYMENT_VERIFIED = "PAID";
    public static final String PAYMENT_FAILED = "FAILED";

    // Report Statuses
    public static final String REPORT_OPEN = "OPEN";
    public static final String REPORT_RESOLVED = "RESOLVED";
    public static final String REPORT_DISMISSED = "DISMISSED";

    // Product Conditions
    public static final List<String> PRODUCT_CONDITIONS = Arrays.asList(
            "Brand New",
            "Like New",
            "Good",
            "Fair"
    );

    // Price Filter Brackets (INR)
    public static final String PRICE_ALL = "All Prices";
    public static final String PRICE_UNDER_500 = "Under ₹500";
    public static final String PRICE_500_1000 = "₹500 – ₹1,000";
    public static final String PRICE_1000_5000 = "₹1,000 – ₹5,000";
    public static final String PRICE_5000_10000 = "₹5,000 – ₹10,000";
    public static final String PRICE_ABOVE_10000 = "Above ₹10,000";

    public static final List<String> PRICE_FILTERS = Arrays.asList(
            PRICE_ALL,
            PRICE_UNDER_500,
            PRICE_500_1000,
            PRICE_1000_5000,
            PRICE_5000_10000,
            PRICE_ABOVE_10000
    );

    // Sort Options
    public static final String SORT_NEWEST = "Newest";
    public static final String SORT_PRICE_LOW_HIGH = "Price: Low to High";
    public static final String SORT_PRICE_HIGH_LOW = "Price: High to Low";

    // All 11 Required Categories
    public static final List<String> CATEGORY_NAMES = Arrays.asList(
            "Electronics",
            "Smartphones",
            "Laptops",
            "Furniture",
            "Clothing",
            "Books",
            "Home Appliances",
            "Sports Equipment",
            "Accessories",
            "Toys",
            "Other Products"
    );

    public static List<CategoryItem> getDefaultCategories() {
        List<CategoryItem> list = new ArrayList<>();
        list.add(new CategoryItem("Electronics", R.drawable.ic_cat_electronics, R.color.cat_electronics, "Gadgets, cameras & audio"));
        list.add(new CategoryItem("Smartphones", R.drawable.ic_cat_smartphone, R.color.cat_smartphones, "Phones & tablets"));
        list.add(new CategoryItem("Laptops", R.drawable.ic_cat_laptop, R.color.cat_laptops, "Notebooks & desktops"));
        list.add(new CategoryItem("Furniture", R.drawable.ic_cat_furniture, R.color.cat_furniture, "Desks, chairs & sofas"));
        list.add(new CategoryItem("Clothing", R.drawable.ic_cat_clothing, R.color.cat_clothing, "Apparel & footwear"));
        list.add(new CategoryItem("Books", R.drawable.ic_cat_books, R.color.cat_books, "Textbooks & novels"));
        list.add(new CategoryItem("Home Appliances", R.drawable.ic_cat_appliances, R.color.cat_appliances, "Kitchen & home care"));
        list.add(new CategoryItem("Sports Equipment", R.drawable.ic_cat_sports, R.color.cat_sports, "Cycles, fitness & gear"));
        list.add(new CategoryItem("Accessories", R.drawable.ic_cat_accessories, R.color.cat_accessories, "Watches, bags & cables"));
        list.add(new CategoryItem("Toys", R.drawable.ic_cat_toys, R.color.cat_toys, "Games & kids items"));
        list.add(new CategoryItem("Other Products", R.drawable.ic_cat_other, R.color.cat_other, "Everything else"));
        return list;
    }

    // Major Indian Cities & States for Location Picker
    public static final List<String> INDIAN_STATES = Arrays.asList(
            "All India",
            "Maharashtra",
            "Karnataka",
            "Delhi",
            "Tamil Nadu",
            "Telangana",
            "Gujarat",
            "Uttar Pradesh",
            "West Bengal",
            "Rajasthan",
            "Kerala",
            "Punjab",
            "Madhya Pradesh",
            "Haryana",
            "Bihar",
            "Odisha"
    );

    public static final List<String> POPULAR_CITIES = Arrays.asList(
            "All India",
            "Mumbai, Maharashtra",
            "Bengaluru, Karnataka",
            "New Delhi, Delhi",
            "Pune, Maharashtra",
            "Hyderabad, Telangana",
            "Chennai, Tamil Nadu",
            "Kolkata, West Bengal",
            "Ahmedabad, Gujarat",
            "Jaipur, Rajasthan",
            "Lucknow, Uttar Pradesh",
            "Kochi, Kerala",
            "Chandigarh, Punjab",
            "Indore, Madhya Pradesh",
            "Noida, Uttar Pradesh",
            "Gurugram, Haryana"
    );

    // Notification Channels
    public static final String CHANNEL_ORDERS = "reusex_orders";
    public static final String CHANNEL_PRODUCTS = "reusex_products";
    public static final String CHANNEL_CHAT = "reusex_chat";
    public static final String CHANNEL_DONATIONS = "reusex_donations";
    public static final String CHANNEL_ADMIN = "reusex_admin";

    // Pagination & Limits
    public static final int PAGE_SIZE = 12;
    public static final int MAX_PRODUCT_IMAGES = 5;
    public static final long MAX_IMAGE_BYTES = 5 * 1024 * 1024; // 5 MB

    // Intent Extras
    public static final String EXTRA_PRODUCT_ID = "extra_product_id";
    public static final String EXTRA_PRODUCT = "extra_product";
    public static final String EXTRA_DONATION_ID = "extra_donation_id";
    public static final String EXTRA_DONATION = "extra_donation";
    public static final String EXTRA_ORDER_ID = "extra_order_id";
    public static final String EXTRA_ORDER = "extra_order";
    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_PRICE_FILTER = "extra_price_filter";
    public static final String EXTRA_SEARCH_QUERY = "extra_search_query";
    public static final String EXTRA_CHAT_ID = "extra_chat_id";
    public static final String EXTRA_OTHER_USER_ID = "extra_other_user_id";
    public static final String EXTRA_OTHER_USER_NAME = "extra_other_user_name";
    public static final String EXTRA_PRODUCT_TITLE = "extra_product_title";
}
