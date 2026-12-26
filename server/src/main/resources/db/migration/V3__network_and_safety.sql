-- HireFlow V3: network and safety
-- Flyway migration for Supabase PostgreSQL.

create table connections (
    id uuid primary key default gen_random_uuid(),
    requester_id uuid not null references profiles (id) on delete cascade,
    addressee_id uuid not null references profiles (id) on delete cascade,
    status text not null default 'pending'
        check (status in
            ('pending', 'accepted', 'ignored', 'withdrawn', 'removed')),
    note text check (char_length(note) <= 300),
    responded_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (requester_id <> addressee_id)
);

-- One row per pair, whoever sent the request.
create unique index connections_pair on connections
    (least(requester_id, addressee_id),
     greatest(requester_id, addressee_id));
create index connections_inbox
    on connections (addressee_id, status, created_at desc);
create index connections_sent
    on connections (requester_id, status, created_at desc);

create table follows (
    follower_id uuid not null references profiles (id) on delete cascade,
    target_profile_id uuid references profiles (id) on delete cascade,
    target_company_id uuid references companies (id) on delete cascade,
    created_at timestamptz not null default now(),
    check (num_nonnulls(target_profile_id, target_company_id) = 1),
    check (target_profile_id is null
           or target_profile_id <> follower_id)
);

create unique index follows_profile_unique on follows
    (follower_id, target_profile_id)
    where target_profile_id is not null;
create unique index follows_company_unique on follows
    (follower_id, target_company_id)
    where target_company_id is not null;
create index follows_target_profile
    on follows (target_profile_id) where target_profile_id is not null;
create index follows_target_company
    on follows (target_company_id) where target_company_id is not null;

create table blocks (
    blocker_id uuid not null references profiles (id) on delete cascade,
    blocked_id uuid not null references profiles (id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (blocker_id, blocked_id),
    check (blocker_id <> blocked_id)
);

create index blocks_reverse on blocks (blocked_id, blocker_id);

create table reports (
    id uuid primary key default gen_random_uuid(),
    reporter_id uuid not null references profiles (id) on delete cascade,
    target_type text not null
        check (target_type in
            ('profile', 'post', 'comment', 'job', 'company', 'message')),
    target_id uuid not null,
    reason text not null
        check (reason in
            ('spam', 'harassment', 'fake_profile', 'fake_job',
             'scam', 'inappropriate', 'other')),
    details text check (char_length(details) <= 1000),
    status text not null default 'open'
        check (status in ('open', 'reviewing', 'actioned', 'dismissed')),
    created_at timestamptz not null default now(),
    resolved_at timestamptz
);

create index reports_queue on reports (status, created_at);
create index reports_target on reports (target_type, target_id);

alter table connections enable row level security;
alter table follows enable row level security;
alter table blocks enable row level security;
alter table reports enable row level security;
