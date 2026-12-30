package com.reusex.app.auth;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.User;
import com.reusex.app.utils.Constants;

import org.json.JSONArray;

/**
 * Session and role authorization guard for User and Admin screens.
 * Queries Supabase user role/status when configured, or falls back to LocalDataStore offline.
 */
public final class AuthGuard {

    public interface AdminVerifyCallback {
        void onAuthorized();
        void onDenied(String message);
    }

    public interface SessionVerifyCallback {
        void onUserVerified(boolean isAdmin);
        void onUnverifiedEmail();
        void onBlocked();
        void onSignedOut();
    }

    private AuthGuard() {}

    public static void verifyAdminAccess(AdminVerifyCallback callback) {
        SupabaseClient sb = SupabaseClient.getInstance();
        if (sb.isConfigured()) {
            String uid = sb.getCurrentUid();
            if (uid == null || uid.isEmpty()) {
                sb.postToMain(() -> callback.onDenied("Access Denied! You are not authorized as an Admin."));
                return;
            }
            sb.restGet("users?uid=eq." + SupabaseClient.encode(uid) + "&select=*", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    if (rows.length() == 0) {
                        callback.onDenied("Access Denied! You are not authorized as an Admin.");
                        return;
                    }
                    User user = SupabaseJsonMapper.jsonToUser(rows.optJSONObject(0));
                    LocalDataStore.getInstance().cacheRemoteUser(user);
                    if (!Constants.ROLE_ADMIN.equals(user.getRole())) {
                        callback.onDenied("Access Denied! You are not authorized as an Admin.");
                        return;
                    }
                    if (Constants.STATUS_BLOCKED.equals(user.getAccountStatus())) {
                        callback.onDenied("Access Denied! Admin account is suspended.");
                        return;
                    }
                    callback.onAuthorized();
                }

                @Override
                public void onError(String message) {
                    callback.onDenied("Access Denied! Unable to verify Admin authorization.");
                }
            });
            return;
        }

        LocalDataStore store = LocalDataStore.getInstance();
        store.postToMain(() -> {
            User user = store.getCurrentUser();
            if (user == null || !Constants.ROLE_ADMIN.equals(user.getRole())) {
                callback.onDenied("Access Denied! You are not authorized as an Admin.");
                return;
            }
            if (Constants.STATUS_BLOCKED.equals(user.getAccountStatus())) {
                callback.onDenied("Access Denied! Admin account is suspended.");
                return;
            }
            callback.onAuthorized();
        });
    }

    public static void verifyCurrentSession(SessionVerifyCallback callback) {
        SupabaseClient sb = SupabaseClient.getInstance();
        if (sb.isConfigured()) {
            String uid = sb.getCurrentUid();
            if (uid == null || uid.isEmpty()) {
                sb.postToMain(callback::onSignedOut);
                return;
            }
            sb.restGet("users?uid=eq." + SupabaseClient.encode(uid) + "&select=*", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    if (rows.length() == 0) {
                        sb.clearAuthSession();
                        callback.onSignedOut();
                        return;
                    }
                    User user = SupabaseJsonMapper.jsonToUser(rows.optJSONObject(0));
                    LocalDataStore.getInstance().cacheRemoteUser(user);
                    if (Constants.STATUS_BLOCKED.equals(user.getAccountStatus())) {
                        sb.signOut();
                        callback.onBlocked();
                        return;
                    }
                    callback.onUserVerified(Constants.ROLE_ADMIN.equals(user.getRole()));
                }

                @Override
                public void onError(String message) {
                    // Keep session usable if temporary network glitch, or sign out if unauthorized
                    User cached = LocalDataStore.getInstance().getCurrentUser();
                    if (cached != null) {
                        callback.onUserVerified(Constants.ROLE_ADMIN.equals(cached.getRole()));
                    } else {
                        callback.onUserVerified(false);
                    }
                }
            });
            return;
        }

        LocalDataStore store = LocalDataStore.getInstance();
        store.postToMain(() -> {
            User user = store.getCurrentUser();
            if (user == null) {
                callback.onSignedOut();
                return;
            }
            if (Constants.STATUS_BLOCKED.equals(user.getAccountStatus())) {
                store.setCurrentUid(null);
                callback.onBlocked();
                return;
            }
            boolean isAdmin = Constants.ROLE_ADMIN.equals(user.getRole());
            if (!isAdmin && !store.isEmailVerified(user.getUid())) {
                callback.onUnverifiedEmail();
                return;
            }
            callback.onUserVerified(isAdmin);
        });
    }
}
