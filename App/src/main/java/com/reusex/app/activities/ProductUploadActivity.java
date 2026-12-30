package com.reusex.app.activities;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.reusex.app.adapters.SelectedImageAdapter;
import com.reusex.app.databinding.ActivityProductUploadBinding;
import com.reusex.app.models.Product;
import com.reusex.app.models.User;
import com.reusex.app.repositories.AuthRepository;
import com.reusex.app.repositories.ProductRepository;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.ImageUtils;
import com.reusex.app.utils.SessionManager;
import com.reusex.app.utils.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

public class ProductUploadActivity extends AppCompatActivity {

    private ActivityProductUploadBinding binding;
    private final ProductRepository productRepo = new ProductRepository();
    private final AuthRepository authRepo = new AuthRepository();
    private final List<Uri> selectedUris = new ArrayList<>();
    private SelectedImageAdapter imageAdapter;

    private boolean isEditMode = false;
    private Product editingProduct;
    private User currentUser;

    private final ActivityResultLauncher<String> pickImagesLauncher =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris == null) return;
                for (Uri uri : uris) {
                    if (selectedUris.size() >= Constants.MAX_PRODUCT_IMAGES) {
                        Toast.makeText(this, "Maximum 5 images allowed", Toast.LENGTH_SHORT).show();
                        break;
                    }
                    if (ImageUtils.isValidImageUri(this, uri)) {
                        selectedUris.add(uri);
                    }
                }
                imageAdapter.notifyDataSetChanged();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProductUploadBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnBack.setOnClickListener(v -> finish());
        setupCategoryDropdown();
        setupImagePicker();
        prefillUserAndLocation();

        String editProductId = getIntent().getStringExtra(Constants.EXTRA_PRODUCT_ID);
        if (editProductId != null) {
            isEditMode = true;
            binding.tvToolbarTitle.setText("Edit Product");
            binding.btnSubmitProduct.setText("Save Changes");
            loadEditingProduct(editProductId);
        }

        binding.btnSubmitProduct.setOnClickListener(v -> submitProduct());
    }

    private void setupCategoryDropdown() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, Constants.CATEGORY_NAMES);
        binding.actvCategory.setAdapter(adapter);
        binding.actvCategory.setText(Constants.CATEGORY_NAMES.get(0), false);
    }

    private void setupImagePicker() {
        imageAdapter = new SelectedImageAdapter(selectedUris, pos -> {
            selectedUris.remove(pos);
            imageAdapter.notifyDataSetChanged();
        });
        binding.rvSelectedImages.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        binding.rvSelectedImages.setAdapter(imageAdapter);
        binding.btnAddPhotos.setOnClickListener(v -> pickImagesLauncher.launch("image/*"));
    }

    private void prefillUserAndLocation() {
        String loc = new SessionManager(this).getSelectedLocationLabel();
        if (!"All India".equals(loc)) {
            binding.etLocation.setText(loc);
        }
        authRepo.getCurrentUserProfile(new AuthRepository.UserCallback() {
            @Override
            public void onLoaded(User user) {
                currentUser = user;
                if (!isEditMode && user.getMobile() != null) {
                    binding.etContact.setText(user.getMobile());
                }
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void loadEditingProduct(String productId) {
        productRepo.getProductById(productId, new ProductRepository.SingleProductCallback() {
            @Override
            public void onLoaded(Product product) {
                editingProduct = product;
                binding.etName.setText(product.getProductName());
                binding.actvCategory.setText(product.getCategory(), false);
                binding.etPrice.setText(String.valueOf((long) product.getPrice()));
                binding.etDescription.setText(product.getDescription());
                binding.etLocation.setText(product.getLocation());
                binding.etContact.setText(product.getContactInfo());
                selectConditionChip(product.getCondition());
            }

            @Override
            public void onError(String message) {
                Toast.makeText(ProductUploadActivity.this, message, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void selectConditionChip(String condition) {
        for (int i = 0; i < binding.chipGroupCondition.getChildCount(); i++) {
            Chip chip = (Chip) binding.chipGroupCondition.getChildAt(i);
            if (chip.getText().toString().equalsIgnoreCase(condition)) {
                chip.setChecked(true);
                break;
            }
        }
    }

    private String getSelectedCondition() {
        int id = binding.chipGroupCondition.getCheckedChipId();
        Chip chip = findViewById(id);
        return chip != null ? chip.getText().toString() : "Like New";
    }

    private void submitProduct() {
        String name = textOf(binding.etName);
        String category = binding.actvCategory.getText().toString().trim();
        String priceStr = textOf(binding.etPrice);
        String desc = textOf(binding.etDescription);
        String location = textOf(binding.etLocation);
        String contact = textOf(binding.etContact);

        if (name.length() < 3) {
            binding.tilName.setError("Enter a descriptive product name");
            return;
        }
        binding.tilName.setError(null);

        if (!ValidationUtils.isValidPrice(priceStr)) {
            binding.tilPrice.setError("Enter a valid price in ₹ (minimum ₹1)");
            return;
        }
        binding.tilPrice.setError(null);

        if (desc.length() < 10) {
            binding.tilDescription.setError("Add at least 10 characters of description");
            return;
        }
        binding.tilDescription.setError(null);

        if (location.isEmpty()) {
            binding.tilLocation.setError("Enter your city / state");
            return;
        }
        binding.tilLocation.setError(null);

        if (!ValidationUtils.isValidIndianMobile(contact)) {
            binding.tilContact.setError("Enter a valid 10-digit Indian mobile number");
            return;
        }
        binding.tilContact.setError(null);

        if (!isEditMode && selectedUris.isEmpty()) {
            Toast.makeText(this, "Please add at least 1 product photo", Toast.LENGTH_SHORT).show();
            return;
        }

        Product p = isEditMode && editingProduct != null ? editingProduct : new Product();
        p.setProductName(name);
        p.setCategory(category.isEmpty() ? Constants.CATEGORY_NAMES.get(0) : category);
        p.setPrice(Double.parseDouble(priceStr));
        p.setCondition(getSelectedCondition());
        p.setDescription(desc);
        p.setLocation(location);
        String[] parts = location.split(",");
        p.setCity(parts[0].trim());
        p.setState(parts.length > 1 ? parts[1].trim() : parts[0].trim());
        p.setContactInfo(ValidationUtils.normalizeIndianMobile(contact));
        if (currentUser != null) {
            p.setSellerName(currentUser.getFullName());
            p.setSellerMobile(currentUser.getMobile());
        }

        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnSubmitProduct.setEnabled(false);

        productRepo.saveProduct(this, p, selectedUris, isEditMode, new ProductRepository.ActionCallback() {
            @Override
            public void onSuccess(String message) {
                binding.progressBar.setVisibility(View.GONE);
                binding.btnSubmitProduct.setEnabled(true);
                Toast.makeText(ProductUploadActivity.this, message, Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(String message) {
                binding.progressBar.setVisibility(View.GONE);
                binding.btnSubmitProduct.setEnabled(true);
                Toast.makeText(ProductUploadActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private String textOf(com.google.android.material.textfield.TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }
}
