package com.reusex.app.repositories;

import android.os.Handler;
import android.os.Looper;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.LocalListenerRegistration;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.Chat;
import com.reusex.app.models.Message;
import com.reusex.app.models.Timestamp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class ChatRepository {

    public interface ChatListCallback {
        void onUpdated(List<Chat> chats);
        void onError(String message);
    }

    public interface MessagesCallback {
        void onUpdated(List<Message> messages);
        void onError(String message);
    }

    public interface ChatInitCallback {
        void onReady(String chatId);
        void onError(String message);
    }

    private static final long POLL_INTERVAL_MS = 3000L;

    private final LocalDataStore store = LocalDataStore.getInstance();
    private final SupabaseClient supabase = SupabaseClient.getInstance();

    public static String buildChatId(String uid1, String uid2) {
        List<String> pair = Arrays.asList(uid1, uid2);
        Collections.sort(pair);
        return pair.get(0) + "_" + pair.get(1);
    }

    public void getOrCreateChat(
            String myUid,
            String myName,
            String otherUid,
            String otherName,
            String productId,
            String productTitle,
            ChatInitCallback callback
    ) {
        String chatId = buildChatId(myUid, otherUid);

        if (supabase.isConfigured()) {
            supabase.restGet("chats?chat_id=eq." + SupabaseClient.encode(chatId) + "&select=chat_id",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (rows.length() > 0) {
                                callback.onReady(chatId);
                                return;
                            }
                            Chat chat = buildNewChat(chatId, myUid, myName, otherUid, otherName, productId, productTitle);
                            try {
                                JSONObject payload = SupabaseJsonMapper.chatToJson(chat);
                                supabase.restPost("chats", payload, true, new SupabaseClient.JsonArrayCallback() {
                                    @Override
                                    public void onSuccess(JSONArray r) {
                                        callback.onReady(chatId);
                                    }

                                    @Override
                                    public void onError(String message) {
                                        callback.onError(message);
                                    }
                                });
                            } catch (Exception e) {
                                callback.onError("Unable to start chat");
                            }
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        Chat existing = store.findChatById(chatId);
        if (existing != null) {
            store.postToMain(() -> callback.onReady(chatId));
            return;
        }

        Chat chat = buildNewChat(chatId, myUid, myName, otherUid, otherName, productId, productTitle);
        store.addChat(chat);
        store.postToMain(() -> callback.onReady(chatId));
    }

    private Chat buildNewChat(
            String chatId,
            String myUid,
            String myName,
            String otherUid,
            String otherName,
            String productId,
            String productTitle
    ) {
        Chat chat = new Chat();
        chat.setChatId(chatId);
        chat.setParticipants(Arrays.asList(myUid, otherUid));
        Map<String, String> names = new HashMap<>();
        names.put(myUid, myName != null ? myName : "Buyer");
        names.put(otherUid, otherName != null ? otherName : "Seller");
        chat.setParticipantNames(names);
        chat.setProductId(productId);
        chat.setProductTitle(productTitle);
        chat.setLastMessage("");
        chat.setLastSenderId(myUid);
        Map<String, Long> unread = new HashMap<>();
        unread.put(myUid, 0L);
        unread.put(otherUid, 0L);
        chat.setUnreadCounts(unread);
        chat.setUpdatedAt(Timestamp.now());
        return chat;
    }

    public LocalListenerRegistration listenToMyChats(String uid, ChatListCallback callback) {
        if (supabase.isConfigured()) {
            AtomicBoolean active = new AtomicBoolean(true);
            Handler handler = new Handler(Looper.getMainLooper());
            String query = "chats?participants=cs." + SupabaseClient.encode("[\"" + uid + "\"]") + "&order=updated_at.desc";

            Runnable poll = new Runnable() {
                @Override
                public void run() {
                    if (!active.get()) return;
                    supabase.restGet(query, new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (!active.get()) return;
                            List<Chat> list = new ArrayList<>();
                            for (int i = 0; i < rows.length(); i++) {
                                list.add(SupabaseJsonMapper.jsonToChat(rows.optJSONObject(i)));
                            }
                            callback.onUpdated(list);
                            if (active.get()) handler.postDelayed(pollRunnable(), POLL_INTERVAL_MS);
                        }

                        @Override
                        public void onError(String message) {
                            if (!active.get()) return;
                            callback.onError(message);
                            if (active.get()) handler.postDelayed(pollRunnable(), POLL_INTERVAL_MS);
                        }

                        private Runnable pollRunnable() {
                            return ChatRepository.this != null ? thisRunnable() : null;
                        }

                        private Runnable thisRunnable() {
                            return pollRef[0];
                        }
                    });
                }

                private final Runnable[] pollRef = {this};
            };

            handler.post(poll);
            return () -> {
                active.set(false);
                handler.removeCallbacksAndMessages(null);
            };
        }

        return store.registerChatListListener(() -> callback.onUpdated(store.getChatsForUser(uid)));
    }

    public LocalListenerRegistration listenToMessages(String chatId, MessagesCallback callback) {
        if (supabase.isConfigured()) {
            AtomicBoolean active = new AtomicBoolean(true);
            Handler handler = new Handler(Looper.getMainLooper());
            String query = "messages?chat_id=eq." + SupabaseClient.encode(chatId) + "&order=timestamp.asc";

            Runnable[] holder = new Runnable[1];
            holder[0] = () -> {
                if (!active.get()) return;
                supabase.restGet(query, new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        if (!active.get()) return;
                        List<Message> list = new ArrayList<>();
                        for (int i = 0; i < rows.length(); i++) {
                            list.add(SupabaseJsonMapper.jsonToMessage(rows.optJSONObject(i)));
                        }
                        callback.onUpdated(list);
                        if (active.get()) handler.postDelayed(holder[0], POLL_INTERVAL_MS);
                    }

                    @Override
                    public void onError(String message) {
                        if (!active.get()) return;
                        callback.onError(message);
                        if (active.get()) handler.postDelayed(holder[0], POLL_INTERVAL_MS);
                    }
                });
            };

            handler.post(holder[0]);
            return () -> {
                active.set(false);
                handler.removeCallbacksAndMessages(null);
            };
        }

        return store.registerMessageListener(chatId, () -> callback.onUpdated(store.getMessages(chatId)));
    }

    public void sendMessage(String chatId, String senderId, String recipientId, String text) {
        if (text == null || text.trim().isEmpty()) return;
        String cleanText = text.trim();

        if (supabase.isConfigured()) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("chat_id", chatId);
                payload.put("sender_id", senderId);
                payload.put("message", cleanText);
                supabase.restPost("messages", payload, false, new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        updateSupabaseChatSummary(chatId, senderId, recipientId, cleanText);
                    }

                    @Override
                    public void onError(String message) {}
                });
            } catch (Exception ignored) {
            }
            return;
        }

        Message msg = new Message();
        msg.setMessageId(store.generateId("msg"));
        msg.setSenderId(senderId);
        msg.setMessage(cleanText);
        msg.setTimestamp(Timestamp.now());

        store.addMessage(chatId, msg, recipientId);
    }

    private void updateSupabaseChatSummary(String chatId, String senderId, String recipientId, String lastMsg) {
        supabase.restGet("chats?chat_id=eq." + SupabaseClient.encode(chatId) + "&select=unread_counts",
                new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        try {
                            JSONObject unread = rows.length() > 0 && rows.optJSONObject(0).optJSONObject("unread_counts") != null
                                    ? rows.optJSONObject(0).optJSONObject("unread_counts")
                                    : new JSONObject();
                            unread.put(senderId, 0L);
                            if (recipientId != null && !recipientId.isEmpty()) {
                                unread.put(recipientId, unread.optLong(recipientId, 0L) + 1L);
                            }

                            JSONObject updates = new JSONObject();
                            updates.put("last_message", lastMsg);
                            updates.put("last_sender_id", senderId);
                            updates.put("updated_at", SupabaseJsonMapper.formatTimestamp(Timestamp.now()));
                            updates.put("unread_counts", unread);
                            supabase.restPatch("chats?chat_id=eq." + SupabaseClient.encode(chatId),
                                    updates, new SupabaseClient.JsonArrayCallback() {
                                        @Override public void onSuccess(JSONArray r) {}
                                        @Override public void onError(String message) {}
                                    });
                        } catch (Exception ignored) {
                        }
                    }

                    @Override
                    public void onError(String message) {}
                });
    }

    public void markChatAsRead(String chatId, String myUid) {
        if (chatId == null || myUid == null) return;
        if (supabase.isConfigured()) {
            supabase.restGet("chats?chat_id=eq." + SupabaseClient.encode(chatId) + "&select=unread_counts",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (rows.length() == 0) return;
                            try {
                                JSONObject unread = rows.optJSONObject(0).optJSONObject("unread_counts");
                                if (unread == null) unread = new JSONObject();
                                unread.put(myUid, 0L);
                                JSONObject updates = new JSONObject();
                                updates.put("unread_counts", unread);
                                supabase.restPatch("chats?chat_id=eq." + SupabaseClient.encode(chatId),
                                        updates, new SupabaseClient.JsonArrayCallback() {
                                            @Override public void onSuccess(JSONArray r) {}
                                            @Override public void onError(String message) {}
                                        });
                            } catch (Exception ignored) {
                            }
                        }

                        @Override
                        public void onError(String message) {}
                    });
            return;
        }
        store.markChatAsRead(chatId, myUid);
    }
}
