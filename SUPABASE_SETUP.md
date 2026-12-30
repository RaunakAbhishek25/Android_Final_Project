# ReuseX – Free Supabase Backend Setup Guide

Follow these 4 easy steps (100% free, no credit card required) to connect **ReuseX** to your live Supabase PostgreSQL database, Authentication, and Image Storage:

## 1. Create a Free Supabase Project
1. Go to [https://supabase.com](https://supabase.com) and sign in (GitHub or Google).
2. Click **New Project**, choose an Organization, enter Name `ReuseX`, set a strong database password, select a nearby region (e.g. **Mumbai / ap-south-1**), and click **Create new project**.

## 2. Run the SQL Schema
1. In the left sidebar, open **SQL Editor** → **New Query**.
2. Copy the entire contents of `supabase/schema.sql` from this project and paste it into the editor.
3. Click **Run** (Ctrl+Enter). This creates all 11 tables, Row Level Security (RLS) policies, default categories, and the `reusex-media` Storage bucket automatically.

## 3. Disable Email Confirmation (Recommended for Instant Signup)
1. In Supabase Dashboard, go to **Authentication** → **Providers** → **Email**.
2. Turn **OFF** **Confirm email** (so new users can register and immediately use the app without clicking an email link) and click **Save**.

## 4. Paste Your Project URL & Anon Key into the App
1. Go to **Project Settings** (gear icon) → **API** (or **Data API** / **API Keys**).
2. Copy:
   - **Project URL** (looks like `https://abcdefghijkl.supabase.co`)
   - **anon public** key (or publishable key)
3. Open `gradle.properties` in this Android Studio project and paste them:
   ```properties
   REUSEX_SUPABASE_URL=https://YOUR_PROJECT_ID.supabase.co
   REUSEX_SUPABASE_ANON_KEY=YOUR_SUPABASE_ANON_KEY
   ```
4. Sync Gradle and Run the app!

> **Note:** Until `REUSEX_SUPABASE_URL` and `REUSEX_SUPABASE_ANON_KEY` are filled in, ReuseX automatically runs in offline demo mode (`LocalDataStore`) so the app never crashes.

## 5. Create Your Admin Account
1. Register a normal account in the app with your admin email (e.g. `admin@reusex.com`).
2. In Supabase **SQL Editor**, run:
   ```sql
   update public.users set role = 'ADMIN' where email = 'admin@reusex.com';
   ```
3. Log out and long-press the ReuseX logo on the Welcome/Login screen to enter **Admin Secure Portal** with that email & password!
