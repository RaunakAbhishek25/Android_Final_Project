package com.reusex.app.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.databinding.ItemHomeBannerBinding;
import com.reusex.app.models.BannerSlide;
import com.reusex.app.utils.UIAnimUtils;

import java.util.List;

public class BannerCarouselAdapter extends RecyclerView.Adapter<BannerCarouselAdapter.VH> {

    public interface OnBannerActionListener {
        void onBannerAction(BannerSlide slide);
    }

    private final List<BannerSlide> slides;
    private final OnBannerActionListener listener;

    public BannerCarouselAdapter(List<BannerSlide> slides, OnBannerActionListener listener) {
        this.slides = slides;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemHomeBannerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        BannerSlide slide = slides.get(position);
        holder.binding.bannerRoot.setBackgroundResource(slide.backgroundRes);
        holder.binding.tvBannerBadge.setText(slide.badge);
        holder.binding.tvBannerTitle.setText(slide.title);
        holder.binding.tvBannerSubtitle.setText(slide.subtitle);
        holder.binding.btnBannerCta.setText(slide.ctaText);
        UIAnimUtils.attachPressEffect(holder.binding.btnBannerCta);
        holder.binding.btnBannerCta.setOnClickListener(v -> listener.onBannerAction(slide));
        holder.itemView.setOnClickListener(v -> listener.onBannerAction(slide));
    }

    @Override
    public int getItemCount() {
        return slides.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemHomeBannerBinding binding;
        VH(ItemHomeBannerBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }
}
