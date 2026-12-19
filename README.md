# NUVEX

NUVEX is an AI assistant platform. This repository currently contains the project starter and its database foundation.

## Architecture

- **AI runtime**: model provider and orchestration layer (to be implemented).
- **Conversation store**: PostgreSQL tables for conversations and messages.
- **Memory store**: user-scoped persistent memories.
- **Knowledge store**: user-scoped documents and metadata for retrieval.
- **Task history**: queued/running/completed task records.
- **Security**: Supabase Auth identity with Row Level Security (RLS) on every user-data table.

## Supabase setup

The NUVEX Supabase project uses the Singapore region.

Apply the database migration named `nuvex_initial_data_layer` (already applied to the connected NUVEX project) to create:

- `profiles`
- `conversations`
- `messages`
- `memories`
- `knowledge_documents`
- `task_runs`

All user-owned records are protected by RLS. The application must authenticate users with Supabase Auth and use the user's session. Never put a service-role key in a browser/mobile client or commit secrets to this repository.

## Client configuration

Use environment variables or the platform's secure secret manager:

- `SUPABASE_URL`
- `SUPABASE_PUBLISHABLE_KEY`

Do not commit real credentials. The publishable key is intended for client-side use only when RLS is correctly configured.

## Current status

- [x] Supabase project connected for administration from the development environment.
- [x] Initial PostgreSQL schema and RLS policies applied.
- [ ] Authentication screens and session handling.
- [ ] Chat API / model provider integration.
- [ ] Memory and knowledge retrieval pipeline.
- [ ] File upload storage integration.
- [ ] Automated tests and deployment.

This is a database foundation, not yet a complete running AI application.
