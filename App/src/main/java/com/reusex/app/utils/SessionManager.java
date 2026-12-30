package com.reusex.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Stores non-sensitive UI preferences (onboarding completion, selected location, notifications).
 * Never stores passwords or authoritative authorization roles.
 */
public class SessionManager {

    private static final String PREF_NAME = "reusex_prefs";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";
    private static final String KEY_SELECTED_CITY = "selected_city";
    private static final String KEY_SELECTED_STATE = "selected_state";
    private static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isOnboardingDone() {
        return prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public void setOnboardingDone(boolean done) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply();
    }

    public String getSelectedLocationLabel() {
        String city = prefs.getString(KEY_SELECTED_CITY, "All India");
        return city == null || city.isEmpty() ? "All India" : city;
    }

    public String getSelectedCity() {
        return prefs.getString(KEY_SELECTED_CITY, "All India");
    }

    public String getSelectedState() {
        return prefs.getString(KEY_SELECTED_STATE, "All India");
    }

    public void setLocation(String city, String state) {
        prefs.edit()
                .putString(KEY_SELECTED_CITY, city != null ? city : "All India")
                .putString(KEY_SELECTED_STATE, state != null ? state : "All India")
                .apply();
    }

    public boolean isNotificationsEnabled() {
        return prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true);
    }

    public void setNotificationsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply();
    }
}
