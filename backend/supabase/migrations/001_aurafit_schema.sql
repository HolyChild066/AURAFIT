-- AuraFit Production Cloud Schema (Supabase / PostgreSQL)
-- Applied to Supabase project ltdwfrbyyvdbimdckiyi
create extension if not exists "pgcrypto";

-- 1. User Profiles
create table if not exists public.profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null default 'Athlete',
  age_years int not null default 22,
  is_teen_mode boolean not null default false,
  parq_flagged boolean not null default false,
  fitness_goal text not null default 'Muscle Building',
  experience_level text not null default 'Intermediate',
  training_location text not null default 'Gym',
  weight_unit text not null default 'kg',
  calorie_goal_kcal int not null default 2200,
  protein_goal_g int not null default 150,
  carbs_goal_g int not null default 230,
  fat_goal_g int not null default 70,
  updated_at timestamptz not null default now()
);

-- 2. Workout Routines (offline-first synced via client remote_id UUID)
create table if not exists public.workout_routines (
  remote_id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  name text not null,
  description text not null default '',
  goal text not null default 'Muscle Building',
  split_type text not null default 'CUSTOM',
  is_ai_generated boolean not null default false,
  ai_explanation text,
  days_json jsonb not null default '[]'::jsonb,
  deleted_at timestamptz,
  updated_at timestamptz not null default now()
);
create index if not exists idx_routines_user_updated on public.workout_routines(user_id, updated_at desc);

-- 3. Completed Workout Sessions
create table if not exists public.workout_sessions (
  remote_id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  title text not null,
  session_date timestamptz not null,
  duration_seconds bigint not null default 0,
  feedback text,
  notes text not null default '',
  exercises_json jsonb not null default '[]'::jsonb,
  deleted_at timestamptz,
  updated_at timestamptz not null default now()
);
create index if not exists idx_sessions_user_updated on public.workout_sessions(user_id, updated_at desc);

-- 4. Bodyweight Logs
create table if not exists public.bodyweight_records (
  remote_id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  recorded_at timestamptz not null,
  weight_kg double precision not null,
  note text not null default '',
  updated_at timestamptz not null default now()
);
create index if not exists idx_bw_user_recorded on public.bodyweight_records(user_id, recorded_at desc);

-- 5. Daily Food Logs (Calorie & Label Scanner sync)
create table if not exists public.food_logs (
  remote_id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  epoch_day bigint not null,
  meal_slot text not null default 'SNACK',
  food_name text not null,
  brand text not null default '',
  serving_description text not null default '1 serving',
  servings double precision not null default 1.0,
  calories_kcal int not null default 0,
  protein_g double precision not null default 0.0,
  carbs_g double precision not null default 0.0,
  fat_g double precision not null default 0.0,
  fiber_g double precision not null default 0.0,
  sugar_g double precision not null default 0.0,
  sodium_mg int not null default 0,
  source text not null default 'MANUAL',
  created_at timestamptz not null default now()
);
create index if not exists idx_food_logs_user_day on public.food_logs(user_id, epoch_day desc);

-- 6. AI & Offline Meal Plans
create table if not exists public.meal_plans (
  remote_id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  title text not null,
  diet_style text not null default 'Balanced',
  goal_mode text not null default 'Maintain',
  target_calories int not null default 2200,
  target_protein_g int not null default 150,
  target_carbs_g int not null default 230,
  target_fat_g int not null default 70,
  days_count int not null default 3,
  ai_source text not null default 'OFFLINE_SMART',
  explanation text not null default '',
  meals_json jsonb not null default '[]'::jsonb,
  grocery_items jsonb not null default '[]'::jsonb,
  checked_grocery_items jsonb not null default '[]'::jsonb,
  created_at timestamptz not null default now()
);
create index if not exists idx_meal_plans_user_created on public.meal_plans(user_id, created_at desc);

-- 7. AI Rate Limit Audit Table (enforced by Edge Function)
create table if not exists public.ai_generation_usage (
  id bigserial primary key,
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  created_at timestamptz not null default now()
);
create index if not exists idx_ai_usage_user_day on public.ai_generation_usage(user_id, created_at desc);

-- Row Level Security (strict per-user isolation with initPlan caching)
alter table public.profiles enable row level security;
alter table public.workout_routines enable row level security;
alter table public.workout_sessions enable row level security;
alter table public.bodyweight_records enable row level security;
alter table public.food_logs enable row level security;
alter table public.meal_plans enable row level security;
alter table public.ai_generation_usage enable row level security;

create policy "Users manage own profile" on public.profiles
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "Users manage own routines" on public.workout_routines
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "Users manage own sessions" on public.workout_sessions
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "Users manage own bodyweight" on public.bodyweight_records
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "Users manage own food logs" on public.food_logs
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "Users manage own meal plans" on public.meal_plans
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "Users read own AI usage" on public.ai_generation_usage
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "Users insert own AI usage" on public.ai_generation_usage
  for insert to authenticated
  with check ((select auth.uid()) = user_id);
