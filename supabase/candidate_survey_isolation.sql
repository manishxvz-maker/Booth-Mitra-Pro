-- Applied to Supabase project dsvnvptgoagrnfddwwzb (migration: candidate_survey_isolation)
create table public.voter_lists (
  id uuid primary key default gen_random_uuid(),
  name text not null
);
create table public.voters (
  id uuid primary key default gen_random_uuid(),
  list_id uuid not null references public.voter_lists(id),
  full_name text not null,
  age int check (age between 18 and 130),
  booth_no int not null check (booth_no > 0)
);
create table public.candidates (
  id uuid primary key default gen_random_uuid(),
  list_id uuid not null references public.voter_lists(id),
  name text not null
);
create table public.team_members (
  user_id uuid not null references auth.users(id) on delete cascade,
  candidate_id uuid not null references public.candidates(id),
  primary key (user_id, candidate_id)
);
create table public.surveys (
  candidate_id uuid not null references public.candidates(id),
  voter_id uuid not null references public.voters(id),
  answers jsonb not null default '{}'::jsonb check (jsonb_typeof(answers) = 'object'),
  updated_by uuid not null default auth.uid(),
  updated_at timestamptz not null default now(),
  primary key (candidate_id, voter_id)
);
create index on public.voters (list_id, booth_no);
create index on public.candidates (list_id);
create index on public.team_members (candidate_id);
create index on public.surveys (voter_id);

alter table public.voter_lists enable row level security;
alter table public.voters enable row level security;
alter table public.candidates enable row level security;
alter table public.team_members enable row level security;
alter table public.surveys enable row level security;

revoke all on public.voter_lists, public.voters, public.candidates, public.team_members, public.surveys from public, anon, authenticated;
grant select on public.voters, public.candidates, public.team_members to authenticated;
grant select, insert, update on public.surveys to authenticated;

create policy own_membership on public.team_members for select to authenticated
  using (user_id = (select auth.uid()));
create policy own_candidate on public.candidates for select to authenticated
  using (id in (select candidate_id from public.team_members where user_id = (select auth.uid())));
create policy assigned_voters on public.voters for select to authenticated
  using (list_id in (select c.list_id from public.candidates c
    join public.team_members m on m.candidate_id = c.id where m.user_id = (select auth.uid())));
create policy survey_read on public.surveys for select to authenticated
  using (candidate_id in (select candidate_id from public.team_members where user_id = (select auth.uid())));
create policy survey_insert on public.surveys for insert to authenticated
  with check (
    updated_by = (select auth.uid())
    and candidate_id in (select candidate_id from public.team_members where user_id = (select auth.uid()))
    and exists (select 1 from public.voters v join public.candidates c on c.list_id = v.list_id
                where v.id = voter_id and c.id = candidate_id));
create policy survey_update on public.surveys for update to authenticated
  using (candidate_id in (select candidate_id from public.team_members where user_id = (select auth.uid())))
  with check (
    updated_by = (select auth.uid())
    and candidate_id in (select candidate_id from public.team_members where user_id = (select auth.uid()))
    and exists (select 1 from public.voters v join public.candidates c on c.list_id = v.list_id
                where v.id = voter_id and c.id = candidate_id));
