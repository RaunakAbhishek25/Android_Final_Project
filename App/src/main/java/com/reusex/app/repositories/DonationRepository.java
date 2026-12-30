package com.reusex.app.repositories;

import android.content.Context;
import android.net.Uri;

import com.reusex.app.data.LocalDataStore;
import com.reusex.app.data.SupabaseClient;
import com.reusex.app.data.SupabaseJsonMapper;
import com.reusex.app.models.Donation;
import com.reusex.app.models.DonationRequest;
import com.reusex.app.models.Timestamp;
import com.reusex.app.utils.Constants;
import com.reusex.app.utils.ImageUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class DonationRepository {

    public interface DonationListCallback {
        void onLoaded(List<Donation> donations);
        void onError(String message);
    }

    public interface SingleDonationCallback {
        void onLoaded(Donation donation);
        void onError(String message);
    }

    public interface RequestListCallback {
        void onLoaded(List<DonationRequest> requests);
        void onError(String message);
    }

    public interface ActionCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    private final LocalDataStore store = LocalDataStore.getInstance();
    private final SupabaseClient supabase = SupabaseClient.getInstance();

    public void fetchAvailableDonations(String cityFilter, String searchQuery, DonationListCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("donations?donation_status=eq." + Constants.DONATION_AVAILABLE + "&order=created_at.desc",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            List<Donation> list = new ArrayList<>();
                            for (int i = 0; i < rows.length(); i++) {
                                Donation d = SupabaseJsonMapper.jsonToDonation(rows.optJSONObject(i));
                                if (matchesFilters(d, cityFilter, searchQuery)) {
                                    list.add(d);
                                }
                            }
                            callback.onLoaded(list);
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        List<Donation> list = new ArrayList<>();
        for (Donation donation : store.getDonationsSnapshot()) {
            if (!Constants.DONATION_AVAILABLE.equals(donation.getDonationStatus())) continue;
            if (!matchesFilters(donation, cityFilter, searchQuery)) continue;
            list.add(donation);
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    private boolean matchesFilters(Donation donation, String cityFilter, String searchQuery) {
        if (cityFilter != null && !cityFilter.isEmpty() && !"All India".equalsIgnoreCase(cityFilter)) {
            String token = cityFilter.split(",")[0].trim().toLowerCase(Locale.ROOT);
            String loc = (donation.getLocation() + " " + donation.getCity() + " " + donation.getState()).toLowerCase(Locale.ROOT);
            if (!loc.contains(token)) return false;
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String q = searchQuery.trim().toLowerCase(Locale.ROOT);
            String hay = (donation.getProductName() + " " + donation.getDescription() + " " + donation.getCategory()).toLowerCase(Locale.ROOT);
            if (!hay.contains(q)) return false;
        }
        return true;
    }

    public void fetchMyDonations(String donorId, DonationListCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("donations?donor_id=eq." + SupabaseClient.encode(donorId) + "&order=created_at.desc",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            List<Donation> list = new ArrayList<>();
                            for (int i = 0; i < rows.length(); i++) {
                                list.add(SupabaseJsonMapper.jsonToDonation(rows.optJSONObject(i)));
                            }
                            callback.onLoaded(list);
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        List<Donation> list = new ArrayList<>();
        for (Donation item : store.getDonationsSnapshot()) {
            if (donorId.equals(item.getDonorId())) {
                list.add(item);
            }
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    public void getDonationById(String donationId, SingleDonationCallback callback) {
        if (supabase.isConfigured()) {
            supabase.restGet("donations?donation_id=eq." + SupabaseClient.encode(donationId) + "&select=*",
                    new SupabaseClient.JsonArrayCallback() {
                        @Override
                        public void onSuccess(JSONArray rows) {
                            if (rows.length() == 0) {
                                callback.onError("Donation not found");
                                return;
                            }
                            callback.onLoaded(SupabaseJsonMapper.jsonToDonation(rows.optJSONObject(0)));
                        }

                        @Override
                        public void onError(String message) {
                            callback.onError(message);
                        }
                    });
            return;
        }

        Donation d = store.findDonationById(donationId);
        if (d != null) {
            store.postToMain(() -> callback.onLoaded(d));
        } else {
            store.postToMain(() -> callback.onError("Donation not found"));
        }
    }

    public void createDonation(Context context, Donation donation, List<Uri> imageUris, ActionCallback callback) {
        if (supabase.isConfigured()) {
            createSupabaseDonation(context, donation, imageUris, callback);
            return;
        }

        String uid = store.getCurrentUid();
        if (uid == null) {
            store.postToMain(() -> callback.onError("Please sign in first."));
            return;
        }
        String donationId = store.generateId("don");
        donation.setDonationId(donationId);
        donation.setDonorId(uid);
        donation.setDonationStatus(Constants.DONATION_AVAILABLE);
        donation.setCreatedAt(Timestamp.now());

        if (imageUris != null && !imageUris.isEmpty()) {
            List<String> urls = new ArrayList<>();
            for (Uri uri : imageUris) {
                try {
                    String localUrl = ImageUtils.saveCompressedImageLocally(
                            context,
                            uri,
                            "donations/" + donationId,
                            UUID.randomUUID().toString() + ".jpg"
                    );
                    urls.add(localUrl);
                } catch (Exception e) {
                    String msg = e.getMessage() != null ? e.getMessage() : "Invalid image";
                    store.postToMain(() -> callback.onError(msg));
                    return;
                }
            }
            donation.setImages(urls);
        }

        store.addDonation(donation);
        store.postToMain(() -> callback.onSuccess("Donation posted! Thank you for sharing."));
    }

    private void createSupabaseDonation(Context context, Donation donation, List<Uri> imageUris, ActionCallback callback) {
        String uid = supabase.getCurrentUid();
        if (uid == null || uid.isEmpty()) {
            supabase.postToMain(() -> callback.onError("Please sign in first."));
            return;
        }
        donation.setDonorId(uid);
        donation.setDonationStatus(Constants.DONATION_AVAILABLE);

        if (imageUris == null || imageUris.isEmpty()) {
            insertSupabaseDonation(donation, callback);
            return;
        }

        String folderId = UUID.randomUUID().toString();
        List<String> urls = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger remaining = new AtomicInteger(imageUris.size());

        for (Uri uri : imageUris) {
            String path = "donations/" + uid + "/" + folderId + "/" + UUID.randomUUID().toString() + ".jpg";
            supabase.uploadImage(context, uri, path, new SupabaseClient.UploadCallback() {
                @Override
                public void onUploaded(String publicUrl) {
                    urls.add(publicUrl);
                    if (remaining.decrementAndGet() == 0) {
                        donation.setImages(urls);
                        insertSupabaseDonation(donation, callback);
                    }
                }

                @Override
                public void onError(String message) {
                    if (remaining.decrementAndGet() == 0) {
                        if (urls.isEmpty()) {
                            callback.onError(message);
                        } else {
                            donation.setImages(urls);
                            insertSupabaseDonation(donation, callback);
                        }
                    }
                }
            });
        }
    }

    private void insertSupabaseDonation(Donation donation, ActionCallback callback) {
        try {
            JSONObject payload = SupabaseJsonMapper.donationToJson(donation);
            supabase.restPost("donations", payload, false, new SupabaseClient.JsonArrayCallback() {
                @Override
                public void onSuccess(JSONArray rows) {
                    callback.onSuccess("Donation posted! Thank you for sharing.");
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
        } catch (Exception e) {
            callback.onError("Failed to prepare donation");
        }
    }

    public void requestDonation(DonationRequest request, ActionCallback callback) {
        if (supabase.isConfigured()) {
            try {
                request.setRequestStatus(Constants.REQUEST_PENDING);
                JSONObject payload = SupabaseJsonMapper.donationRequestToJson(request);
                supabase.restPost("donation_requests", payload, false, new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        callback.onSuccess("Donation request sent! The donor will review your request.");
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                });
            } catch (Exception e) {
                callback.onError("Failed to send request");
            }
            return;
        }

        String id = store.generateId("dreq");
        request.setRequestId(id);
        request.setRequestStatus(Constants.REQUEST_PENDING);
        request.setCreatedAt(Timestamp.now());
        store.addDonationRequest(request);
        store.postToMain(() -> callback.onSuccess("Donation request sent! The donor will review your request."));
    }

    public void fetchIncomingRequests(String donorId, RequestListCallback callback) {
        if (supabase.isConfigured()) {
            fetchRequestsFromSupabase("donor_id=eq." + SupabaseClient.encode(donorId), callback);
            return;
        }

        List<DonationRequest> list = new ArrayList<>();
        for (DonationRequest r : store.getDonationRequestsSnapshot()) {
            if (donorId.equals(r.getDonorId())) {
                list.add(r);
            }
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    public void fetchOutgoingRequests(String requesterId, RequestListCallback callback) {
        if (supabase.isConfigured()) {
            fetchRequestsFromSupabase("requester_id=eq." + SupabaseClient.encode(requesterId), callback);
            return;
        }

        List<DonationRequest> list = new ArrayList<>();
        for (DonationRequest r : store.getDonationRequestsSnapshot()) {
            if (requesterId.equals(r.getRequesterId())) {
                list.add(r);
            }
        }
        list.sort((a, b) -> Timestamp.compareDesc(a.getCreatedAt(), b.getCreatedAt()));
        store.postToMain(() -> callback.onLoaded(list));
    }

    private void fetchRequestsFromSupabase(String filter, RequestListCallback callback) {
        supabase.restGet("donation_requests?" + filter + "&order=created_at.desc",
                new SupabaseClient.JsonArrayCallback() {
                    @Override
                    public void onSuccess(JSONArray rows) {
                        List<DonationRequest> list = new ArrayList<>();
                        for (int i = 0; i < rows.length(); i++) {
                            list.add(SupabaseJsonMapper.jsonToDonationRequest(rows.optJSONObject(i)));
                        }
                        callback.onLoaded(list);
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                });
    }

    public void respondToRequest(DonationRequest request, boolean accept, ActionCallback callback) {
        if (supabase.isConfigured()) {
            try {
                JSONObject reqUpdate = new JSONObject();
                reqUpdate.put("request_status", accept ? Constants.REQUEST_ACCEPTED : Constants.REQUEST_REJECTED);
                supabase.restPatch("donation_requests?request_id=eq." + SupabaseClient.encode(request.getRequestId()),
                        reqUpdate, new SupabaseClient.JsonArrayCallback() {
                            @Override
                            public void onSuccess(JSONArray rows) {
                                if (!accept) {
                                    callback.onSuccess("Request declined.");
                                    return;
                                }
                                try {
                                    JSONObject donUpdate = new JSONObject();
                                    donUpdate.put("donation_status", Constants.DONATION_CLAIMED);
                                    supabase.restPatch("donations?donation_id=eq." + SupabaseClient.encode(request.getDonationId()),
                                            donUpdate, new SupabaseClient.JsonArrayCallback() {
                                                @Override
                                                public void onSuccess(JSONArray r2) {
                                                    callback.onSuccess("Request accepted! Donation marked as claimed.");
                                                }

                                                @Override
                                                public void onError(String message) {
                                                    callback.onSuccess("Request accepted!");
                                                }
                                            });
                                } catch (Exception e) {
                                    callback.onSuccess("Request accepted!");
                                }
                            }

                            @Override
                            public void onError(String message) {
                                callback.onError(message);
                            }
                        });
            } catch (Exception e) {
                callback.onError("Failed to update request");
            }
            return;
        }

        DonationRequest stored = store.findDonationRequestById(request.getRequestId());
        if (stored == null) {
            store.postToMain(() -> callback.onError("Request not found."));
            return;
        }
        stored.setRequestStatus(accept ? Constants.REQUEST_ACCEPTED : Constants.REQUEST_REJECTED);
        if (accept) {
            Donation donation = store.findDonationById(request.getDonationId());
            if (donation != null) {
                donation.setDonationStatus(Constants.DONATION_CLAIMED);
            }
        }
        store.persist();
        store.postToMain(() -> callback.onSuccess(
                accept ? "Request accepted! Donation marked as claimed." : "Request declined."
        ));
    }
}
