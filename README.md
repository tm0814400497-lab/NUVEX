# NUVEX

NUVEX is an AI assistant platform. Its first backend foundation is now deployed on Supabase.

## Live backend
- Supabase project: `NUVEX` (Singapore)
- JWT-protected Edge Function: `/functions/v1/nuvex-chat` (supports anonymous Supabase Auth sessions)
- JWT-protected Edge Function: `/functions/v1/nuvex-ingest`
- PostgreSQL: profiles, conversations, messages, memories, knowledge documents, task runs, knowledge chunks, ingestion jobs and learning feedback.
- RLS enabled on all nine application tables.

## Core capabilities
- Store conversations and messages.
- Add text knowledge, split it into chunks, create embeddings and store them.
- Retrieve relevant knowledge using pgvector cosine similarity.
- Generate answers using a configured OpenAI-compatible chat model.
- Store user feedback separately; feedback is not automatically used to train a model.

## Required Edge Function secrets
Configure these in Supabase Dashboard → Edge Functions → Secrets:
- `LLM_BASE_URL`
- `LLM_API_KEY`
- `LLM_MODEL`
- `EMBEDDING_BASE_URL`
- `EMBEDDING_API_KEY`
- `EMBEDDING_MODEL` (must return 384-dimensional embeddings)

Supabase provides `SUPABASE_URL` and `SUPABASE_ANON_KEY` to Edge Functions. Never put model-provider keys or Supabase service-role/secret keys in the mobile/web client or Git repository.

## Current limitation
The Edge Functions are deployed and active, but model calls are not live until the provider secrets above are configured. The repository does not yet contain the client app/UI. This is a retrieval-augmented AI backend, not a newly trained foundation model.


## Identity and starter knowledge
- NUVEX identifies its creator/developer as **Jade_manA_Studio**.
- Its chat system prompt includes creator identity, natural conversation rules, step-by-step explanations, uncertainty handling and source-evaluation guidance.
- 12 curated starter knowledge articles are stored in `public.core_knowledge`: mathematics, algebra, geometry/trigonometry, statistics/probability, classical mechanics, energy, waves, electricity, scientific method, reasoning, source evaluation and search literacy.
- Core knowledge is readable by authenticated users and cannot be edited by public client roles.
- Live internet search is not connected yet; NUVEX must not claim it searched the web until a search provider/tool is configured.

## Multilingual intelligence
- The chat behavior now includes language detection, multilingual replies, translation, language teaching, dialect awareness and uncertainty handling.
- Architecture and evaluation requirements: [docs/NUVEX_MULTILINGUAL.md](docs/NUVEX_MULTILINGUAL.md).
- Actual language coverage depends on the configured model and must be tested; this prompt update does not train a new foundation model.


## NUVEX Chat app
A responsive browser-based chat client is available at the repository root: `index.html`.
- No email, password, registration or manual sign-in screen. The app creates a Supabase anonymous session automatically.
- Chat interface with Enter-to-send and Shift+Enter for a new line.
- Conversation history stored in `conversations` and `messages`.
- Personal memory panel to save, view and delete user-owned memories.
- Saved memories are loaded into the authenticated chat context (up to 12 highest-priority entries).
- Mobile-friendly dark red/black interface.

### Try it
1. In GitHub, open Settings → Pages and set Build and deployment → Source to **GitHub Actions** (the deployment workflow is included).
2. In Supabase Dashboard → Authentication → Sign In / Providers, enable **Anonymous Sign-Ins**. Keep Row Level Security enabled.
3. After the workflow succeeds, open `https://tm0814400497-lab.github.io/NUVEX/`. The app creates an anonymous session automatically; no email or password is requested.
4. Send a message. The chat backend still requires the model and embedding secrets listed above. Open **ความจำของ NUVEX** to save information for this anonymous session.

The browser app contains only the Supabase **publishable** key. It does not contain the service-role key or model-provider secrets. Database access is protected by user-scoped Row Level Security policies. Personal memories are not automatically inferred from every message; the user chooses what to save in the memory panel. Anonymous-session conversations and memories are scoped to that temporary Supabase user. They are not linked to an email and may not be recoverable after clearing app/browser data or switching devices.
