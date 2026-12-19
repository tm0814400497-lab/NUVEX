# NUVEX Core — implementation plan

## What exists now
- Supabase PostgreSQL persistence for profiles, conversations, messages, memories, knowledge documents and task runs.
- Knowledge chunks with 384-dimensional embedding storage and HNSW cosine index.
- A user-scoped semantic retrieval RPC: `match_knowledge_chunks`.
- Ingestion job records and supervised feedback records.
- RLS on all user-owned data tables.

## Runtime design
1. Authenticate the caller with Supabase Auth.
2. Accept a question and conversation ID.
3. Generate a 384-dimensional query embedding using a configured embedding provider.
4. Retrieve only the caller's knowledge chunks through `match_knowledge_chunks`.
5. Assemble a bounded context from retrieved passages.
6. Send the question and context to a configured chat model.
7. Save user and assistant messages in the conversation.

## Learning design
NUVEX does not silently retrain its foundation model. New material is added to the knowledge library, split into chunks, embedded, and made searchable. User corrections are stored as feedback and remain excluded from model-training datasets unless explicitly reviewed and approved. This creates a traceable learning workflow without treating unverified statements as facts.

## Required server-side secrets
- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`
- `LLM_BASE_URL` — OpenAI-compatible API base URL
- `LLM_API_KEY`
- `LLM_MODEL`
- `EMBEDDING_BASE_URL` — OpenAI-compatible embeddings API base URL
- `EMBEDDING_API_KEY`
- `EMBEDDING_MODEL` — must return exactly 384 dimensions

Never place provider keys or a Supabase service-role/secret key in browser or Android client code.

## Not yet complete
- Provider credentials and model selection.
- Document upload and parsing pipeline.
- Background chunking/embedding worker.
- Chat UI, auth UI, automated tests and deployment.
- Model fine-tuning (separate optional project requiring a suitable model and reviewed dataset).
