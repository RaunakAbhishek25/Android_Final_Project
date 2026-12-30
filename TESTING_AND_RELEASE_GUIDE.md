# ReuseX – Testing, APK & Play Store AAB Guide

## 1. Functional & Security Verification Checklist (12 Scenarios)

1. **New User Registration**: Open Welcome → Create User Account → fill Name, Email, 10-digit Indian Mobile, Password → verify `users/{uid}` is created with `role: "USER"` and `accountStatus: "ACTIVE"` and verification email is sent.
2. **Normal User Login**: Verify email link → Login via User Login → lands on `MainActivity` (User Dashboard).
3. **Admin Login**: Sign in via **Admin Login Portal** with the Custom-Claim Admin account → verifies token claim (`admin: true` / `role: "ADMIN"`) → opens `AdminDashboardActivity`.
4. **Normal User Attempting Admin Login**: Sign in on `AdminLoginActivity` with a normal USER email/password → immediately signs out and displays `"Access Denied! You are not authorized as an Admin."`.
5. **Unauthorized Admin Activity Access**: While signed in as a normal USER, attempt to launch an admin activity directly via ADB:
   ```bash
   adb shell am start -n com.reusex.app.debug/com.reusex.app.admin.AdminDashboardActivity
   ```
   `BaseAdminActivity` immediately blocks access, shows `"Access Denied! You are not authorized as an Admin."`, and calls `finish()`.
6. **Product Upload**: Tap `Sell (+)` → Sell a Second-Hand Product → enter ₹ price, category, condition, description, photos → listing is saved with `approvalStatus: "PENDING"`.
7. **Product Approval**: Log in as Admin → Product Moderation → Approve listing → listing becomes visible in `HomeFragment` and `MarketplaceActivity` with ₹ INR formatting.
8. **Product Purchase**: Open a product → Buy Now → Checkout (₹) → place Pay-on-Delivery/Meetup order (or verified Razorpay order) → check `OrdersActivity` & `OrderDetailsActivity`.
9. **Donation Request**: Open Donations tab → Donate an Item (`FREE (₹0)`) → switch account → Request This Item → donor accepts request in `DonationRequestsActivity`.
10. **Real-Time Chat**: Open Product Details → Contact Seller → send messages → verify real-time updates in `ChatActivity` & `ChatListActivity`.
11. **Logout**: Profile → Logout → clears session and returns to `WelcomeActivity`.
12. **Firebase Security Rules**: Test unauthenticated or cross-user writes against `firestore.rules` (e.g., attempting to update `role` to `ADMIN` or `approvalStatus` to `APPROVED` from a USER account is rejected with `PERMISSION_DENIED`).

---

## 2. Building Debug & Release APKs

### Debug APK
```powershell
.\gradlew.bat assembleDebug
```
Output: `app\build\outputs\apk\debug\app-debug.apk`

Install on a connected physical Android phone (USB Debugging enabled):
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### Signed Release APK
1. Generate a release keystore (keep it safe & private):
   ```powershell
   keytool -genkey -v -keystore reusex-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias reusex
   ```
2. Configure `signingConfigs.release` in `app/build.gradle` (reading passwords from `local.properties` or environment variables).
3. Build Release APK:
   ```powershell
   .\gradlew.bat assembleRelease
   ```
   Output: `app\build\outputs\apk\release\app-release.apk`

---

## 3. Google Play Store `.aab` (Android App Bundle) Guide
1. Replace `app/google-services.json` with your production Firebase project configuration.
2. Add your Play App Signing / Upload Key SHA-1 and SHA-256 fingerprints in **Firebase Console → Project Settings → Your Apps**.
3. Increment `versionCode` and `versionName` in `app/build.gradle`.
4. Build the signed App Bundle:
   ```powershell
   .\gradlew.bat bundleRelease
   ```
   Output: `app\build\outputs\bundle\release\app-release.aab`
5. Upload `app-release.aab` to **Google Play Console → Testing → Internal testing** (or Production), complete the Data Safety form (Firebase Auth, Firestore, Storage, optional Coarse Location), and submit for review.
