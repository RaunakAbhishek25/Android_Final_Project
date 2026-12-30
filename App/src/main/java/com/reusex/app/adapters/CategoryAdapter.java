package com.reusex.app.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.databinding.ItemCategoryChipBinding;
import com.reusex.app.databinding.ItemCategoryGridBinding;
import com.reusex.app.models.CategoryItem;

import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnCategoryClickListener {
        void onCategoryClick(CategoryItem item);
    }

    private static final int TYPE_HORIZONTAL = 0;
    private static final int TYPE_GRID = 1;

    private final List<CategoryItem> categories;
    private final boolean isGrid;
    private final OnCategoryClickListener listener;

    public CategoryAdapter(List<CategoryItem> categories, boolean isGrid, OnCategoryClickListener listener) {
        this.categories = categories;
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
            return new GridVH(ItemCategoryGridBinding.inflate(inflater, parent, false));
        }
        return new ChipVH(ItemCategoryChipBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        CategoryItem item = categories.get(position);
        if (holder instanceof GridVH) {
            GridVH vh = (GridVH) holder;
            vh.binding.tvName.setText(item.getName());
            vh.binding.tvSubtitle.setText(item.getSubtitle());
            vh.binding.ivIcon.setImageResource(item.getIconRes());
            vh.binding.iconBox.getBackground().mutate().setTint(
                    ContextCompat.getColor(vh.itemView.getContext(), item.getBgColorRes())
            );
            vh.itemView.setOnClickListener(v -> listener.onCategoryClick(item));
        } else if (holder instanceof ChipVH) {
            ChipVH vh = (ChipVH) holder;
            vh.binding.tvCategoryName.setText(item.getName());
            vh.binding.ivCategoryIcon.setImageResource(item.getIconRes());
            vh.binding.iconContainer.getBackground().mutate().setTint(
                    ContextCompat.getColor(vh.itemView.getContext(), item.getBgColorRes())
            );
            vh.itemView.setOnClickListener(v -> listener.onCategoryClick(item));
        }
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    static class ChipVH extends RecyclerView.ViewHolder {
        final ItemCategoryChipBinding binding;
        ChipVH(ItemCategoryChipBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }

    static class GridVH extends RecyclerView.ViewHolder {
        final ItemCategoryGridBinding binding;
        GridVH(ItemCategoryGridBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }
}
