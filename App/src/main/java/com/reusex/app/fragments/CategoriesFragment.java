package com.reusex.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.reusex.app.activities.MarketplaceActivity;
import com.reusex.app.adapters.CategoryAdapter;
import com.reusex.app.databinding.FragmentCategoriesBinding;
import com.reusex.app.utils.Constants;

public class CategoriesFragment extends Fragment {

    private FragmentCategoriesBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCategoriesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.searchExploreBox.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MarketplaceActivity.class)));

        binding.chipAllProducts.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MarketplaceActivity.class)));

        binding.chipUnder500.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), MarketplaceActivity.class);
            intent.putExtra(Constants.EXTRA_PRICE_FILTER, Constants.PRICE_UNDER_500);
            startActivity(intent);
        });

        binding.chipElectronics.setOnClickListener(v -> openCategory("Electronics"));
        binding.chipBooks.setOnClickListener(v -> openCategory("Books"));

        binding.rvCategoriesGrid.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvCategoriesGrid.setAdapter(new CategoryAdapter(Constants.getDefaultCategories(), true, item ->
                openCategory(item.getName())));
    }

    private void openCategory(String category) {
        Intent intent = new Intent(requireContext(), MarketplaceActivity.class);
        intent.putExtra(Constants.EXTRA_CATEGORY, category);
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
