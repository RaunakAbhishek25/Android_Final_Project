package com.reusex.app.adapters;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.reusex.app.databinding.ItemSelectedImageBinding;

import java.util.List;

public class SelectedImageAdapter extends RecyclerView.Adapter<SelectedImageAdapter.VH> {

    public interface OnRemoveClickListener {
        void onRemove(int position);
    }

    private final List<Uri> uris;
    private final OnRemoveClickListener listener;

    public SelectedImageAdapter(List<Uri> uris, OnRemoveClickListener listener) {
        this.uris = uris;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemSelectedImageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        holder.binding.ivThumb.setImageURI(uris.get(position));
        holder.binding.btnRemovePhoto.setOnClickListener(v -> listener.onRemove(position));
    }

    @Override
    public int getItemCount() {
        return uris.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemSelectedImageBinding binding;
        VH(ItemSelectedImageBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }
}
