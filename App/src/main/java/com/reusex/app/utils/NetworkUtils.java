package com.reusex.app.utils;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * Network availability and friendly error message helpers.
 */
public final class NetworkUtils {

    private NetworkUtils() {}

    public static boolean isConnected(Context context) {
        if (context == null) return false;
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        Network activeNetwork = cm.getActiveNetwork();
        if (activeNetwork == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(activeNetwork);
        return caps != null && (
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                        || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        );
    }

    public static String friendlyError(Throwable throwable, String fallback) {
        if (throwable == null || throwable.getMessage() == null) {
            return fallback;
        }
        String msg = throwable.getMessage();
        if (msg.contains("PERMISSION_DENIED")) {
            return "Permission denied by server security rules.";
        }
        if (msg.contains("UNAVAILABLE") || msg.contains("network error")) {
            return "Network unavailable. Please check your internet connection.";
        }
        return msg;
    }
}
