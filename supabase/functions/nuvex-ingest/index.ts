import { createClient } from "npm:@supabase/supabase-js@2.57.4";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  let jobId: string | null = null;
  const env = (key: string) => Deno.env.get(key) ?? "";
  try {
    const authHeader = req.headers.get("Authorization");
    if (!authHeader?.startsWith("Bearer ")) return json({ error: "Sign-in required" }, 401);
    const supabase = createClient(env("SUPABASE_URL"), env("SUPABASE_ANON_KEY"), {
      global: { headers: { Authorization: authHeader } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await supabase.auth.getUser();
    if (authError || !authData.user) return json({ error: "Invalid or expired session" }, 401);

    const body = await req.json();
    const title = typeof body.title === "string" ? body.title.trim() : "";
    const content = typeof body.content === "string" ? body.content.trim() : "";
    if (!title || !content || title.length > 200 || content.length > 200000) {
      return json({ error: "Provide a title (max 200 characters) and content (max 200,000 characters)." }, 400);
    }
    const embeddingBase = env("EMBEDDING_BASE_URL");
    const embeddingKey = env("EMBEDDING_API_KEY");
    const embeddingModel = env("EMBEDDING_MODEL");
    if (![env("SUPABASE_URL"), env("SUPABASE_ANON_KEY"), embeddingBase, embeddingKey, embeddingModel].every(Boolean)) {
      return json({ error: "NUVEX knowledge ingestion is not configured. Set Supabase and embedding-provider secrets." }, 503);
    }

    const { data: document, error: docError } = await supabase.from("knowledge_documents")
      .insert({ user_id: authData.user.id, title, content, metadata: { ingestion: "text-v1" } })
      .select("id").single();
    if (docError || !document) throw new Error(docError?.message ?? "Could not create knowledge document");

    const { data: job, error: jobError } = await supabase.from("knowledge_ingestion_jobs")
      .insert({ user_id: authData.user.id, document_id: document.id, status: "processing", source_type: "text" })
      .select("id").single();
    if (jobError || !job) throw new Error(jobError?.message ?? "Could not create ingestion job");
    jobId = job.id;

    const chunks: string[] = [];
    const maxChars = 1200;
    const overlap = 160;
    for (let start = 0; start < content.length;) {
      let end = Math.min(start + maxChars, content.length);
      if (end < content.length) {
        const boundary = content.lastIndexOf("\n", end);
        if (boundary > start + Math.floor(maxChars * 0.6)) end = boundary;
      }
      const chunk = content.slice(start, end).trim();
      if (chunk) chunks.push(chunk);
      if (end >= content.length) break;
      start = Math.max(start + 1, end - overlap);
    }

    const embeddingResponse = await fetch(`${embeddingBase.replace(/\/$/, "")}/embeddings`, {
      method: "POST",
      headers: { Authorization: `Bearer ${embeddingKey}`, "Content-Type": "application/json" },
      body: JSON.stringify({ model: embeddingModel, input: chunks }),
    });
    if (!embeddingResponse.ok) throw new Error(`Embedding provider returned ${embeddingResponse.status}: ${(await embeddingResponse.text()).slice(0, 1000)}`);
    const embeddingPayload = await embeddingResponse.json();
    const rows = (embeddingPayload.data ?? []).map((item: { embedding?: unknown; index?: number }, i: number) => ({
      index: typeof item.index === "number" ? item.index : i,
      embedding: item.embedding,
    })).sort((a: { index: number }, b: { index: number }) => a.index - b.index);

    if (rows.length !== chunks.length || rows.some((row: { embedding: unknown }) =>
      !Array.isArray(row.embedding) || row.embedding.length !== 384 ||
      row.embedding.some((v: unknown) => typeof v !== "number" || !Number.isFinite(v)))) {
      throw new Error("Embedding model must return one 384-dimensional vector for every text chunk.");
    }

    const chunkRows = chunks.map((text, i) => ({
      document_id: document.id,
      user_id: authData.user.id,
      chunk_index: i,
      content: text,
      embedding: rows[i].embedding,
      embedding_model: embeddingModel,
      token_count: null,
    }));
    const { error: chunkError } = await supabase.from("knowledge_chunks").insert(chunkRows);
    if (chunkError) throw new Error(chunkError.message);

    const { error: finishError } = await supabase.from("knowledge_ingestion_jobs")
      .update({ status: "completed", finished_at: new Date().toISOString() }).eq("id", job.id);
    if (finishError) throw new Error(finishError.message);

    return json({ document_id: document.id, ingestion_job_id: job.id, chunks_created: chunks.length, status: "completed" });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unexpected ingestion error";
    if (jobId) {
      // Best-effort status update. RLS still limits this update to the caller.
      try {
        const authHeader = req.headers.get("Authorization") ?? "";
        const client = createClient(env("SUPABASE_URL"), env("SUPABASE_ANON_KEY"), {
          global: { headers: { Authorization: authHeader } },
          auth: { persistSession: false, autoRefreshToken: false },
        });
        await client.from("knowledge_ingestion_jobs").update({ status: "failed", error_message: message.slice(0, 1000), finished_at: new Date().toISOString() }).eq("id", jobId);
      } catch { /* keep original error */ }
    }
    return json({ error: message }, 500);
  }
});
