package com.reusex.app.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.LocalListenerRegistration;
import com.reusex.app.databinding.ActivityChatBinding;
import com.reusex.app.databinding.ItemMessageReceivedBinding;
import com.reusex.app.databinding.ItemMessageSentBinding;
import com.reusex.app.models.Message;
import com.reusex.app.repositories.ChatRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class ChatActivity extends AppCompatActivity {

    private ActivityChatBinding binding;
    private final ChatRepository chatRepo = new ChatRepository();
    private final List<Message> messages = new ArrayList<>();
    private MessageAdapter adapter;
    private LocalListenerRegistration registration;

    private String chatId;
    private String otherUid;
    private String myUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        myUid = LocalDataStore.getInstance().getCurrentUid();
        chatId = getIntent().getStringExtra(Constants.EXTRA_CHAT_ID);
        otherUid = getIntent().getStringExtra(Constants.EXTRA_OTHER_USER_ID);
        String peerName = getIntent().getStringExtra(Constants.EXTRA_OTHER_USER_NAME);
        String topic = getIntent().getStringExtra(Constants.EXTRA_PRODUCT_TITLE);

        if (chatId == null || myUid == null) {
            finish();
            return;
        }

        binding.tvPeerName.setText(peerName != null ? peerName : "Chat");
        binding.tvProductTopic.setText(topic != null ? topic : "ReuseX Marketplace");
        binding.btnBack.setOnClickListener(v -> finish());

        LinearLayoutManager llm = new LinearLayoutManager(this);
        llm.setStackFromEnd(true);
        binding.rvMessages.setLayoutManager(llm);
        adapter = new MessageAdapter();
        binding.rvMessages.setAdapter(adapter);

        chatRepo.markChatAsRead(chatId, myUid);
        registration = chatRepo.listenToMessages(chatId, new ChatRepository.MessagesCallback() {
            @Override
            public void onUpdated(List<Message> updated) {
                messages.clear();
                messages.addAll(updated);
                adapter.notifyDataSetChanged();
                if (!messages.isEmpty()) {
                    binding.rvMessages.scrollToPosition(messages.size() - 1);
                }
                chatRepo.markChatAsRead(chatId, myUid);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(ChatActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnSend.setOnClickListener(v -> {
            String text = binding.etMessage.getText() != null ? binding.etMessage.getText().toString().trim() : "";
            if (!text.isEmpty()) {
                chatRepo.sendMessage(chatId, myUid, otherUid, text);
                binding.etMessage.setText("");
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (registration != null) registration.remove();
    }

    private class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int SENT = 1;
        private static final int RECEIVED = 2;

        @Override
        public int getItemViewType(int position) {
            return myUid.equals(messages.get(position).getSenderId()) ? SENT : RECEIVED;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == SENT) {
                return new SentVH(ItemMessageSentBinding.inflate(inflater, parent, false));
            }
            return new ReceivedVH(ItemMessageReceivedBinding.inflate(inflater, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Message m = messages.get(position);
            String time = DateUtils.formatChatTime(m.getTimestamp());
            if (holder instanceof SentVH) {
                ((SentVH) holder).binding.tvMessage.setText(m.getMessage());
                ((SentVH) holder).binding.tvTime.setText(time);
            } else if (holder instanceof ReceivedVH) {
                ((ReceivedVH) holder).binding.tvMessage.setText(m.getMessage());
                ((ReceivedVH) holder).binding.tvTime.setText(time);
            }
        }

        @Override
        public int getItemCount() { return messages.size(); }

        class SentVH extends RecyclerView.ViewHolder {
            final ItemMessageSentBinding binding;
            SentVH(ItemMessageSentBinding b) { super(b.getRoot()); this.binding = b; }
        }

        class ReceivedVH extends RecyclerView.ViewHolder {
            final ItemMessageReceivedBinding binding;
            ReceivedVH(ItemMessageReceivedBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
