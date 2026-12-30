package com.reusex.app.activities;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.reusex.app.databinding.ActivityLocationPickerBinding;
import com.reusex.app.databinding.ItemLocationCityBinding;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.SessionManager;

import java.util.List;
import java.util.Locale;

public class LocationPickerActivity extends AppCompatActivity {

    private ActivityLocationPickerBinding binding;
    private SessionManager sessionManager;
    private FusedLocationProviderClient locationClient;

    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    detectCurrentCity();
                } else {
                    Toast.makeText(this, "Permission declined. You can select a city manually.", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLocationPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        sessionManager = new SessionManager(this);
        locationClient = LocationServices.getFusedLocationProviderClient(this);

        binding.btnBack.setOnClickListener(v -> finish());

        binding.btnUseGpsLocation.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                detectCurrentCity();
            } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION);
            }
        });

        binding.btnApplyManual.setOnClickListener(v -> {
            String manual = binding.etCustomLocation.getText() != null
                    ? binding.etCustomLocation.getText().toString().trim() : "";
            if (manual.isEmpty()) {
                Toast.makeText(this, "Enter a city or state name", Toast.LENGTH_SHORT).show();
                return;
            }
            saveAndClose(manual);
        });

        binding.rvCities.setLayoutManager(new LinearLayoutManager(this));
        binding.rvCities.setAdapter(new CityAdapter(Constants.POPULAR_CITIES, this::saveAndClose));
    }

    private void detectCurrentCity() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        locationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location == null) {
                        Toast.makeText(this, "Location unavailable right now. Please select manually.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        Geocoder geocoder = new Geocoder(this, new Locale("en", "IN"));
                        List<Address> addresses = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
                        if (addresses != null && !addresses.isEmpty()) {
                            Address addr = addresses.get(0);
                            String city = addr.getLocality() != null ? addr.getLocality() : addr.getSubAdminArea();
                            String state = addr.getAdminArea() != null ? addr.getAdminArea() : "";
                            String combined = (city != null ? city : "India") + (state.isEmpty() ? "" : ", " + state);
                            saveAndClose(combined);
                        } else {
                            Toast.makeText(this, "Could not resolve city name", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Unable to fetch city. Please pick manually.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void saveAndClose(String locationLabel) {
        String[] parts = locationLabel.split(",");
        String city = parts[0].trim();
        String state = parts.length > 1 ? parts[1].trim() : city;
        sessionManager.setLocation(locationLabel, state);
        Toast.makeText(this, "Location set to " + locationLabel, Toast.LENGTH_SHORT).show();
        finish();
    }

    private interface OnCitySelect {
        void onSelected(String city);
    }

    private static class CityAdapter extends RecyclerView.Adapter<CityAdapter.VH> {
        private final List<String> cities;
        private final OnCitySelect onSelect;

        CityAdapter(List<String> cities, OnCitySelect onSelect) {
            this.cities = cities;
            this.onSelect = onSelect;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemLocationCityBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String city = cities.get(position);
            holder.binding.tvCityName.setText(city);
            holder.itemView.setOnClickListener(v -> onSelect.onSelected(city));
        }

        @Override
        public int getItemCount() { return cities.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemLocationCityBinding binding;
            VH(ItemLocationCityBinding b) {
                super(b.getRoot());
                this.binding = b;
            }
        }
    }
}
