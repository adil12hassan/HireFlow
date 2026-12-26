-- HireFlow V5: messaging
-- Flyway migration for Supabase PostgreSQL.

create table conversations (
    id uuid primary key default gen_random_uuid(),
    is_group boolean not null default false,
    direct_key text unique,
    last_message_at timestamptz,
    created_at timestamptz not null default now(),
    check (is_group or direct_key is not null)
);

create index conversations_recent
    on conversations (last_message_at desc nulls last);

create table conversation_members (
    conversation_id uuid not null
        references conversations (id) on delete cascade,
    profile_id uuid not null references profiles (id) on delete cascade,
    state text not null default 'active'
        check (state in ('active', 'request', 'declined')),
    last_read_at timestamptz,
    muted boolean not null default false,
    joined_at timestamptz not null default now(),
    primary key (conversation_id, profile_id)
);

create index conversation_members_inbox
    on conversation_members (profile_id, state);

create table messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null
        references conversations (id) on delete cascade,
    sender_id uuid not null references profiles (id),
    body text not null check (char_length(body) between 1 and 8000),
    client_id uuid not null,
    created_at timestamptz not null default now(),
    deleted_at timestamptz,
    unique (sender_id, client_id)
);

create index messages_thread
    on messages (conversation_id, created_at desc, id desc);

alter table conversations enable row level security;
alter table conversation_members enable row level security;
alter table messages enable row level security;
