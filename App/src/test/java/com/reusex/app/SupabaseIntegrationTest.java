package com.reusex.app;

import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.Timestamp;
import com.reusex.app.repositories.ChatRepository;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class SupabaseIntegrationTest {

    @Test
    public void respectsBuildConfigAndOfflineToggle() {
        SupabaseClient client = SupabaseClient.getInstance();
        client.setForceOfflineForTesting(false);
        boolean hasKeys = !BuildConfig.SUPABASE_URL.trim().isEmpty()
                && !BuildConfig.SUPABASE_ANON_KEY.trim().isEmpty();
        assertEquals(hasKeys, client.isConfigured());
        if (hasKeys) {
            assertTrue(client.getBaseUrl().startsWith("https://"));
        }

        client.setForceOfflineForTesting(true);
        assertFalse(client.isConfigured());
        client.setForceOfflineForTesting(false);
    }

    @Test
    public void encodesPostgrestQueryValuesAndParsesTimestamps() {
        assertEquals("Home+Appliances", SupabaseClient.encode("Home Appliances"));
        Timestamp ts = SupabaseJsonMapper.parseTimestamp("2026-12-10T05:00:00.000Z");
        assertNotNull(ts);
        String formatted = SupabaseJsonMapper.formatTimestamp(ts);
        assertEquals("2026-12-10T05:00:00.000Z", formatted);
    }

    @Test
    public void buildsDeterministicChatIds() {
        assertEquals("a_b", ChatRepository.buildChatId("b", "a"));
        assertEquals("a_b", ChatRepository.buildChatId("a", "b"));
    }

    @Test
    public void parsesSupabaseRecoveryDeepLinkFragments() {
        String deepLink = "reusex://reset-password#access_token=tok_123&refresh_token=ref_456&expires_in=3600&type=recovery";
        Map<String, String> params = SupabaseClient.parseRecoveryParamsFromUrl(deepLink);
        assertEquals("tok_123", params.get("access_token"));
        assertEquals("ref_456", params.get("refresh_token"));
        assertEquals("3600", params.get("expires_in"));
        assertEquals("recovery", params.get("type"));

        String errLink = "reusex://reset-password#error=access_denied&error_description=Link+expired";
        Map<String, String> errParams = SupabaseClient.parseRecoveryParamsFromUrl(errLink);
        assertEquals("Link expired", errParams.get("error_description"));
    }
}
