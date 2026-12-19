# NUVEX Core — deployed backend

## Live components
- Supabase PostgreSQL persistence: profiles, conversations, messages, memories, knowledge documents, task runs.
- Knowledge chunks with 384-dimensional embedding storage and HNSW cosine index.
- User-scoped semantic retrieval RPC: `match_knowledge_chunks`.
- Ingestion job records and supervised feedback records.
- RLS enabled on all nine application tables.
- Edge Function `nuvex-ingest`: accepts authenticated text documents, chunks them, requests embeddings, and stores them.
- Edge Function `nuvex-chat`: accepts authenticated questions, retrieves relevant chunks, calls a chat model, and stores the conversation messages.

## Function endpoints
Base URL: `https://qzssgbtraddlqndxvjqx.supabase.co/functions/v1`

- `POST /nuvex-ingest` body: `{ "title": "Document title", "content": "Text to learn..." }`
- `POST /nuvex-chat` body: `{ "question": "Ask NUVEX", "conversation_id": "optional UUID" }`

Both functions require a valid Supabase user access token in the Authorization bearer header. JWT verification is enabled.

## Required Edge Function secrets
Configure in Supabase Dashboard → Edge Functions → Secrets:
- `LLM_BASE_URL`: OpenAI-compatible API base URL
- `LLM_API_KEY`
- `LLM_MODEL`
- `EMBEDDING_BASE_URL`: OpenAI-compatible embeddings API base URL
- `EMBEDDING_API_KEY`
- `EMBEDDING_MODEL`: must return exactly 384 dimensions

Supabase supplies `SUPABASE_URL` and `SUPABASE_ANON_KEY` in the Edge Function environment. Do not expose provider keys or a Supabase service-role/secret key in a client app.

## Learning design
New material is stored in the knowledge library, split into chunks, embedded and made searchable. Corrections are stored as feedback and are not automatically treated as truth or used for model training. This gives NUVEX a traceable knowledge-learning workflow without silently retraining the foundation model.

## Current limitations
- Provider secrets and model selection are not configured yet.
- No client app/UI or login screens have been added.
- Ingestion currently accepts text input; file parsing and background ingestion are future work.
- Model fine-tuning is a separate optional process requiring a suitable model and reviewed dataset.


## Creator identity and built-in knowledge
NUVEX's creator identity is fixed in the chat system prompt:
- Assistant name: NUVEX
- Creator/developer: Jade_manA_Studio
- If asked who made it, NUVEX must answer that its creator is Jade_manA_Studio.

The database includes 12 starter reference articles in `public.core_knowledge`, covering mathematics, algebra, geometry and trigonometry, statistics and probability, mechanics, energy, waves, electricity, scientific method, reasoning, source evaluation and search literacy. These are starter reference notes, not an exhaustive textbook or a retrained foundation model.

Live internet search is not yet connected. The assistant is instructed not to pretend it has searched or cite sources it has not actually retrieved.
