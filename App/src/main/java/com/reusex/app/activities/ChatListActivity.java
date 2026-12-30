package com.reusex.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.LocalListenerRegistration;
import com.reusex.app.databinding.ActivityChatListBinding;
import com.reusex.app.databinding.ItemChatThreadBinding;
import com.reusex.app.models.Chat;
import com.reusex.app.repositories.ChatRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ChatListActivity extends AppCompatActivity {

    private ActivityChatListBinding binding;
    private final ChatRepository chatRepo = new ChatRepository();
    private final List<Chat> chatList = new ArrayList<>();
    private ChatThreadAdapter adapter;
    private LocalListenerRegistration registration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvChats.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatThreadAdapter();
        binding.rvChats.setAdapter(adapter);

        String myUid = LocalDataStore.getInstance().getCurrentUid();
        if (myUid == null) {
            finish();
            return;
        }

        registration = chatRepo.listenToMyChats(myUid, new ChatRepository.ChatListCallback() {
            @Override
            public void onUpdated(List<Chat> chats) {
                chatList.clear();
                chatList.addAll(chats);
                adapter.notifyDataSetChanged();
                binding.tvEmpty.setVisibility(chatList.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(ChatListActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (registration != null) registration.remove();
    }

    private class ChatThreadAdapter extends RecyclerView.Adapter<ChatThreadAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemChatThreadBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Chat c = chatList.get(position);
            String myUid = LocalDataStore.getInstance().getCurrentUid();

            String otherUid = "";
            for (String p : c.getParticipants()) {
                if (!p.equals(myUid)) {
                    otherUid = p;
                    break;
                }
            }
            Map<String, String> names = c.getParticipantNames();
            String peerName = names.containsKey(otherUid) ? names.get(otherUid) : "ReuseX Member";
            holder.binding.tvPeerName.setText(peerName);
            holder.binding.tvProductTopic.setText(c.getProductTitle() != null ? c.getProductTitle() : "Marketplace Inquiry");
            holder.binding.tvLastMessage.setText(c.getLastMessage() != null && !c.getLastMessage().isEmpty()
                    ? c.getLastMessage() : "Tap to start chatting");
            holder.binding.tvTime.setText(DateUtils.formatRelativeTime(c.getUpdatedAt()));

            Long unread = myUid != null ? c.getUnreadCounts().get(myUid) : 0L;
            if (unread != null && unread > 0) {
                holder.binding.tvUnreadBadge.setVisibility(View.VISIBLE);
                holder.binding.tvUnreadBadge.setText(String.valueOf(unread));
            } else {
                holder.binding.tvUnreadBadge.setVisibility(View.GONE);
            }

            final String targetUid = otherUid;
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(ChatListActivity.this, ChatActivity.class);
                intent.putExtra(Constants.EXTRA_CHAT_ID, c.getChatId());
                intent.putExtra(Constants.EXTRA_OTHER_USER_ID, targetUid);
                intent.putExtra(Constants.EXTRA_OTHER_USER_NAME, peerName);
                intent.putExtra(Constants.EXTRA_PRODUCT_TITLE, c.getProductTitle());
                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() { return chatList.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemChatThreadBinding binding;
            VH(ItemChatThreadBinding b) {
                super(b.getRoot());
                this.binding = b;
            }
        }
    }
}
