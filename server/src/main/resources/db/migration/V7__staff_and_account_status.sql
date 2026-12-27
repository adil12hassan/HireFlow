-- HireFlow V7: staff flag and account status for moderation.
-- Flyway is baselined at V6 (V1-V6 were hand-applied), so this
-- migration runs automatically on the next server boot.

alter table profiles
    add column is_staff boolean not null default false,
    add column account_status text not null default 'active'
        check (account_status in ('active', 'restricted', 'suspended'));

create index profiles_staff on profiles (is_staff) where is_staff;
create index profiles_account_status on profiles (account_status)
    where account_status <> 'active';
