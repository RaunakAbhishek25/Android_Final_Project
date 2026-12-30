package com.reusex.app.repositories;

import android.content.Context;
import android.net.Uri;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.Timestamp;
import com.reusex.app.models.User;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.ImageUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Authentication and user profile repository using Supabase (when configured)
 * with automatic LocalDataStore fallback when Supabase keys are not yet set.
 */
public class AuthRepository {

    public interface AuthCallback {
        void onSuccess(User user);
        void onError(String message);
    }

    public interface UserCallback {
        void onLoaded(User user);
        void onError(String message);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(String message);
    }

    private final LocalDataStore store = LocalDataStore.getInstance();
    private final SupabaseClient supabase = SupabaseClient.getInstance();

    public void registerUser(
            Context context,
            String fullName,
            String email,
            String mobile,
            String password,
            Uri profileImageUri,
            AuthCallback callback
    ) {
        if (supabase.isConfigured()) {
            registerWithSupabase(context, fullName, email, mobile, password, profileImageUri, callback);
            return;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (store.findUserByEmail(normalizedEmail) != null) {
            store.postToMain(() -> callback.onError("An account with this email already exists."));
            return;
        }

        String uid = store.generateId("user");
        String profileImageUrl = "";
        if (profileImageUri != null) {
            try {
                profileImageUrl = ImageUtils.saveCompressedImageLocally(
                        context, profileImageUri, "profiles/" + uid, "avatar.jpg");
            } catch (Exception ignored) {
            }
        }

        User user = buildNewUser(uid, fullName, normalizedEmail, mobile, profileImageUrl);
        store.addUser(user, password, true);
        store.setCurrentUid(uid);
        store.postToMain(() -> callback.onSuccess(user));
    }

    private void registerWithSupabase(
            Context context,
            String fullName,
            String email,
            String mobile,
            String password,
            Uri profileImageUri,
            AuthCallback callback
    ) {
        supabase.signUp(email, password, new SupabaseClient.AuthResultCallback() {
            @Override
            public void onSuccess(String uid, String userEmail) {
                if (profileImageUri != null && context != null) {
                    String path = "profiles/" + uid + "/avatar_" + System.currentTimeMillis() + ".jpg";
                    supabase.uploadImage(context, profileImageUri, path, new SupabaseClient.UploadCallback() {
                        @Override
                        public void onUploaded(String publicUrl) {
                            insertSupabaseUserRow(uid, fullName, userEmail, mobile, publicUrl, callback);
                        }

                        @Override
                        public void onError(String message) {
                            insertSupabaseUserRow(uid, fullName, userEmail, mobile, "", callback);
                        }
                    });
                } else {
                    insertSupabaseUserRow(uid, fullName, userEmail, mobile, "", callback);
                }
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    private void insertSupabaseUserRow(
            String uid,
            String fullName,
            String email,
            String mobile,
            String profileImageUrl,
            AuthCallback callback
    ) {
        User user = buildNewUser(uid, fullName, email, mobile, profileImageUrl);
        try {
            JSONObject payload = SupabaseJsonMapper.userToJson(user);
            supabase.restPost("users", payload, true, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    User saved = rows.length() > 0
                            ? SupabaseJsonMapper.jsonToUser(rows.optJSONObject(0))
                            : user;
                    store.cacheRemoteUser(saved);
                    callback.onSuccess(saved);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
        } catch (Exception e) {
            callback.onError("Failed to prepare user profile");
        }
    }

    public void loginUser(String email, String password, AuthCallback callback) {
        performLogin(email, password, false, false, callback);
    }

    public void loginAdmin(String email, String password, AuthCallback callback) {
        performLogin(email, password, true, true, callback);
    }

    /**
     * Authenticates any active account and returns its server-verified User role for UI routing.
     */
    public void loginAndRouteByRole(String email, String password, AuthCallback callback) {
        performLogin(email, password, true, false, callback);
    }

    private void performLogin(
            String email,
            String password,
            boolean allowAdmin,
            boolean requireAdmin,
            AuthCallback callback
    ) {
        if (supabase.isConfigured()) {
            loginWithSupabase(email, password, allowAdmin, requireAdmin, callback);
            return;
        }

        User user = store.findUserByEmail(email);
        if (user == null || !store.verifyPassword(user.getUid(), password)) {
            String err = requireAdmin ? "Invalid admin email or password." : "Invalid email or password.";
            store.postToMain(() -> callback.onError(err));
            return;
        }
        if (Constants.STATUS_BLOCKED.equals(user.getAccountStatus())) {
            String err = requireAdmin
                    ? "Access Denied! Admin account is suspended."
                    : "Your account has been suspended by an administrator.";
            store.postToMain(() -> callback.onError(err));
            return;
        }
        boolean isAdmin = Constants.ROLE_ADMIN.equals(user.getRole());
        if (requireAdmin && !isAdmin) {
            store.postToMain(() -> callback.onError("Access Denied! You are not authorized as an Admin."));
            return;
        }
        if (!allowAdmin && isAdmin) {
            store.postToMain(() -> callback.onError("Please use the Admin Login Portal for administrator accounts."));
            return;
        }
        store.setCurrentUid(user.getUid());
        store.postToMain(() -> callback.onSuccess(user));
    }

    private void loginWithSupabase(
            String email,
            String password,
            boolean allowAdmin,
            boolean requireAdmin,
            AuthCallback callback
    ) {
        supabase.signIn(email, password, new SupabaseClient.AuthResultCallback() {
            @Override
            public void onSuccess(String uid, String userEmail) {
                supabase.restGet("users?uid=eq." + SupabaseClient.encode(uid) + "&select=*", new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        if (rows.length() == 0) {
                            if (requireAdmin) {
                                supabase.signOut();
                                callback.onError("Access Denied! You are not authorized as an Admin.");
                                return;
                            }
                            insertSupabaseUserRow(uid, userEmail.split("@")[0], userEmail, "", "", callback);
                            return;
                        }
                        User user = SupabaseJsonMapper.jsonToUser(rows.optJSONObject(0));
                        if (Constants.STATUS_BLOCKED.equals(user.getAccountStatus())) {
                            supabase.signOut();
                            callback.onError("Your account has been suspended by an administrator.");
                            return;
                        }
                        boolean isAdmin = Constants.ROLE_ADMIN.equals(user.getRole());
                        if (requireAdmin && !isAdmin) {
                            supabase.signOut();
                            callback.onError("Access Denied! You are not authorized as an Admin.");
                            return;
                        }
                        if (!allowAdmin && isAdmin) {
                            supabase.signOut();
                            callback.onError("Please use the Admin Login Portal for administrator accounts.");
                            return;
                        }
                        store.cacheRemoteUser(user);
                        callback.onSuccess(user);
                    }

                    @Override
                    public void onError(String message) {
                        supabase.signOut();
                        callback.onError(message);
                    }
                });
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public void sendSupabasePasswordReset(String email, SimpleCallback callback) {
        supabase.sendPasswordResetEmail(email, new SupabaseClient.SimpleCallback() {
            @Override
            public void onSuccess() {
                callback.onSuccess();
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public void verifySupabaseRecoveryOtpAndReset(
            String email,
            String otpCode,
            String newPassword,
            SimpleCallback callback
    ) {
        supabase.verifyRecoveryOtpAndResetPassword(email, otpCode, newPassword, new SupabaseClient.SimpleCallback() {
            @Override
            public void onSuccess() {
                callback.onSuccess();
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public void updateRecoveredSupabasePassword(
            String accessToken,
            String refreshToken,
            long expiresInSec,
            String newPassword,
            SimpleCallback callback
    ) {
        supabase.applyRecoverySession(accessToken, refreshToken, expiresInSec);
        supabase.updateCurrentUserPassword(newPassword, new SupabaseClient.SimpleCallback() {
            @Override
            public void onSuccess() {
                signOut();
                callback.onSuccess();
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public void resetPasswordLocally(String email, String newPassword, SimpleCallback callback) {
        if (supabase.isConfigured()) {
            supabase.updateCurrentUserPassword(newPassword, new SupabaseClient.SimpleCallback() {
                @Override
                public void onSuccess() {
                    callback.onSuccess();
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        User user = store.findUserByEmail(email);
        if (user == null) {
            store.postToMain(() -> callback.onError("No account found for this email address."));
            return;
        }
        store.updatePassword(user.getUid(), newPassword);
        store.postToMain(callback::onSuccess);
    }

    public void getCurrentUserProfile(UserCallback callback) {
        if (supabase.isConfigured()) {
            String uid = supabase.getCurrentUid();
            if (uid == null || uid.isEmpty()) {
                supabase.postToMain(() -> callback.onError("Not signed in"));
                return;
            }
            supabase.restGet("users?uid=eq." + SupabaseClient.encode(uid) + "&select=*", new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    if (rows.length() == 0) {
                        callback.onError("User profile not found");
                        return;
                    }
                    User user = SupabaseJsonMapper.jsonToUser(rows.optJSONObject(0));
                    store.cacheRemoteUser(user);
                    callback.onLoaded(user);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
            return;
        }

        User user = store.getCurrentUser();
        if (user != null) {
            store.postToMain(() -> callback.onLoaded(user));
        } else {
            store.postToMain(() -> callback.onError("Not signed in"));
        }
    }

    public void updateUserProfile(
            Context context,
            String fullName,
            String mobile,
            String city,
            String state,
            Uri newAvatarUri,
            SimpleCallback callback
    ) {
        if (supabase.isConfigured()) {
            String uid = supabase.getCurrentUid();
            if (uid == null || uid.isEmpty()) {
                supabase.postToMain(() -> callback.onError("Not signed in"));
                return;
            }
            if (newAvatarUri != null) {
                String path = "profiles/" + uid + "/avatar_" + System.currentTimeMillis() + ".jpg";
                supabase.uploadImage(context, newAvatarUri, path, new SupabaseClient.UploadCallback() {
                    @Override
                    public void onUploaded(String publicUrl) {
                        patchSupabaseProfile(uid, fullName, mobile, city, state, publicUrl, callback);
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                });
            } else {
                patchSupabaseProfile(uid, fullName, mobile, city, state, null, callback);
            }
            return;
        }

        User user = store.getCurrentUser();
        if (user == null) {
            store.postToMain(() -> callback.onError("Not signed in"));
            return;
        }

        if (newAvatarUri != null) {
            try {
                String localUrl = ImageUtils.saveCompressedImageLocally(
                        context, newAvatarUri, "profiles/" + user.getUid(), "avatar_" + System.currentTimeMillis() + ".jpg");
                user.setProfileImage(localUrl);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Invalid image file";
                store.postToMain(() -> callback.onError(msg));
                return;
            }
        }

        user.setFullName(fullName.trim());
        user.setMobile(mobile.trim());
        user.setCity(city);
        user.setState(state);
        store.persist();
        store.postToMain(callback::onSuccess);
    }

    private void patchSupabaseProfile(
            String uid,
            String fullName,
            String mobile,
            String city,
            String state,
            String avatarUrl,
            SimpleCallback callback
    ) {
        try {
            JSONObject updates = new JSONObject();
            updates.put("full_name", fullName.trim());
            updates.put("mobile", mobile.trim());
            updates.put("city", city);
            updates.put("state", state);
            if (avatarUrl != null) {
                updates.put("profile_image", avatarUrl);
            }
            supabase.restPatch("users?uid=eq." + SupabaseClient.encode(uid), updates, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    if (rows.length() > 0) {
                        store.cacheRemoteUser(SupabaseJsonMapper.jsonToUser(rows.optJSONObject(0)));
                    }
                    callback.onSuccess();
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
        } catch (Exception e) {
            callback.onError("Failed to update profile");
        }
    }

    public void signOut() {
        store.cacheRemoteUser(null);
        if (supabase.isConfigured()) {
            supabase.signOut();
        }
        store.setCurrentUid(null);
    }

    private static User buildNewUser(String uid, String fullName, String email, String mobile, String profileImageUrl) {
        User user = new User();
        user.setUid(uid);
        user.setFullName(fullName.trim());
        user.setEmail(email.trim().toLowerCase(Locale.ROOT));
        user.setMobile(mobile.trim());
        user.setProfileImage(profileImageUrl);
        user.setRole(Constants.ROLE_USER);
        user.setAccountStatus(Constants.STATUS_ACTIVE);
        user.setCity("All India");
        user.setState("All India");
        user.setCreatedAt(Timestamp.now());
        return user;
    }
}
