package com.reusex.app.models;

public class DonationRequest {
    private String requestId;
    private String donationId;
    private String donationTitle;
    private String donationImage;
    private String donorId;
    private String requesterId;
    private String requesterName;
    private String requesterMobile;
    private String message;
    private String requestStatus;
    private Timestamp createdAt;

    public DonationRequest() {}

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getDonationId() { return donationId; }
    public void setDonationId(String donationId) { this.donationId = donationId; }

    public String getDonationTitle() { return donationTitle; }
    public void setDonationTitle(String donationTitle) { this.donationTitle = donationTitle; }

    public String getDonationImage() { return donationImage; }
    public void setDonationImage(String donationImage) { this.donationImage = donationImage; }

    public String getDonorId() { return donorId; }
    public void setDonorId(String donorId) { this.donorId = donorId; }

    public String getRequesterId() { return requesterId; }
    public void setRequesterId(String requesterId) { this.requesterId = requesterId; }

    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) { this.requesterName = requesterName; }

    public String getRequesterMobile() { return requesterMobile; }
    public void setRequesterMobile(String requesterMobile) { this.requesterMobile = requesterMobile; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getRequestStatus() { return requestStatus; }
    public void setRequestStatus(String requestStatus) { this.requestStatus = requestStatus; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
