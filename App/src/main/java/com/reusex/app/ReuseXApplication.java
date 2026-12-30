package com.reusex.app;

import android.app.Activity;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.reusex.app.activities.SplashActivity;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.utils.Constants;

public class ReuseXApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        LocalDataStore.init(this);
        SupabaseClient.init(this);
        createNotificationChannels();
        installAndroid15EdgeToEdgeInsets();
    }

    /**
     * Android 15+ (targetSdk 35) enforces edge-to-edge by default; pad each Activity's content
     * root cleanly for status bar, navigation bar, cutouts, and IME so headers and bottom bars
     * never overlap system bars on Android 15 devices (e.g., Motorola Edge 50 Fusion).
     */
    private void installAndroid15EdgeToEdgeInsets() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return;
        }
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {}

            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                View content = activity.findViewById(android.R.id.content);
                if (content == null) return;

                boolean isSplash = activity instanceof SplashActivity;
                int barBgColor = ContextCompat.getColor(
                        activity,
                        isSplash ? R.color.dark_green : R.color.white
                );
                activity.getWindow().getDecorView().setBackgroundColor(barBgColor);
                WindowInsetsControllerCompat controller =
                        new WindowInsetsControllerCompat(activity.getWindow(), content);
                controller.setAppearanceLightStatusBars(!isSplash);
                controller.setAppearanceLightNavigationBars(!isSplash);

                ViewCompat.setOnApplyWindowInsetsListener(content, (v, windowInsets) -> {
                    Insets bars = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
                    );
                    Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
                    int bottom = Math.max(bars.bottom, ime.bottom);
                    v.setPadding(bars.left, bars.top, bars.right, bottom);
                    return WindowInsetsCompat.CONSUMED;
                });
                ViewCompat.requestApplyInsets(content);
            }

            @Override public void onActivityResumed(@NonNull Activity activity) {}
            @Override public void onActivityPaused(@NonNull Activity activity) {}
            @Override public void onActivityStopped(@NonNull Activity activity) {}
            @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}
            @Override public void onActivityDestroyed(@NonNull Activity activity) {}
        });
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager == null) return;

            NotificationChannel orders = new NotificationChannel(
                    Constants.CHANNEL_ORDERS,
                    getString(R.string.channel_orders_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            NotificationChannel products = new NotificationChannel(
                    Constants.CHANNEL_PRODUCTS,
                    getString(R.string.channel_products_name),
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            NotificationChannel chat = new NotificationChannel(
                    Constants.CHANNEL_CHAT,
                    getString(R.string.channel_chat_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            NotificationChannel donations = new NotificationChannel(
                    Constants.CHANNEL_DONATIONS,
                    getString(R.string.channel_donations_name),
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            NotificationChannel admin = new NotificationChannel(
                    Constants.CHANNEL_ADMIN,
                    getString(R.string.channel_admin_name),
                    NotificationManager.IMPORTANCE_HIGH
            );

            manager.createNotificationChannel(orders);
            manager.createNotificationChannel(products);
            manager.createNotificationChannel(chat);
            manager.createNotificationChannel(donations);
            manager.createNotificationChannel(admin);
        }
    }
}
