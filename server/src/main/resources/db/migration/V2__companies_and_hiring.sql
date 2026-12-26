-- HireFlow V2: companies and hiring core
-- Flyway migration for Supabase PostgreSQL.

create table companies (
    id uuid primary key default gen_random_uuid(),
    slug citext not null unique
        check (slug ~ '^[a-z0-9][a-z0-9-]{2,59}$'),
    name text not null check (char_length(name) between 1 and 120),
    tagline text check (char_length(tagline) <= 160),
    about text check (char_length(about) <= 4000),
    website_url text,
    logo_path text,
    banner_path text,
    industry text,
    size_range text
        check (size_range in
            ('1-10', '11-50', '51-200', '201-500', '501-1000',
             '1001-5000', '5001-10000', '10001+')),
    headquarters text,
    domain_verified_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    deleted_at timestamptz
);

create index companies_name_trgm on companies
    using gin (name gin_trgm_ops);

create table company_members (
    company_id uuid not null references companies (id) on delete cascade,
    profile_id uuid not null references profiles (id) on delete cascade,
    role text not null check (role in ('owner', 'editor', 'analyst')),
    created_at timestamptz not null default now(),
    primary key (company_id, profile_id)
);

create index company_members_profile
    on company_members (profile_id, role);

-- Link profile experience to a company page when one exists.
alter table experiences
    add constraint experiences_company_fk
    foreign key (company_id) references companies (id)
    on delete set null;

create table jobs (
    id uuid primary key default gen_random_uuid(),
    posted_by uuid not null references profiles (id),
    company_id uuid references companies (id) on delete set null,
    title text not null check (char_length(title) between 1 and 160),
    description text not null
        check (char_length(description) between 1 and 10000),
    location text,
    workplace text not null
        check (workplace in ('onsite', 'hybrid', 'remote')),
    job_type text not null
        check (job_type in
            ('full_time', 'part_time', 'contract', 'internship',
             'freelance', 'temporary', 'volunteer')),
    level text
        check (level in
            ('internship', 'entry', 'associate', 'mid_senior',
             'director', 'executive')),
    salary_min integer check (salary_min is null or salary_min >= 0),
    salary_max integer check (salary_max is null or salary_max >= 0),
    currency char(3),
    apply_url text,
    status text not null default 'draft'
        check (status in
            ('draft', 'open', 'paused', 'closed', 'expired', 'removed')),
    published_at timestamptz,
    expires_at timestamptz,
    last_reviewed_at timestamptz,
    search tsvector generated always as (
        setweight(to_tsvector('simple', title), 'A') ||
        setweight(to_tsvector('simple', description), 'B')
    ) stored,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (salary_min is null or salary_max is null
           or salary_min <= salary_max),
    check ((salary_min is null and salary_max is null)
           or currency is not null),
    check (expires_at is null or published_at is null
           or expires_at > published_at)
);

create index jobs_search on jobs using gin (search);
create index jobs_open_recent on jobs (published_at desc, id desc)
    where status = 'open';
create index jobs_company_status on jobs (company_id, status);
create index jobs_poster_status on jobs (posted_by, status);

create table job_questions (
    id uuid primary key default gen_random_uuid(),
    job_id uuid not null references jobs (id) on delete cascade,
    prompt text not null check (char_length(prompt) between 1 and 300),
    kind text not null
        check (kind in ('yes_no', 'text', 'number', 'single_choice')),
    options jsonb,
    must_have boolean not null default false,
    expected jsonb,
    position smallint not null default 0,
    created_at timestamptz not null default now(),
    check (kind <> 'single_choice' or options is not null)
);

create index job_questions_job on job_questions (job_id, position);

create table resumes (
    id uuid primary key default gen_random_uuid(),
    owner_id uuid not null references profiles (id) on delete cascade,
    storage_path text not null,
    file_name text not null,
    mime text not null
        check (mime in
            ('application/pdf',
             'application/msword',
             'application/vnd.openxmlformats-officedocument.wordprocessingml.document')),
    size_bytes integer not null
        check (size_bytes > 0 and size_bytes <= 5242880),
    is_default boolean not null default false,
    created_at timestamptz not null default now(),
    deleted_at timestamptz
);

create index resumes_owner on resumes (owner_id)
    where deleted_at is null;
create unique index resumes_one_default on resumes (owner_id)
    where is_default and deleted_at is null;

create table applications (
    id uuid primary key default gen_random_uuid(),
    job_id uuid not null references jobs (id),
    applicant_id uuid not null references profiles (id) on delete cascade,
    resume_id uuid references resumes (id) on delete set null,
    cover_note text check (char_length(cover_note) <= 2000),
    status text not null default 'submitted'
        check (status in
            ('submitted', 'viewed', 'shortlisted', 'interview',
             'offer', 'hired', 'rejected', 'withdrawn')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (job_id, applicant_id)
);

create index applications_pipeline
    on applications (job_id, status, created_at);
create index applications_mine
    on applications (applicant_id, created_at desc);

create table application_answers (
    application_id uuid not null
        references applications (id) on delete cascade,
    question_id uuid not null
        references job_questions (id) on delete cascade,
    value jsonb not null,
    primary key (application_id, question_id)
);

create table application_events (
    id uuid primary key default gen_random_uuid(),
    application_id uuid not null
        references applications (id) on delete cascade,
    from_status text,
    to_status text not null,
    actor_id uuid references profiles (id) on delete set null,
    note_private text,
    created_at timestamptz not null default now()
);

create index application_events_app
    on application_events (application_id, created_at);

alter table companies enable row level security;
alter table company_members enable row level security;
alter table jobs enable row level security;
alter table job_questions enable row level security;
alter table resumes enable row level security;
alter table applications enable row level security;
alter table application_answers enable row level security;
alter table application_events enable row level security;
