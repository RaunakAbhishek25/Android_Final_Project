package com.reusex.app.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.reusex.app.BuildConfig;
import com.reusex.app.utils.ImageUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Lightweight OkHttp-based client for Supabase Auth (GoTrue), PostgREST, and Storage.
 */
public final class SupabaseClient {

    public static final String MEDIA_BUCKET = "reusex-media";
    public static final String PASSWORD_RESET_REDIRECT_URL = "reusex://reset-password";
    private static final String PREF_SESSION = "reusex_supabase_session";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_EXPIRES_AT = "expires_at";
    private static final String KEY_UID = "uid";
    private static final String KEY_EMAIL = "email";

    private static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");
    private static final MediaType JPEG_MEDIA_TYPE = MediaType.get("image/jpeg");

    public interface JsonArrayCallback {
        void onSuccess(JSONArray rows);
        void onError(String message);
    }

    public interface JsonObjectCallback {
        void onSuccess(JSONObject obj);
        void onError(String message);
    }

    public interface AuthResultCallback {
        void onSuccess(String uid, String email);
        void onError(String message);
    }

    public interface UploadCallback {
        void onUploaded(String publicUrl);
        void onError(String message);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(String message);
    }

    private static volatile SupabaseClient instance;

    private final SharedPreferences prefs;
    private final OkHttpClient http;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private volatile boolean forceOfflineForTesting = false;

    private SupabaseClient(Context context) {
        this.prefs = context != null
                ? context.getApplicationContext().getSharedPreferences(PREF_SESSION, Context.MODE_PRIVATE)
                : null;
        this.http = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .build();
        this.executor = Executors.newFixedThreadPool(4);

        Handler handler = null;
        try {
            Looper mainLooper = Looper.getMainLooper();
            if (mainLooper != null) {
                handler = new Handler(mainLooper);
            }
        } catch (RuntimeException ignored) {
        }
        this.mainHandler = handler;
    }

    public static void init(Context context) {
        if (instance == null) {
            synchronized (SupabaseClient.class) {
                if (instance == null) {
                    instance = new SupabaseClient(context);
                }
            }
        }
    }

    public static SupabaseClient getInstance() {
        if (instance == null) {
            synchronized (SupabaseClient.class) {
                if (instance == null) {
                    instance = new SupabaseClient(null);
                }
            }
        }
        return instance;
    }

    public void setForceOfflineForTesting(boolean forceOffline) {
        this.forceOfflineForTesting = forceOffline;
    }

    public boolean isConfigured() {
        if (forceOfflineForTesting) {
            return false;
        }
        String url = getBaseUrl();
        String key = getAnonKey();
        return !url.isEmpty() && !key.isEmpty() && url.startsWith("http");
    }

    public String getBaseUrl() {
        String raw = BuildConfig.SUPABASE_URL != null ? BuildConfig.SUPABASE_URL.trim() : "";
        while (raw.endsWith("/")) {
            raw = raw.substring(0, raw.length() - 1);
        }
        return raw;
    }

    public String getAnonKey() {
        return BuildConfig.SUPABASE_ANON_KEY != null ? BuildConfig.SUPABASE_ANON_KEY.trim() : "";
    }

    public synchronized String getCurrentUid() {
        return prefs != null ? prefs.getString(KEY_UID, null) : null;
    }

    public synchronized String getCurrentEmail() {
        return prefs != null ? prefs.getString(KEY_EMAIL, null) : null;
    }

    public synchronized String getAccessToken() {
        return prefs != null ? prefs.getString(KEY_ACCESS_TOKEN, null) : null;
    }

    public void postToMain(Runnable r) {
        if (mainHandler != null) {
            mainHandler.post(r);
        } else {
            r.run();
        }
    }

    public static String encode(String value) {
        if (value == null) return "";
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return value;
        }
    }

    // --- Auth (GoTrue) ---

    public void signUp(String email, String password, AuthResultCallback callback) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("email", email.trim());
                body.put("password", password);

                Request req = new Request.Builder()
                        .url(getBaseUrl() + "/auth/v1/signup")
                        .addHeader("apikey", getAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(body.toString(), JSON_MEDIA_TYPE))
                        .build();

                try (Response res = http.newCall(req).execute()) {
                    String raw = res.body() != null ? res.body().string() : "{}";
                    JSONObject json = new JSONObject(raw.isEmpty() ? "{}" : raw);
                    if (!res.isSuccessful()) {
                        String msg = extractError(json, "Registration failed (" + res.code() + ")");
                        postToMain(() -> callback.onError(msg));
                        return;
                    }
                    String accessToken = json.optString("access_token", "");
                    JSONObject userObj = json.optJSONObject("user");
                    if (userObj == null && json.has("id")) {
                        userObj = json;
                    }
                    String uid = userObj != null ? userObj.optString("id", "") : "";
                    String userEmail = userObj != null ? userObj.optString("email", email.trim()) : email.trim();

                    if (accessToken.isEmpty() || uid.isEmpty()) {
                        postToMain(() -> callback.onError(
                                "Account created! Please disable 'Confirm email' in Supabase Auth settings or verify your email first."
                        ));
                        return;
                    }

                    saveAuthSession(
                            accessToken,
                            json.optString("refresh_token", ""),
                            json.optLong("expires_at", 0L),
                            uid,
                            userEmail
                    );
                    postToMain(() -> callback.onSuccess(uid, userEmail));
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Registration failed";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    public void signIn(String email, String password, AuthResultCallback callback) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("email", email.trim());
                body.put("password", password);

                Request req = new Request.Builder()
                        .url(getBaseUrl() + "/auth/v1/token?grant_type=password")
                        .addHeader("apikey", getAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(body.toString(), JSON_MEDIA_TYPE))
                        .build();

                try (Response res = http.newCall(req).execute()) {
                    String raw = res.body() != null ? res.body().string() : "{}";
                    JSONObject json = new JSONObject(raw.isEmpty() ? "{}" : raw);
                    if (!res.isSuccessful()) {
                        String msg = extractError(json, "Invalid email or password");
                        postToMain(() -> callback.onError(msg));
                        return;
                    }
                    String accessToken = json.optString("access_token", "");
                    JSONObject userObj = json.optJSONObject("user");
                    String uid = userObj != null ? userObj.optString("id", "") : "";
                    String userEmail = userObj != null ? userObj.optString("email", email.trim()) : email.trim();

                    if (accessToken.isEmpty() || uid.isEmpty()) {
                        postToMain(() -> callback.onError("Authentication failed."));
                        return;
                    }

                    saveAuthSession(
                            accessToken,
                            json.optString("refresh_token", ""),
                            json.optLong("expires_at", 0L),
                            uid,
                            userEmail
                    );
                    postToMain(() -> callback.onSuccess(uid, userEmail));
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Authentication failed";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    public void sendPasswordResetEmail(String email, SimpleCallback callback) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("email", email.trim());

                String recoverUrl = getBaseUrl()
                        + "/auth/v1/recover?redirect_to="
                        + encode(PASSWORD_RESET_REDIRECT_URL);

                Request req = new Request.Builder()
                        .url(recoverUrl)
                        .addHeader("apikey", getAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(body.toString(), JSON_MEDIA_TYPE))
                        .build();

                try (Response res = http.newCall(req).execute()) {
                    if (!res.isSuccessful()) {
                        String raw = res.body() != null ? res.body().string() : "{}";
                        JSONObject json = new JSONObject(raw.isEmpty() ? "{}" : raw);
                        String msg = extractError(json, "Unable to send reset email");
                        postToMain(() -> callback.onError(msg));
                        return;
                    }
                    postToMain(callback::onSuccess);
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Unable to send reset email";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    /**
     * Verifies a 6-digit recovery OTP from Supabase email and immediately updates the password.
     */
    public void verifyRecoveryOtpAndResetPassword(
            String email,
            String otpCode,
            String newPassword,
            SimpleCallback callback
    ) {
        executor.execute(() -> {
            try {
                JSONObject verifyBody = new JSONObject();
                verifyBody.put("type", "recovery");
                verifyBody.put("email", email.trim());
                verifyBody.put("token", otpCode.trim());

                Request verifyReq = new Request.Builder()
                        .url(getBaseUrl() + "/auth/v1/verify")
                        .addHeader("apikey", getAnonKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(verifyBody.toString(), JSON_MEDIA_TYPE))
                        .build();

                String accessToken;
                try (Response res = http.newCall(verifyReq).execute()) {
                    String raw = res.body() != null ? res.body().string() : "{}";
                    JSONObject json = new JSONObject(raw.isEmpty() ? "{}" : raw);
                    if (!res.isSuccessful()) {
                        String msg = extractError(json, "Invalid or expired recovery code");
                        postToMain(() -> callback.onError(msg));
                        return;
                    }
                    accessToken = json.optString("access_token", "");
                    if (accessToken.isEmpty()) {
                        postToMain(() -> callback.onError("Invalid or expired recovery code"));
                        return;
                    }
                }

                updatePasswordWithTokenBlocking(accessToken, newPassword, callback);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Unable to verify recovery code";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    public synchronized void applyRecoverySession(String accessToken, String refreshToken, long expiresInSeconds) {
        long expiresAt = expiresInSeconds > 0
                ? (System.currentTimeMillis() / 1000L) + expiresInSeconds
                : 0L;
        saveAuthSession(accessToken, refreshToken != null ? refreshToken : "", expiresAt, "", "");
    }

    public static Map<String, String> parseRecoveryParams(Uri uri) {
        if (uri == null) return new HashMap<>();
        return parseRecoveryParamsFromUrl(uri.toString());
    }

    /**
     * Extracts query and fragment parameters from a Supabase recovery redirect URL.
     */
    public static Map<String, String> parseRecoveryParamsFromUrl(String rawUrl) {
        Map<String, String> params = new HashMap<>();
        if (rawUrl == null || rawUrl.trim().isEmpty()) return params;
        String trimmed = rawUrl.trim();
        int hashIdx = trimmed.indexOf('#');
        String beforeHash = hashIdx >= 0 ? trimmed.substring(0, hashIdx) : trimmed;
        String fragment = hashIdx >= 0 ? trimmed.substring(hashIdx + 1) : "";

        int queryIdx = beforeHash.indexOf('?');
        String query = queryIdx >= 0 ? beforeHash.substring(queryIdx + 1) : "";

        parseKeyValuePairs(query, params);
        parseKeyValuePairs(fragment, params);
        return params;
    }

    private static void parseKeyValuePairs(String rawSegment, Map<String, String> out) {
        if (rawSegment == null || rawSegment.isEmpty()) return;
        String[] pairs = rawSegment.split("&");
        for (String pair : pairs) {
            if (pair == null || pair.isEmpty()) continue;
            int eqIdx = pair.indexOf('=');
            String key = eqIdx >= 0 ? pair.substring(0, eqIdx) : pair;
            String value = eqIdx >= 0 ? pair.substring(eqIdx + 1) : "";
            try {
                key = URLDecoder.decode(key, StandardCharsets.UTF_8.name());
                value = URLDecoder.decode(value, StandardCharsets.UTF_8.name());
            } catch (Exception ignored) {
            }
            if (!key.isEmpty()) {
                out.put(key, value);
            }
        }
    }

    public void updateCurrentUserPassword(String newPassword, SimpleCallback callback) {
        executor.execute(() -> {
            ensureValidTokenBlocking();
            String token = getAccessToken();
            if (token == null || token.isEmpty()) {
                postToMain(() -> callback.onError("Please sign in again."));
                return;
            }
            updatePasswordWithTokenBlocking(token, newPassword, callback);
        });
    }

    private void updatePasswordWithTokenBlocking(String token, String newPassword, SimpleCallback callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("password", newPassword);

            Request req = new Request.Builder()
                    .url(getBaseUrl() + "/auth/v1/user")
                    .addHeader("apikey", getAnonKey())
                    .addHeader("Authorization", "Bearer " + token)
                    .addHeader("Content-Type", "application/json")
                    .put(RequestBody.create(body.toString(), JSON_MEDIA_TYPE))
                    .build();

            try (Response res = http.newCall(req).execute()) {
                if (!res.isSuccessful()) {
                    String raw = res.body() != null ? res.body().string() : "{}";
                    JSONObject json = new JSONObject(raw.isEmpty() ? "{}" : raw);
                    String msg = extractError(json, "Failed to update password");
                    postToMain(() -> callback.onError(msg));
                    return;
                }
                postToMain(callback::onSuccess);
            }
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "Failed to update password";
            postToMain(() -> callback.onError(msg));
        }
    }

    public void signOut() {
        String token = getAccessToken();
        clearAuthSession();
        if (token != null && !token.isEmpty() && isConfigured()) {
            executor.execute(() -> {
                try {
                    Request req = new Request.Builder()
                            .url(getBaseUrl() + "/auth/v1/logout")
                            .addHeader("apikey", getAnonKey())
                            .addHeader("Authorization", "Bearer " + token)
                            .post(RequestBody.create("{}", JSON_MEDIA_TYPE))
                            .build();
                    try (Response ignored = http.newCall(req).execute()) {}
                } catch (Exception ignored) {
                }
            });
        }
    }

    // --- PostgREST Helpers ---

    public void restGet(String tableAndQuery, JsonArrayCallback callback) {
        executor.execute(() -> {
            try {
                ensureValidTokenBlocking();
                Request req = buildRestRequest(tableAndQuery)
                        .get()
                        .build();
                executeArrayRequest(req, callback);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Network request failed";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    public void restPost(String table, JSONObject payload, boolean upsert, JsonArrayCallback callback) {
        executor.execute(() -> {
            try {
                ensureValidTokenBlocking();
                String prefer = upsert
                        ? "return=representation,resolution=merge-duplicates"
                        : "return=representation";
                Request req = buildRestRequest(table)
                        .addHeader("Prefer", prefer)
                        .post(RequestBody.create(payload.toString(), JSON_MEDIA_TYPE))
                        .build();
                executeArrayRequest(req, callback);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Failed to save record";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    public void restPatch(String tableAndQuery, JSONObject updates, JsonArrayCallback callback) {
        executor.execute(() -> {
            try {
                ensureValidTokenBlocking();
                Request req = buildRestRequest(tableAndQuery)
                        .addHeader("Prefer", "return=representation")
                        .patch(RequestBody.create(updates.toString(), JSON_MEDIA_TYPE))
                        .build();
                executeArrayRequest(req, callback);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Failed to update record";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    public void restDelete(String tableAndQuery, SimpleCallback callback) {
        executor.execute(() -> {
            try {
                ensureValidTokenBlocking();
                Request req = buildRestRequest(tableAndQuery)
                        .delete()
                        .build();
                try (Response res = http.newCall(req).execute()) {
                    if (!res.isSuccessful()) {
                        String raw = res.body() != null ? res.body().string() : "{}";
                        String msg = extractErrorFromRaw(raw, "Delete failed (" + res.code() + ")");
                        postToMain(() -> callback.onError(msg));
                        return;
                    }
                    postToMain(callback::onSuccess);
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Delete failed";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    /**
     * Calls a PostgreSQL RPC function under /rest/v1/rpc/<functionName>.
     */
    public void rpcPost(String functionName, JSONObject params, SimpleCallback callback) {
        executor.execute(() -> {
            try {
                ensureValidTokenBlocking();
                Request req = buildRestRequest("rpc/" + functionName)
                        .post(RequestBody.create(params != null ? params.toString() : "{}", JSON_MEDIA_TYPE))
                        .build();
                try (Response res = http.newCall(req).execute()) {
                    if (!res.isSuccessful()) {
                        String raw = res.body() != null ? res.body().string() : "{}";
                        String msg = extractErrorFromRaw(raw, "RPC failed (" + res.code() + ")");
                        if (callback != null) postToMain(() -> callback.onError(msg));
                        return;
                    }
                    if (callback != null) postToMain(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    String msg = e.getMessage() != null ? e.getMessage() : "RPC failed";
                    postToMain(() -> callback.onError(msg));
                }
            }
        });
    }

    // --- Supabase Storage ---

    public void uploadImage(Context context, Uri uri, String storagePath, UploadCallback callback) {
        executor.execute(() -> {
            try {
                ensureValidTokenBlocking();
                byte[] bytes = ImageUtils.compressImage(context, uri);
                String cleanPath = storagePath.startsWith("/") ? storagePath.substring(1) : storagePath;
                String uploadUrl = getBaseUrl() + "/storage/v1/object/" + MEDIA_BUCKET + "/" + cleanPath;
                Request.Builder builder = new Request.Builder()
                        .url(uploadUrl);
                addAuthHeaders(builder);
                Request req = builder
                        .addHeader("x-upsert", "true")
                        .addHeader("Content-Type", "image/jpeg")
                        .post(RequestBody.create(bytes, JPEG_MEDIA_TYPE))
                        .build();

                try (Response res = http.newCall(req).execute()) {
                    if (!res.isSuccessful()) {
                        String raw = res.body() != null ? res.body().string() : "{}";
                        String msg = extractErrorFromRaw(raw, "Image upload failed (" + res.code() + ")");
                        postToMain(() -> callback.onError(msg));
                        return;
                    }
                    String publicUrl = getBaseUrl() + "/storage/v1/object/public/" + MEDIA_BUCKET + "/" + cleanPath;
                    postToMain(() -> callback.onUploaded(publicUrl));
                }
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Image upload failed";
                postToMain(() -> callback.onError(msg));
            }
        });
    }

    // --- Internal Helpers ---

    private Request.Builder buildRestRequest(String tableAndQuery) {
        Request.Builder builder = new Request.Builder()
                .url(getBaseUrl() + "/rest/v1/" + tableAndQuery)
                .addHeader("Content-Type", "application/json");
        addAuthHeaders(builder);
        return builder;
    }

    /**
     * Attaches the project API key and, when available (or when using a legacy JWT anon key),
     * the Bearer token. Modern sb_publishable_ keys must not be sent as Bearer JWTs.
     */
    private void addAuthHeaders(Request.Builder builder) {
        String apiKey = getAnonKey();
        builder.addHeader("apikey", apiKey);
        String accessToken = getAccessToken();
        if (accessToken != null && !accessToken.isEmpty()) {
            builder.addHeader("Authorization", "Bearer " + accessToken);
        } else if (apiKey.startsWith("eyJ")) {
            builder.addHeader("Authorization", "Bearer " + apiKey);
        }
    }

    private void executeArrayRequest(Request req, JsonArrayCallback callback) throws IOException {
        try (Response res = http.newCall(req).execute()) {
            String raw = res.body() != null ? res.body().string() : "[]";
            if (!res.isSuccessful()) {
                String msg = extractErrorFromRaw(raw, "Server error (" + res.code() + ")");
                postToMain(() -> callback.onError(msg));
                return;
            }
            String trimmed = raw.trim();
            JSONArray arr;
            try {
                if (trimmed.startsWith("[")) {
                    arr = new JSONArray(trimmed);
                } else if (trimmed.startsWith("{")) {
                    arr = new JSONArray().put(new JSONObject(trimmed));
                } else {
                    arr = new JSONArray();
                }
            } catch (Exception e) {
                postToMain(() -> callback.onError("Invalid server response"));
                return;
            }
            JSONArray finalArr = arr;
            postToMain(() -> callback.onSuccess(finalArr));
        }
    }

    public synchronized boolean ensureValidTokenBlocking() {
        if (prefs == null) return false;
        String accessToken = prefs.getString(KEY_ACCESS_TOKEN, null);
        String refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null);
        long expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L);

        if (accessToken == null || accessToken.isEmpty()) {
            return false;
        }
        long nowSec = System.currentTimeMillis() / 1000L;
        if (expiresAt > 0 && nowSec < expiresAt - 60) {
            return true;
        }
        if (refreshToken == null || refreshToken.isEmpty()) {
            return true;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("refresh_token", refreshToken);
            Request req = new Request.Builder()
                    .url(getBaseUrl() + "/auth/v1/token?grant_type=refresh_token")
                    .addHeader("apikey", getAnonKey())
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(body.toString(), JSON_MEDIA_TYPE))
                    .build();

            try (Response res = http.newCall(req).execute()) {
                if (!res.isSuccessful()) {
                    clearAuthSession();
                    return false;
                }
                String raw = res.body() != null ? res.body().string() : "{}";
                JSONObject json = new JSONObject(raw.isEmpty() ? "{}" : raw);
                String newAccess = json.optString("access_token", "");
                if (newAccess.isEmpty()) {
                    clearAuthSession();
                    return false;
                }
                JSONObject userObj = json.optJSONObject("user");
                String uid = userObj != null ? userObj.optString("id", getCurrentUid()) : getCurrentUid();
                String email = userObj != null ? userObj.optString("email", getCurrentEmail()) : getCurrentEmail();
                saveAuthSession(
                        newAccess,
                        json.optString("refresh_token", refreshToken),
                        json.optLong("expires_at", 0L),
                        uid,
                        email
                );
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }

    private synchronized void saveAuthSession(String access, String refresh, long expiresAt, String uid, String email) {
        if (prefs == null) return;
        long effectiveExpiry = expiresAt > 0 ? expiresAt : (System.currentTimeMillis() / 1000L) + 3500L;
        prefs.edit()
                .putString(KEY_ACCESS_TOKEN, access)
                .putString(KEY_REFRESH_TOKEN, refresh)
                .putLong(KEY_EXPIRES_AT, effectiveExpiry)
                .putString(KEY_UID, uid)
                .putString(KEY_EMAIL, email)
                .apply();
    }

    public synchronized void clearAuthSession() {
        if (prefs == null) return;
        prefs.edit().clear().apply();
    }

    private static String extractErrorFromRaw(String raw, String fallback) {
        try {
            if (raw != null && raw.trim().startsWith("{")) {
                return extractError(new JSONObject(raw), fallback);
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static String extractError(JSONObject json, String fallback) {
        if (json == null) return fallback;
        String msg = json.optString("msg", "");
        if (msg.isEmpty()) msg = json.optString("error_description", "");
        if (msg.isEmpty()) msg = json.optString("message", "");
        if (msg.isEmpty()) msg = json.optString("error", "");
        return msg.isEmpty() ? fallback : msg;
    }
}
