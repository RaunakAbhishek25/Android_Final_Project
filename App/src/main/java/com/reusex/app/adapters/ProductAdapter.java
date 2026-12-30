package com.reusex.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.reusex.app.R;
import com.reusex.app.data.LocalDataStore;
import com.reusex.app.databinding.ItemProductCardBinding;
import com.reusex.app.databinding.ItemProductGridBinding;
import com.reusex.app.models.Product;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.CurrencyUtils;
import com.reusex.app.utils.UIAnimUtils;

import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnProductClickListener {
        void onProductClick(Product product);
    }

    private static final int TYPE_HORIZONTAL = 0;
    private static final int TYPE_GRID = 1;

    private final List<Product> products;
    private final boolean isGrid;
    private final OnProductClickListener listener;
    private final ProductRepository productRepo = new ProductRepository();
    private int lastAnimatedPos = -1;

    public ProductAdapter(List<Product> products, boolean isGrid, OnProductClickListener listener) {
        this.products = products;
        this.isGrid = isGrid;
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return isGrid ? TYPE_GRID : TYPE_HORIZONTAL;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_GRID) {
            return new GridVH(ItemProductGridBinding.inflate(inflater, parent, false));
        }
        return new HorizontalVH(ItemProductCardBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Product p = products.get(position);
        if (holder instanceof GridVH) {
            GridVH vh = (GridVH) holder;
            bindCard(
                    vh.itemView,
                    vh.binding.ivProductImage,
                    vh.binding.tvProductPrice,
                    vh.binding.tvProductName,
                    vh.binding.tvProductLocation,
                    vh.binding.tvConditionBadge,
                    vh.binding.btnWishlist,
                    vh.binding.ivVerifiedBadge,
                    p,
                    position
            );
        } else if (holder instanceof HorizontalVH) {
            HorizontalVH vh = (HorizontalVH) holder;
            bindCard(
                    vh.itemView,
                    vh.binding.ivProductImage,
                    vh.binding.tvProductPrice,
                    vh.binding.tvProductName,
                    vh.binding.tvProductLocation,
                    vh.binding.tvConditionBadge,
                    vh.binding.btnWishlist,
                    vh.binding.ivVerifiedBadge,
                    p,
                    position
            );
        }
    }

    private void bindCard(
            View itemView,
            ImageView ivImage,
            TextView tvPrice,
            TextView tvName,
            TextView tvLocation,
            TextView tvCondition,
            ImageButton btnWishlist,
            ImageView ivVerified,
            Product p,
            int position
    ) {
        String priceText = CurrencyUtils.formatInr(p.getPrice());
        String loc = p.getLocation() != null && !p.getLocation().isEmpty() ? p.getLocation() : "India";
        String cond = p.getCondition() != null ? p.getCondition() : "Good";

        tvPrice.setText(priceText);
        tvName.setText(p.getProductName());
        tvLocation.setText(loc);
        tvCondition.setText(cond);

        boolean hasVerifiedSeller = p.getSellerName() != null && !p.getSellerName().trim().isEmpty();
        ivVerified.setVisibility(hasVerifiedSeller ? View.VISIBLE : View.GONE);

        Glide.with(itemView.getContext())
                .load(p.getPrimaryImage())
                .placeholder(R.drawable.bg_placeholder_image)
                .error(R.drawable.bg_placeholder_image)
                .centerCrop()
                .into(ivImage);

        String uid = LocalDataStore.getInstance().getCurrentUid();
        boolean isFav = uid != null && LocalDataStore.getInstance().isFavorite(uid, p.getProductId());
        btnWishlist.setImageResource(isFav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);

        btnWishlist.setOnClickListener(v -> {
            String currentUid = LocalDataStore.getInstance().getCurrentUid();
            if (currentUid == null) {
                Toast.makeText(itemView.getContext(), "Please sign in to save items", Toast.LENGTH_SHORT).show();
                return;
            }
            UIAnimUtils.animateHeartPop(btnWishlist);
            productRepo.toggleFavorite(currentUid, p.getProductId(), fav -> {
                btnWishlist.setImageResource(fav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
                Toast.makeText(
                        itemView.getContext(),
                        fav ? "Added to Wishlist" : "Removed from Wishlist",
                        Toast.LENGTH_SHORT
                ).show();
            });
        });

        itemView.setOnClickListener(v -> listener.onProductClick(p));

        if (position > lastAnimatedPos) {
            UIAnimUtils.animateCardEntrance(itemView, position);
            lastAnimatedPos = position;
        }
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    static class HorizontalVH extends RecyclerView.ViewHolder {
        final ItemProductCardBinding binding;
        HorizontalVH(ItemProductCardBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }

    static class GridVH extends RecyclerView.ViewHolder {
        final ItemProductGridBinding binding;
        GridVH(ItemProductGridBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }
}
