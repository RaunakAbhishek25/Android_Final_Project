package com.reusex.app.admin;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.databinding.ActivityAdminListBinding;
import com.reusex.app.databinding.ItemAdminRecordBinding;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AdminRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdminUsersActivity extends BaseAdminActivity {

    private ActivityAdminListBinding binding;
    private final AdminRepository adminRepo = new AdminRepository();
    private final List<User> allUsers = new ArrayList<>();
    private final List<User> filtered = new ArrayList<>();
    private UserAdminAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvTitle.setText("User Management");
        binding.btnBack.setOnClickListener(v -> finish());
        binding.rvAdminList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserAdminAdapter();
        binding.rvAdminList.setAdapter(adapter);

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applySearch(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    @Override
    protected void onAdminAuthorized() {
        loadUsers();
    }

    private void loadUsers() {
        adminRepo.fetchAllUsers(new AdminRepository.UsersCallback() {
            @Override
            public void onLoaded(List<User> users) {
                allUsers.clear();
                allUsers.addAll(users);
                applySearch();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminUsersActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applySearch() {
        String q = binding.etSearch.getText() != null
                ? binding.etSearch.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
        filtered.clear();
        for (User u : allUsers) {
            if (q.isEmpty() || (u.getFullName() + " " + u.getEmail() + " " + u.getMobile())
                    .toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(u);
            }
        }
        adapter.notifyDataSetChanged();
        binding.tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private class UserAdminAdapter extends RecyclerView.Adapter<UserAdminAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminRecordBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            User u = filtered.get(position);
            boolean blocked = Constants.STATUS_BLOCKED.equals(u.getAccountStatus());
            holder.binding.tvPrimaryTitle.setText(u.getFullName());
            holder.binding.tvStatusBadge.setText(u.getAccountStatus() != null ? u.getAccountStatus() : Constants.STATUS_ACTIVE);
            holder.binding.tvSubtitle.setText(
                    u.getEmail() + "\nMobile: +91 " + u.getMobile()
                            + " • Role: " + u.getRole()
                            + "\nJoined: " + DateUtils.formatShortDate(u.getCreatedAt())
            );

            holder.binding.actionsRow.setVisibility(View.VISIBLE);
            holder.binding.btnPrimaryAction.setText("Details");
            holder.binding.btnSecondaryAction.setText(blocked ? "Unblock" : "Block");

            holder.binding.btnPrimaryAction.setOnClickListener(v ->
                    new AlertDialog.Builder(AdminUsersActivity.this)
                            .setTitle(u.getFullName())
                            .setMessage("UID: " + u.getUid()
                                    + "\nEmail: " + u.getEmail()
                                    + "\nMobile: +91 " + u.getMobile()
                                    + "\nCity: " + u.getCity()
                                    + "\nStatus: " + u.getAccountStatus())
                            .setPositiveButton("Close", null)
                            .show()
            );

            holder.binding.btnSecondaryAction.setOnClickListener(v -> {
                String target = blocked ? Constants.STATUS_ACTIVE : Constants.STATUS_BLOCKED;
                adminRepo.setUserAccountStatus(u.getUid(), target, new AdminRepository.ActionCallback() {
                    @Override
                    public void onSuccess(String message) {
                        Toast.makeText(AdminUsersActivity.this, message, Toast.LENGTH_SHORT).show();
                        loadUsers();
                    }

                    @Override
                    public void onError(String message) {
                        Toast.makeText(AdminUsersActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }

        @Override
        public int getItemCount() { return filtered.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ItemAdminRecordBinding binding;
            VH(ItemAdminRecordBinding b) { super(b.getRoot()); this.binding = b; }
        }
    }
}
