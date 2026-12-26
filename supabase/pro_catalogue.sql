-- Separate Pro project only. Run after review in a new, isolated Supabase project.
-- Public polling-centre directory metadata; no voter, contact, preference, or attendance records.
begin;
create table if not exists public.pro_accounts (
  user_id uuid primary key references auth.users(id) on delete cascade,
  role text not null check (role in ('master_admin','admin','operator')),
  enabled boolean not null default false
);
create table if not exists public.pro_scope_grants (
  user_id uuid not null references public.pro_accounts(user_id) on delete cascade,
  state_code text not null,
  election_key text not null,
  lok_sabha text not null,
  vidhan_sabha text not null,
  primary key (user_id,state_code,election_key,lok_sabha,vidhan_sabha)
);
create table if not exists public.pro_polling_centres (
  state_code text not null, election_key text not null,
  lok_sabha text not null, vidhan_sabha text not null,
  sector text not null, part_no integer not null check (part_no > 0),
  centre_name text not null check (length(centre_name) between 1 and 200),
  primary key (state_code,election_key,lok_sabha,vidhan_sabha,sector,part_no)
);
-- Legacy assembly scope rows are preserved but do not authorize a centre.
-- Explicit per-centre grants are new, initially empty, and require trusted setup.
create table if not exists public.pro_centre_grants_v172 (
  user_id uuid not null references public.pro_accounts(user_id) on delete cascade,
  state_code text not null, election_key text not null,
  lok_sabha text not null, vidhan_sabha text not null,
  sector text not null, part_no integer not null check (part_no > 0),
  primary key (user_id,state_code,election_key,lok_sabha,vidhan_sabha,sector,part_no),
  foreign key (state_code,election_key,lok_sabha,vidhan_sabha,sector,part_no)
    references public.pro_polling_centres(state_code,election_key,lok_sabha,vidhan_sabha,sector,part_no)
);
alter table public.pro_centre_grants_v172 enable row level security;
alter table public.pro_accounts enable row level security;
alter table public.pro_scope_grants enable row level security;
alter table public.pro_polling_centres enable row level security;
revoke all on public.pro_accounts,public.pro_scope_grants,public.pro_polling_centres,public.pro_centre_grants_v172 from public,anon,authenticated;
grant select on public.pro_accounts,public.pro_scope_grants,public.pro_polling_centres,public.pro_centre_grants_v172 to authenticated;
drop policy if exists pro_read_own_account on public.pro_accounts;
create policy pro_read_own_account on public.pro_accounts for select to authenticated using (user_id = (select auth.uid()));
drop policy if exists pro_read_own_grants on public.pro_scope_grants;
create policy pro_read_own_grants on public.pro_scope_grants for select to authenticated using (user_id = (select auth.uid()));
drop policy if exists pro_read_own_centre_grants_v172 on public.pro_centre_grants_v172;
create policy pro_read_own_centre_grants_v172 on public.pro_centre_grants_v172 for select to authenticated using (
  user_id = (select auth.uid()) and exists
    (select 1 from public.pro_accounts a where a.user_id=(select auth.uid()) and a.enabled)
);
drop policy if exists pro_read_assigned_catalogue on public.pro_polling_centres;
create policy pro_read_assigned_catalogue on public.pro_polling_centres for select to authenticated using (
  exists (select 1 from public.pro_accounts a
    join public.pro_centre_grants_v172 g on g.user_id=a.user_id
    where a.user_id=(select auth.uid()) and a.enabled
      and g.state_code=pro_polling_centres.state_code and g.election_key=pro_polling_centres.election_key
      and g.lok_sabha=pro_polling_centres.lok_sabha and g.vidhan_sabha=pro_polling_centres.vidhan_sabha
      and g.sector=pro_polling_centres.sector and g.part_no=pro_polling_centres.part_no)
);
-- No ordinary client inserts/updates/deletes. Set explicit grants through reviewed administrator setup only.
commit;
