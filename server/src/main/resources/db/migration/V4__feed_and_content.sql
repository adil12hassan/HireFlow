-- HireFlow V4: feed and content
-- Flyway migration for Supabase PostgreSQL.

create table posts (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references profiles (id) on delete cascade,
    company_id uuid references companies (id) on delete cascade,
    body text check (char_length(body) <= 3000),
    audience text not null default 'public'
        check (audience in ('public', 'connections')),
    comments_enabled boolean not null default true,
    reaction_count integer not null default 0 check (reaction_count >= 0),
    comment_count integer not null default 0 check (comment_count >= 0),
    search tsvector generated always as (
        to_tsvector('simple', coalesce(body, ''))
    ) stored,
    created_at timestamptz not null default now(),
    edited_at timestamptz,
    deleted_at timestamptz,
    check (body is not null or company_id is not null)
);

create index posts_feed_recent on posts (created_at desc, id desc)
    where deleted_at is null;
create index posts_author_recent on posts (author_id, created_at desc)
    where deleted_at is null;
create index posts_company_recent on posts (company_id, created_at desc)
    where deleted_at is null and company_id is not null;
create index posts_search on posts using gin (search);

create table post_media (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references posts (id) on delete cascade,
    storage_path text not null,
    mime text not null
        check (mime in
            ('image/jpeg', 'image/png', 'image/webp', 'image/gif')),
    width integer check (width is null or width > 0),
    height integer check (height is null or height > 0),
    alt_text text check (char_length(alt_text) <= 300),
    position smallint not null default 0,
    created_at timestamptz not null default now(),
    unique (post_id, position)
);

create table reactions (
    post_id uuid not null references posts (id) on delete cascade,
    profile_id uuid not null references profiles (id) on delete cascade,
    kind text not null default 'like'
        check (kind in ('like', 'celebrate', 'support', 'insightful')),
    created_at timestamptz not null default now(),
    primary key (post_id, profile_id)
);

create index reactions_profile on reactions (profile_id, created_at desc);

create table comments (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references posts (id) on delete cascade,
    author_id uuid not null references profiles (id) on delete cascade,
    parent_id uuid references comments (id) on delete cascade,
    body text not null check (char_length(body) between 1 and 2000),
    created_at timestamptz not null default now(),
    edited_at timestamptz,
    deleted_at timestamptz
);

create index comments_post on comments (post_id, created_at)
    where deleted_at is null;
create index comments_parent on comments (parent_id, created_at)
    where parent_id is not null and deleted_at is null;

create table saves (
    profile_id uuid not null references profiles (id) on delete cascade,
    post_id uuid references posts (id) on delete cascade,
    job_id uuid references jobs (id) on delete cascade,
    created_at timestamptz not null default now(),
    check (num_nonnulls(post_id, job_id) = 1)
);

create unique index saves_post_unique on saves (profile_id, post_id)
    where post_id is not null;
create unique index saves_job_unique on saves (profile_id, job_id)
    where job_id is not null;
create index saves_profile_recent on saves (profile_id, created_at desc);

alter table posts enable row level security;
alter table post_media enable row level security;
alter table reactions enable row level security;
alter table comments enable row level security;
alter table saves enable row level security;
