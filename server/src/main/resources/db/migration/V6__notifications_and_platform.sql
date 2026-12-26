-- HireFlow V6: notifications and platform
-- Flyway migration for Supabase PostgreSQL.

create table notifications (
    id uuid primary key default gen_random_uuid(),
    recipient_id uuid not null references profiles (id) on delete cascade,
    type text not null
        check (type in
            ('connection_request', 'connection_accepted', 'follow',
             'reaction', 'comment', 'mention', 'message',
             'message_request', 'job_alert', 'application_update',
             'application_received', 'company_activity', 'security')),
    actor_id uuid references profiles (id) on delete set null,
    target_type text,
    target_id uuid,
    group_key text not null,
    actor_count integer not null default 1 check (actor_count >= 1),
    read_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create unique index notifications_unread_group
    on notifications (recipient_id, group_key)
    where read_at is null;
create index notifications_inbox
    on notifications (recipient_id, read_at, created_at desc);

create table notification_prefs (
    profile_id uuid not null references profiles (id) on delete cascade,
    type text not null,
    channel text not null
        check (channel in ('in_app', 'email', 'push')),
    enabled boolean not null default true,
    primary key (profile_id, type, channel)
);

create table device_tokens (
    id uuid primary key default gen_random_uuid(),
    profile_id uuid not null references profiles (id) on delete cascade,
    platform text not null check (platform in ('android', 'ios', 'web')),
    token text not null unique,
    last_seen_at timestamptz not null default now(),
    created_at timestamptz not null default now()
);

create index device_tokens_profile on device_tokens (profile_id);

create table job_alerts (
    id uuid primary key default gen_random_uuid(),
    profile_id uuid not null references profiles (id) on delete cascade,
    query jsonb not null,
    frequency text not null default 'daily'
        check (frequency in ('daily', 'weekly')),
    channels text[] not null default array['in_app', 'email'],
    last_run_at timestamptz,
    created_at timestamptz not null default now()
);

create index job_alerts_profile on job_alerts (profile_id);
create index job_alerts_due on job_alerts (frequency, last_run_at);

create table outbox (
    id uuid primary key default gen_random_uuid(),
    topic text not null,
    payload jsonb not null,
    available_at timestamptz not null default now(),
    processed_at timestamptz,
    attempts integer not null default 0 check (attempts >= 0),
    last_error text,
    created_at timestamptz not null default now()
);

create index outbox_pending on outbox (available_at, created_at)
    where processed_at is null;

create table moderation_actions (
    id uuid primary key default gen_random_uuid(),
    staff_id uuid not null references profiles (id),
    report_id uuid references reports (id) on delete set null,
    action text not null
        check (action in
            ('warn', 'remove_content', 'restrict', 'suspend',
             'restore', 'dismiss_report')),
    target_type text not null,
    target_id uuid not null,
    reason text,
    created_at timestamptz not null default now()
);

create index moderation_actions_target
    on moderation_actions (target_type, target_id, created_at desc);

create table audit_log (
    id uuid primary key default gen_random_uuid(),
    actor_id uuid references profiles (id) on delete set null,
    action text not null,
    target_type text,
    target_id uuid,
    metadata jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now()
);

create index audit_log_target
    on audit_log (target_type, target_id, created_at desc);
create index audit_log_actor
    on audit_log (actor_id, created_at desc);

alter table notifications enable row level security;
alter table notification_prefs enable row level security;
alter table device_tokens enable row level security;
alter table job_alerts enable row level security;
alter table outbox enable row level security;
alter table moderation_actions enable row level security;
alter table audit_log enable row level security;
