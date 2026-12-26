-- HireFlow V1: identity and profile
-- Flyway migration for Supabase PostgreSQL. Draft, not yet applied.

create extension if not exists pgcrypto;
create extension if not exists citext;
create extension if not exists pg_trgm;

create table profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    slug citext not null unique
        check (slug ~ '^[a-z0-9][a-z0-9-]{2,59}$'),
    full_name text not null
        check (char_length(full_name) between 1 and 100),
    headline text check (char_length(headline) <= 220),
    about text check (char_length(about) <= 2600),
    location text,
    industry text,
    avatar_path text,
    banner_path text,
    website_url text,
    is_public boolean not null default true,
    open_to_work text not null default 'off'
        check (open_to_work in ('off', 'recruiters', 'everyone')),
    profile_view_mode text not null default 'named'
        check (profile_view_mode in ('named', 'partial', 'private')),
    onboarding_step smallint not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    deleted_at timestamptz
);

create index profiles_name_trgm on profiles
    using gin (full_name gin_trgm_ops);

create table experiences (
    id uuid primary key default gen_random_uuid(),
    profile_id uuid not null references profiles (id) on delete cascade,
    company_id uuid,
    company_name text not null,
    title text not null,
    employment_type text
        check (employment_type in
            ('full_time', 'part_time', 'contract', 'internship',
             'freelance', 'volunteer')),
    location text,
    start_date date not null,
    end_date date,
    description text check (char_length(description) <= 2000),
    position smallint not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (end_date is null or end_date >= start_date)
);

create index experiences_profile
    on experiences (profile_id, start_date desc);

create table educations (
    id uuid primary key default gen_random_uuid(),
    profile_id uuid not null references profiles (id) on delete cascade,
    school_name text not null,
    degree text,
    field_of_study text,
    start_year smallint,
    end_year smallint,
    description text check (char_length(description) <= 1000),
    position smallint not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (end_year is null or start_year is null
           or end_year >= start_year)
);

create index educations_profile on educations (profile_id);

create table skills (
    id uuid primary key default gen_random_uuid(),
    name citext not null unique
        check (char_length(name) between 1 and 80),
    created_at timestamptz not null default now()
);

create index skills_name_trgm on skills
    using gin (name gin_trgm_ops);

create table profile_skills (
    profile_id uuid not null references profiles (id) on delete cascade,
    skill_id uuid not null references skills (id) on delete cascade,
    position smallint not null default 0,
    primary key (profile_id, skill_id)
);

create table experience_skills (
    experience_id uuid not null
        references experiences (id) on delete cascade,
    skill_id uuid not null references skills (id) on delete cascade,
    primary key (experience_id, skill_id)
);

create table projects (
    id uuid primary key default gen_random_uuid(),
    profile_id uuid not null references profiles (id) on delete cascade,
    title text not null,
    description text check (char_length(description) <= 2000),
    url text,
    start_date date,
    end_date date,
    position smallint not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (end_date is null or start_date is null
           or end_date >= start_date)
);

create table certifications (
    id uuid primary key default gen_random_uuid(),
    profile_id uuid not null references profiles (id) on delete cascade,
    name text not null,
    issuer text,
    issue_date date,
    expiry_date date,
    credential_url text,
    position smallint not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table section_visibility (
    profile_id uuid not null references profiles (id) on delete cascade,
    section text not null
        check (section in
            ('about', 'experience', 'education', 'skills',
             'projects', 'certifications', 'contact')),
    visibility text not null default 'public'
        check (visibility in ('public', 'connections', 'only_me')),
    primary key (profile_id, section)
);

create table profile_views (
    viewer_id uuid not null references profiles (id) on delete cascade,
    viewed_id uuid not null references profiles (id) on delete cascade,
    view_mode text not null
        check (view_mode in ('named', 'partial', 'private')),
    viewed_day date not null default current_date,
    primary key (viewer_id, viewed_id, viewed_day),
    check (viewer_id <> viewed_id)
);

alter table profiles enable row level security;
alter table experiences enable row level security;
alter table educations enable row level security;
alter table skills enable row level security;
alter table profile_skills enable row level security;
alter table experience_skills enable row level security;
alter table projects enable row level security;
alter table certifications enable row level security;
alter table section_visibility enable row level security;
alter table profile_views enable row level security;

-- No permissive policies for anon/authenticated roles: all access goes
-- through the Spring API server role. Policies are added only if a
-- client ever needs direct Supabase access, which is not planned.
