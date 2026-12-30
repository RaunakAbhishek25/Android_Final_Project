package com.reusex.app.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.reusex.app.R;
import com.reusex.app.databinding.ItemImageSliderBinding;

import java.util.List;

public class ImageSliderAdapter extends RecyclerView.Adapter<ImageSliderAdapter.ViewHolder> {

    private final List<String> imageUrls;

    public ImageSliderAdapter(List<String> imageUrls) {
        this.imageUrls = imageUrls;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemImageSliderBinding binding = ItemImageSliderBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String url = (imageUrls == null || imageUrls.isEmpty()) ? null : imageUrls.get(position);
        Glide.with(holder.itemView.getContext())
                .load(url)
                .placeholder(R.drawable.bg_placeholder_image)
                .error(R.drawable.bg_placeholder_image)
                .centerCrop()
                .into(holder.binding.ivSlide);
    }

    @Override
    public int getItemCount() {
        return (imageUrls == null || imageUrls.isEmpty()) ? 1 : imageUrls.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemImageSliderBinding binding;
        ViewHolder(ItemImageSliderBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }
}
