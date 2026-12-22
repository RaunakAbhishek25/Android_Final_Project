-- ============================================================================
-- ReuseX Marketplace - Complete Supabase PostgreSQL Schema, RLS & Storage
-- Run this entire script once in Supabase Dashboard -> SQL Editor -> New Query
-- ============================================================================

create extension if not exists "pgcrypto";

-- 1. USERS TABLE
create table if not exists public.users (
    uid uuid primary key references auth.users(id) on delete cascade,
    full_name text not null default '',
    email text unique not null,
    mobile text default '',
    profile_image text default '',
    role text not null default 'USER' check (role in ('USER', 'ADMIN')),
    account_status text not null default 'ACTIVE' check (account_status in ('ACTIVE', 'BLOCKED')),
    city text default 'All India',
    state text default 'All India',
    created_at timestamptz not null default now()
);

-- Helper function to check whether current authenticated user is an active ADMIN
create or replace function public.is_admin()
returns boolean
language sql
security definer
set search_path = public
stable
as $$
    select exists (
        select 1 from public.users
        where uid = auth.uid()
          and role = 'ADMIN'
          and account_status = 'ACTIVE'
    );
$$;

-- Prevent non-admin users from escalating their own role or unblocking themselves
create or replace function public.protect_user_privileged_fields()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if current_user not in ('postgres', 'supabase_admin', 'service_role')
       and current_setting('role', true) <> 'service_role'
       and not public.is_admin() then
        new.role := old.role;
        new.account_status := old.account_status;
    end if;
    return new;
end;
$$;

drop trigger if exists trg_protect_user_privileged_fields on public.users;
create trigger trg_protect_user_privileged_fields
    before update on public.users
    for each row
    execute function public.protect_user_privileged_fields();

-- 2. PRODUCTS TABLE
create table if not exists public.products (
    product_id uuid primary key default gen_random_uuid(),
    seller_id uuid not null references public.users(uid) on delete cascade,
    seller_name text default '',
    seller_mobile text default '',
    product_name text not null,
    description text default '',
    category text not null,
    price double precision not null check (price > 0),
    condition text not null default 'Good',
    images jsonb not null default '[]'::jsonb,
    location text default 'All India',
    city text default 'All India',
    state text default 'All India',
    contact_info text default '',
    approval_status text not null default 'APPROVED' check (approval_status in ('PENDING', 'APPROVED', 'REJECTED')),
    availability_status text not null default 'AVAILABLE' check (availability_status in ('AVAILABLE', 'SOLD')),
    rejection_reason text default '',
    view_count bigint not null default 0,
    featured boolean not null default false,
    created_at timestamptz not null default now()
);

create index if not exists idx_products_status_created on public.products (approval_status, availability_status, created_at desc);
create index if not exists idx_products_seller on public.products (seller_id, created_at desc);

-- 3. DONATIONS TABLE (Always FREE / ₹0)
create table if not exists public.donations (
    donation_id uuid primary key default gen_random_uuid(),
    donor_id uuid not null references public.users(uid) on delete cascade,
    donor_name text default '',
    product_name text not null,
    description text default '',
    category text default 'Other Products',
    condition text default 'Good',
    images jsonb not null default '[]'::jsonb,
    location text default 'All India',
    city text default 'All India',
    state text default 'All India',
    donation_status text not null default 'AVAILABLE' check (donation_status in ('AVAILABLE', 'CLAIMED')),
    created_at timestamptz not null default now()
);

-- 4. DONATION REQUESTS TABLE
create table if not exists public.donation_requests (
    request_id uuid primary key default gen_random_uuid(),
    donation_id uuid not null references public.donations(donation_id) on delete cascade,
    donation_title text default '',
    donation_image text default '',
    donor_id uuid not null references public.users(uid) on delete cascade,
    requester_id uuid not null references public.users(uid) on delete cascade,
    requester_name text default '',
    requester_mobile text default '',
    message text default '',
    request_status text not null default 'PENDING' check (request_status in ('PENDING', 'ACCEPTED', 'REJECTED')),
    created_at timestamptz not null default now()
);

-- 5. ORDERS TABLE
create table if not exists public.orders (
    order_id uuid primary key default gen_random_uuid(),
    buyer_id uuid not null references public.users(uid) on delete cascade,
    buyer_name text default '',
    seller_id uuid not null references public.users(uid) on delete cascade,
    seller_name text default '',
    product_id uuid not null references public.products(product_id) on delete cascade,
    product_name text default '',
    product_image text default '',
    price double precision not null,
    order_status text not null default 'Pending',
    payment_status text not null default 'PAY_ON_DELIVERY',
    payment_method text not null default 'PAY_ON_DELIVERY',
    payment_id text default '',
    shipping_address text default '',
    buyer_mobile text default '',
    created_at timestamptz not null default now()
);

-- 6. FAVORITES (WISHLIST) TABLE
create table if not exists public.favorites (
    favorite_id text primary key,
    user_id uuid not null references public.users(uid) on delete cascade,
    product_id uuid not null references public.products(product_id) on delete cascade,
    created_at timestamptz not null default now()
);

-- 7. CHATS & MESSAGES TABLES
create table if not exists public.chats (
    chat_id text primary key,
    participants jsonb not null default '[]'::jsonb,
    participant_names jsonb not null default '{}'::jsonb,
    product_id text default '',
    product_title text default '',
    last_message text default '',
    last_sender_id text default '',
    unread_counts jsonb not null default '{}'::jsonb,
    updated_at timestamptz not null default now()
);

create table if not exists public.messages (
    message_id uuid primary key default gen_random_uuid(),
    chat_id text not null references public.chats(chat_id) on delete cascade,
    sender_id uuid not null references public.users(uid) on delete cascade,
    message text not null,
    timestamp timestamptz not null default now()
);

create index if not exists idx_messages_chat_time on public.messages (chat_id, timestamp asc);

-- 8. REPORTS TABLE
create table if not exists public.reports (
    report_id uuid primary key default gen_random_uuid(),
    reporter_id uuid not null references public.users(uid) on delete cascade,
    reported_user_id text default '',
    product_id text default '',
    product_name text default '',
    reason text not null,
    status text not null default 'OPEN' check (status in ('OPEN', 'RESOLVED', 'DISMISSED')),
    created_at timestamptz not null default now()
);

-- 9. TRANSACTIONS TABLE
create table if not exists public.transactions (
    transaction_id uuid primary key default gen_random_uuid(),
    order_id uuid not null references public.orders(order_id) on delete cascade,
    buyer_id text not null,
    seller_id text not null,
    amount double precision not null,
    currency text not null default 'INR',
    payment_status text not null,
    gateway_payment_id text default '',
    created_at timestamptz not null default now()
);

-- 10. CATEGORIES TABLE
create table if not exists public.categories (
    category_id text primary key,
    name text not null,
    subtitle text default '',
    active boolean not null default true
);

insert into public.categories (category_id, name, subtitle, active) values
    ('electronics', 'Electronics', 'Gadgets, cameras & audio', true),
    ('smartphones', 'Smartphones', 'Phones & tablets', true),
    ('laptops', 'Laptops', 'Notebooks & desktops', true),
    ('furniture', 'Furniture', 'Desks, chairs & sofas', true),
    ('clothing', 'Clothing', 'Apparel & footwear', true),
    ('books', 'Books', 'Textbooks & novels', true),
    ('home_appliances', 'Home Appliances', 'Kitchen & home care', true),
    ('sports_equipment', 'Sports Equipment', 'Cycles, fitness & gear', true),
    ('accessories', 'Accessories', 'Watches, bags & cables', true),
    ('toys', 'Toys', 'Games & kids items', true),
    ('other_products', 'Other Products', 'Everything else', true)
on conflict (category_id) do nothing;

-- 11. SELLER REVIEWS TABLE
create table if not exists public.seller_reviews (
    review_id uuid primary key default gen_random_uuid(),
    order_id uuid unique not null references public.orders(order_id) on delete cascade,
    product_id uuid not null references public.products(product_id) on delete cascade,
    seller_id uuid not null references public.users(uid) on delete cascade,
    buyer_id uuid not null references public.users(uid) on delete cascade,
    buyer_name text default '',
    rating integer not null check (rating >= 1 and rating <= 5),
    comment text default '',
    created_at timestamptz not null default now()
);

create index if not exists idx_seller_reviews_seller on public.seller_reviews (seller_id, created_at desc);

-- ============================================================================
-- ROW LEVEL SECURITY (RLS) POLICIES
-- ============================================================================

alter table public.users enable row level security;
alter table public.products enable row level security;
alter table public.donations enable row level security;
alter table public.donation_requests enable row level security;
alter table public.orders enable row level security;
alter table public.favorites enable row level security;
alter table public.chats enable row level security;
alter table public.messages enable row level security;
alter table public.reports enable row level security;
alter table public.transactions enable row level security;
alter table public.categories enable row level security;
alter table public.seller_reviews enable row level security;

-- Users policies
drop policy if exists "users_select_authenticated" on public.users;
create policy "users_select_authenticated" on public.users
    for select to authenticated using (true);

drop policy if exists "users_insert_self_only" on public.users;
create policy "users_insert_self_only" on public.users
    for insert to authenticated
    with check (auth.uid() = uid and role = 'USER' and account_status = 'ACTIVE');

drop policy if exists "users_update_self_or_admin" on public.users;
create policy "users_update_self_or_admin" on public.users
    for update to authenticated
    using (auth.uid() = uid or public.is_admin())
    with check (auth.uid() = uid or public.is_admin());

-- Products policies
drop policy if exists "products_select" on public.products;
create policy "products_select" on public.products
    for select to authenticated, anon
    using (approval_status = 'APPROVED' or auth.uid() = seller_id or public.is_admin());

drop policy if exists "products_insert" on public.products;
create policy "products_insert" on public.products
    for insert to authenticated
    with check (auth.uid() = seller_id);

drop policy if exists "products_update" on public.products;
create policy "products_update" on public.products
    for update to authenticated
    using (auth.uid() = seller_id or public.is_admin() or availability_status = 'AVAILABLE')
    with check (auth.uid() = seller_id or public.is_admin() or availability_status = 'SOLD');

drop policy if exists "products_delete" on public.products;
create policy "products_delete" on public.products
    for delete to authenticated
    using (auth.uid() = seller_id or public.is_admin());

-- Donations policies
drop policy if exists "donations_select" on public.donations;
create policy "donations_select" on public.donations
    for select to authenticated, anon using (true);

drop policy if exists "donations_insert" on public.donations;
create policy "donations_insert" on public.donations
    for insert to authenticated with check (auth.uid() = donor_id);

drop policy if exists "donations_update" on public.donations;
create policy "donations_update" on public.donations
    for update to authenticated
    using (auth.uid() = donor_id or public.is_admin());

-- Donation Requests policies
drop policy if exists "donation_requests_select" on public.donation_requests;
create policy "donation_requests_select" on public.donation_requests
    for select to authenticated
    using (auth.uid() = donor_id or auth.uid() = requester_id or public.is_admin());

drop policy if exists "donation_requests_insert" on public.donation_requests;
create policy "donation_requests_insert" on public.donation_requests
    for insert to authenticated
    with check (auth.uid() = requester_id);

drop policy if exists "donation_requests_update" on public.donation_requests;
create policy "donation_requests_update" on public.donation_requests
    for update to authenticated
    using (auth.uid() = donor_id or public.is_admin());

-- Orders policies
drop policy if exists "orders_select" on public.orders;
create policy "orders_select" on public.orders
    for select to authenticated
    using (auth.uid() = buyer_id or auth.uid() = seller_id or public.is_admin());

drop policy if exists "orders_insert" on public.orders;
create policy "orders_insert" on public.orders
    for insert to authenticated
    with check (auth.uid() = buyer_id);

drop policy if exists "orders_update" on public.orders;
create policy "orders_update" on public.orders
    for update to authenticated
    using (auth.uid() = buyer_id or auth.uid() = seller_id or public.is_admin());

-- Favorites policies
drop policy if exists "favorites_all_self" on public.favorites;
create policy "favorites_all_self" on public.favorites
    for all to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- Chats & Messages policies
drop policy if exists "chats_participants" on public.chats;
create policy "chats_participants" on public.chats
    for all to authenticated
    using (participants @> to_jsonb(auth.uid()::text) or public.is_admin())
    with check (participants @> to_jsonb(auth.uid()::text));

drop policy if exists "messages_participants" on public.messages;
create policy "messages_participants" on public.messages
    for all to authenticated
    using (
        exists (
            select 1 from public.chats c
            where c.chat_id = messages.chat_id
              and c.participants @> to_jsonb(auth.uid()::text)
        ) or public.is_admin()
    )
    with check (auth.uid() = sender_id);

-- Reports policies
drop policy if exists "reports_insert" on public.reports;
create policy "reports_insert" on public.reports
    for insert to authenticated
    with check (auth.uid() = reporter_id);

drop policy if exists "reports_admin" on public.reports;
create policy "reports_admin" on public.reports
    for select to authenticated using (auth.uid() = reporter_id or public.is_admin());

drop policy if exists "reports_admin_update" on public.reports;
create policy "reports_admin_update" on public.reports
    for update to authenticated using (public.is_admin());

-- Transactions policies
drop policy if exists "transactions_select" on public.transactions;
create policy "transactions_select" on public.transactions
    for select to authenticated
    using (auth.uid()::text = buyer_id or auth.uid()::text = seller_id or public.is_admin());

drop policy if exists "transactions_insert" on public.transactions;
create policy "transactions_insert" on public.transactions
    for insert to authenticated
    with check (auth.uid()::text = buyer_id);

-- Categories policies
drop policy if exists "categories_read_all" on public.categories;
create policy "categories_read_all" on public.categories
    for select to authenticated, anon using (true);

drop policy if exists "categories_admin_write" on public.categories;
create policy "categories_admin_write" on public.categories
    for all to authenticated
    using (public.is_admin())
    with check (public.is_admin());

-- Seller Reviews policies
drop policy if exists "seller_reviews_select_all" on public.seller_reviews;
create policy "seller_reviews_select_all" on public.seller_reviews
    for select to authenticated, anon using (true);

drop policy if exists "seller_reviews_insert_buyer" on public.seller_reviews;
create policy "seller_reviews_insert_buyer" on public.seller_reviews
    for insert to authenticated
    with check (auth.uid() = buyer_id and buyer_id <> seller_id);

-- Atomic product view counter RPC (safe for buyers & guests)
create or replace function public.increment_product_view(p_product_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
    update public.products
    set view_count = view_count + 1
    where product_id = p_product_id;
end;
$$;

-- Atomic order cancellation + safe product relisting RPC (for Buyer, Seller, or Admin)
create or replace function public.cancel_order_and_relist(p_order_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_order record;
begin
    select order_id, buyer_id, seller_id, product_id, order_status
    into v_order
    from public.orders
    where order_id = p_order_id
    for update;

    if not found then
        raise exception 'Order not found';
    end if;

    if auth.uid() is null or (
        auth.uid() <> v_order.buyer_id
        and auth.uid() <> v_order.seller_id
        and not public.is_admin()
    ) then
        raise exception 'Not authorized to cancel this order';
    end if;

    if v_order.order_status not in ('Pending', 'Confirmed') then
        raise exception 'Only Pending or Confirmed orders can be cancelled';
    end if;

    update public.orders
    set order_status = 'Cancelled'
    where order_id = p_order_id;

    if not exists (
        select 1 from public.orders
        where product_id = v_order.product_id
          and order_id <> p_order_id
          and order_status <> 'Cancelled'
    ) then
        update public.products
        set availability_status = 'AVAILABLE'
        where product_id = v_order.product_id;
    end if;
end;
$$;

-- ============================================================================
-- TABLE PERMISSIONS (Required when "Grant API access automatically" is off)
-- ============================================================================

grant usage on schema public to anon, authenticated;
grant execute on function public.is_admin() to anon, authenticated;
grant execute on function public.increment_product_view(uuid) to anon, authenticated;
grant execute on function public.cancel_order_and_relist(uuid) to authenticated;
grant select on public.products, public.donations, public.categories, public.seller_reviews to anon;
grant select, insert, update, delete on all tables in schema public to authenticated;
grant usage, select on all sequences in schema public to anon, authenticated;

-- ============================================================================
-- STORAGE BUCKET FOR PRODUCT, DONATION & PROFILE PHOTOS
-- ============================================================================

insert into storage.buckets (id, name, public)
values ('reusex-media', 'reusex-media', true)
on conflict (id) do nothing;

drop policy if exists "media_public_read" on storage.objects;
create policy "media_public_read" on storage.objects
    for select to public
    using (bucket_id = 'reusex-media');

drop policy if exists "media_authenticated_upload" on storage.objects;
create policy "media_authenticated_upload" on storage.objects
    for insert to authenticated
    with check (bucket_id = 'reusex-media');

drop policy if exists "media_authenticated_update" on storage.objects;
create policy "media_authenticated_update" on storage.objects
    for update to authenticated
    using (bucket_id = 'reusex-media');

-- ============================================================================
-- HOW TO PROMOTE AN ADMIN ACCOUNT (Run AFTER signing up that email in the app):
--   update public.users set role = 'ADMIN' where email = 'admin@reusex.com';
-- ============================================================================
