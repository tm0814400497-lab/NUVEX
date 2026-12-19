-- NUVEX knowledge retrieval and supervised-feedback foundation.
create extension if not exists vector with schema extensions;

create table if not exists public.knowledge_chunks (
  id uuid primary key default gen_random_uuid(),
  document_id uuid not null references public.knowledge_documents(id) on delete cascade,
  user_id uuid references auth.users(id) on delete cascade,
  chunk_index integer not null check (chunk_index >= 0),
  content text not null,
  embedding extensions.vector(384),
  embedding_model text,
  token_count integer,
  metadata jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  unique(document_id, chunk_index)
);
create index if not exists knowledge_chunks_document_idx on public.knowledge_chunks(document_id, chunk_index);
create index if not exists knowledge_chunks_embedding_hnsw_idx on public.knowledge_chunks using hnsw (embedding extensions.vector_cosine_ops);

create table if not exists public.knowledge_ingestion_jobs (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  document_id uuid references public.knowledge_documents(id) on delete set null,
  status text not null default 'queued' check (status in ('queued','processing','completed','failed')),
  source_type text not null default 'text',
  error_message text,
  created_at timestamptz not null default now(),
  finished_at timestamptz
);

create table if not exists public.learning_feedback (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  conversation_id uuid references public.conversations(id) on delete set null,
  message_id uuid references public.messages(id) on delete set null,
  feedback_type text not null check (feedback_type in ('helpful','incorrect','correction','instruction')),
  user_feedback text not null,
  approved_for_training boolean not null default false,
  created_at timestamptz not null default now()
);

alter table public.knowledge_chunks enable row level security;
alter table public.knowledge_ingestion_jobs enable row level security;
alter table public.learning_feedback enable row level security;

drop policy if exists "knowledge_chunks_own" on public.knowledge_chunks;
create policy "knowledge_chunks_own" on public.knowledge_chunks for all to authenticated
using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

drop policy if exists "knowledge_ingestion_jobs_own" on public.knowledge_ingestion_jobs;
create policy "knowledge_ingestion_jobs_own" on public.knowledge_ingestion_jobs for all to authenticated
using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

drop policy if exists "learning_feedback_own" on public.learning_feedback;
create policy "learning_feedback_own" on public.learning_feedback for all to authenticated
using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create or replace function public.match_knowledge_chunks(
  query_embedding extensions.vector(384),
  match_count integer default 8
)
returns table (chunk_id uuid, document_id uuid, content text, similarity double precision)
language sql stable set search_path = ''
as $$
  select kc.id, kc.document_id, kc.content,
         1 - (kc.embedding operator(extensions.<=>) query_embedding) as similarity
  from public.knowledge_chunks kc
  where kc.user_id = (select auth.uid()) and kc.embedding is not null
  order by kc.embedding operator(extensions.<=>) query_embedding
  limit greatest(1, least(match_count, 20));
$$;
revoke all on function public.match_knowledge_chunks(extensions.vector, integer) from public, anon;
grant execute on function public.match_knowledge_chunks(extensions.vector, integer) to authenticated;
