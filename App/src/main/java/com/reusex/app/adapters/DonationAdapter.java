package com.reusex.app.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.reusex.app.R;
import com.reusex.app.databinding.ItemDonationCardBinding;
import com.reusex.app.models.Donation;

import java.util.List;

public class DonationAdapter extends RecyclerView.Adapter<DonationAdapter.ViewHolder> {

    public interface OnDonationClickListener {
        void onDonationClick(Donation donation);
    }

    private final List<Donation> donations;
    private final boolean fullWidth;
    private final OnDonationClickListener listener;

    public DonationAdapter(List<Donation> donations, boolean fullWidth, OnDonationClickListener listener) {
        this.donations = donations;
        this.fullWidth = fullWidth;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDonationCardBinding binding = ItemDonationCardBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        if (fullWidth) {
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(12, 12, 12, 12);
            binding.getRoot().setLayoutParams(lp);
        }
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Donation item = donations.get(position);
        holder.binding.tvDonationTitle.setText(item.getProductName());
        holder.binding.tvDonationLocation.setText(
                item.getLocation() != null && !item.getLocation().isEmpty() ? item.getLocation() : "India"
        );
        Glide.with(holder.itemView.getContext())
                .load(item.getPrimaryImage())
                .placeholder(R.drawable.bg_placeholder_image)
                .error(R.drawable.bg_placeholder_image)
                .centerCrop()
                .into(holder.binding.ivDonationImage);

        holder.itemView.setOnClickListener(v -> listener.onDonationClick(item));
    }

    @Override
    public int getItemCount() {
        return donations.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemDonationCardBinding binding;
        ViewHolder(ItemDonationCardBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }
}
