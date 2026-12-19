# NUVEX Multilingual Intelligence

## Goal
NUVEX should communicate, explain, teach and create content across languages through one multilingual assistant, rather than maintaining a separate assistant for each language.

## Runtime behavior
The chat system prompt instructs the model to:
- Identify the language or languages used in each message.
- Reply in the user's language and handle mixed-language messages.
- Preserve meaning, tone, names, numbers, units and context during translation.
- Respect scripts, dialects and regional variants.
- Explain vocabulary, grammar and pronunciation when teaching.
- Distinguish standard language, slang and regional usage.
- State uncertainty for rare, low-resource or ambiguous languages instead of claiming perfect coverage.

## Knowledge architecture
Multilingual knowledge should preserve the original source text and may store reviewed translations as linked records. Each item should record its language tag (BCP 47 where known), source, author or publisher, creation date, review status and relationship to its original. Search should eventually support both same-language and cross-language retrieval.

## Quality and safety checks
Before publishing generated learning material:
1. Identify the intended language and audience level.
2. Check factual accuracy separately from language quality.
3. Review spelling, grammar, natural phrasing and cultural context.
4. Label uncertain translations and dialect-specific expressions.
5. Keep source material distinct from AI-generated explanations.
6. Accept corrections as review candidates; do not automatically treat every user correction as verified truth.

## Important limitation
This is multilingual behavior guidance for the configured language model, not proof that every language is perfectly supported. Actual capability depends on the selected model and must be tested language by language. Adding multilingual prompts does not train new model weights. A future language evaluation suite should test understanding, translation, reading, writing and teaching across representative languages.
