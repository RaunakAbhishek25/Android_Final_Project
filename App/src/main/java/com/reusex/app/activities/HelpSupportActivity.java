package com.reusex.app.activities;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.chip.Chip;
import com.reusex.app.R;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ActivityHelpSupportBinding;
import com.reusex.app.models.Report;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.DateUtils;

import java.util.List;

public class HelpSupportActivity extends AppCompatActivity {

    private static final String SUPPORT_EMAIL = "raunakabhishek794@gmail.com";

    private ActivityHelpSupportBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private String selectedTopic = "Order Issue";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHelpSupportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnEmailSupport.setOnClickListener(v -> openSupportEmail());

        setupTopicChips();
        setupFaqs();
        binding.btnSubmitTicket.setOnClickListener(v -> submitSupportTicket());
        loadMySupportTickets();
    }

    private void setupTopicChips() {
        String[] topics = {"Order Issue", "Listing Help", "Donation Help", "Account / Password", "Bug / Other"};
        for (int i = 0; i < topics.length; i++) {
            String topic = topics[i];
            Chip chip = new Chip(this);
            chip.setText(topic);
            chip.setCheckable(true);
            chip.setChecked(i == 0);
            chip.setOnClickListener(v -> selectedTopic = topic);
            binding.chipGroupTopics.addView(chip);
        }
    }

    private void submitSupportTicket() {
        String uid = LocalDataStore.getInstance().getCurrentUid();
        if (uid == null || uid.isEmpty()) {
            Toast.makeText(this, "Please sign in to submit a support ticket.", Toast.LENGTH_SHORT).show();
            return;
        }

        String message = binding.etSupportMessage.getText() != null
                ? binding.etSupportMessage.getText().toString().trim() : "";
        binding.tilSupportMessage.setError(null);
        if (message.length() < 10) {
            binding.tilSupportMessage.setError("Please describe your issue (at least 10 characters)");
            return;
        }

        Report ticket = new Report();
        ticket.setReporterId(uid);
        ticket.setReportedUserId("ADMIN_SUPPORT");
        ticket.setProductId("SUPPORT");
        ticket.setProductName("Support: " + selectedTopic);
        ticket.setReason("[" + selectedTopic + "] " + message);

        binding.progressTicket.setVisibility(View.VISIBLE);
        binding.btnSubmitTicket.setEnabled(false);
        productRepo.submitReport(ticket, new ProductRepository.ActionCallback() {
            @Override
            public void onSuccess(String msg) {
                binding.progressTicket.setVisibility(View.GONE);
                binding.btnSubmitTicket.setEnabled(true);
                binding.etSupportMessage.setText("");
                Toast.makeText(HelpSupportActivity.this,
                        "Support ticket submitted to ReuseX Admin!",
                        Toast.LENGTH_LONG).show();
                loadMySupportTickets();
            }

            @Override
            public void onError(String error) {
                binding.progressTicket.setVisibility(View.GONE);
                binding.btnSubmitTicket.setEnabled(true);
                Toast.makeText(HelpSupportActivity.this, error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadMySupportTickets() {
        String uid = LocalDataStore.getInstance().getCurrentUid();
        productRepo.fetchSupportTickets(uid, this::renderSupportTickets);
    }

    private void renderSupportTickets(List<Report> tickets) {
        binding.ticketsContainer.removeAllViews();
        if (tickets == null || tickets.isEmpty()) {
            binding.cardMyTickets.setVisibility(View.GONE);
            return;
        }
        binding.cardMyTickets.setVisibility(View.VISIBLE);
        int limit = Math.min(5, tickets.size());
        for (int i = 0; i < limit; i++) {
            Report t = tickets.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, 8, 0, 10);

            TextView header = new TextView(this);
            header.setText((t.getProductName() != null && !t.getProductName().isEmpty()
                    ? t.getProductName() : "Support Ticket")
                    + "  •  " + t.getStatus());
            header.setTextSize(13f);
            header.setTypeface(null, android.graphics.Typeface.BOLD);
            int statusColor = Constants.REPORT_RESOLVED.equals(t.getStatus())
                    ? ContextCompat.getColor(this, R.color.dark_green)
                    : ContextCompat.getColor(this, R.color.warning_amber);
            header.setTextColor(statusColor);

            TextView body = new TextView(this);
            body.setText(t.getReason() + "\n" + DateUtils.formatDateTime(t.getCreatedAt()));
            body.setTextSize(12f);
            body.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

            row.addView(header);
            row.addView(body);
            binding.ticketsContainer.addView(row);
        }
    }

    private void setupFaqs() {
        String[][] faqs = {
                {
                        "1. How do new Sell listings go live?",
                        "New listings are published immediately on ReuseX and appear under Recently Added. Admins can feature top listings and remove any reported or policy-violating items."
                },
                {
                        "2. How do FREE (₹0) Donations & Requests work?",
                        "All items in the Donations Corner are 100% FREE (₹0). Tap 'Request This Item (FREE)' on any listing, and track Received / My Requests under Donations → Requests. When a donor accepts a request, the item is marked CLAIMED."
                },
                {
                        "3. How do Order Tracking & Seller Ratings work?",
                        "Go to Profile → My Orders to track your order across Pending, Confirmed, Processing, Shipped, and Delivered. Once Delivered, buyers can submit a 1–5 star seller review."
                },
                {
                        "4. How can I reset a forgotten password?",
                        "On the Sign In screen, tap 'Forgot Password?' and enter your email. Tap the reset link sent to your inbox (or paste the reset link/code) to set a new password directly in the app."
                },
                {
                        "5. Safety & Currency Guidelines",
                        "All ReuseX prices are strictly in Indian Rupees (₹ INR). Use in-app Chat before meeting, verify item condition at pickup, and report suspicious listings from Product Details."
                }
        };

        for (String[] item : faqs) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(0, 8, 0, 10);

            TextView q = new TextView(this);
            q.setText(item[0] + " ▾");
            q.setTextSize(14f);
            q.setTypeface(null, android.graphics.Typeface.BOLD);
            q.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            q.setPadding(0, 6, 0, 4);

            TextView a = new TextView(this);
            a.setText(item[1]);
            a.setTextSize(13f);
            a.setLineSpacing(4f, 1f);
            a.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            a.setVisibility(View.GONE);

            q.setOnClickListener(v -> {
                boolean show = a.getVisibility() != View.VISIBLE;
                a.setVisibility(show ? View.VISIBLE : View.GONE);
                q.setText(item[0] + (show ? " ▴" : " ▾"));
            });

            card.addView(q);
            card.addView(a);
            binding.faqContainer.addView(card);
        }
    }

    private void openSupportEmail() {
        Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
        emailIntent.setData(Uri.parse("mailto:" + SUPPORT_EMAIL
                + "?subject=" + Uri.encode("ReuseX App Support Request")));
        try {
            startActivity(Intent.createChooser(emailIntent, "Send Support Email"));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Email us at: " + SUPPORT_EMAIL, Toast.LENGTH_LONG).show();
        }
    }
}
