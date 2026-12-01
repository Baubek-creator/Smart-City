# Shymkent AI — OpenAI Responses API integration

## What changed

The platform assistant now supports **OpenAI Responses API** (`POST /v1/responses`) as an optional provider. The agent has a backend-owned conversational profile in `CityAssistantPersona.java` and is able to answer city-service questions with the published local knowledge base and chat history. It can also help with general explanatory and writing questions. Complaint classification uses the same provider and requests a JSON object.

The agent is **not the ChatGPT app or an autonomous municipal employee**. It does not have browsing, tool-calling, user management, complaint submission, appointment booking, or access to private municipal records. It cannot pretend to complete those actions.

Production Compose defaults to `AI_PROVIDER=local`. In this mode the assistant and classifier use local fallbacks even when provider credentials exist. Enable an external provider only after the operator approves the data flow and retention terms.

## Connect your own API key

1. Visit https://platform.openai.com/api-keys, create an OpenAI **project API key** with limited permissions and set a spend budget in the OpenAI dashboard. ChatGPT Plus/Pro subscriptions do **not** automatically cover API usage.
2. Create a local `.env` (never commit it) based on `.env.production.example` and set:

   ```dotenv
   AI_PROVIDER=openai
   AI_CHAT_MODEL=gpt-4.1-mini
   AI_AGENT_NAME=Shymkent AI
   OPENAI_API_KEY=YOUR_PRIVATE_OPENAI_PROJECT_KEY
   ```

3. Start the configured Docker stack. For local development the Compose override explicitly selects the `dev` profile. For production see `REMEDIATION_REPORT.md`: production also requires TLS, JWT, MFA, database and mail settings.
4. In the web UI open **AI assistant** (`/assistant`) and try a prompt in Kazakh, Russian or English. Check **server logs** for status codes without exposing request contents or credentials. The chat endpoint is `POST /api/ai/chat`.
5. Rotate credentials if exposed, and set usage limits and provider monitoring. The sample ZIP contains **no API key**.

## Server-side architecture

Browser -> `/api/ai/chat` (rate limited) -> `AskAssistantUseCase` (authorization + database history + published KB) -> `LlmChatClient` -> OpenAI Responses API. Only the backend reads `OPENAI_API_KEY`. The browser never sees the key. Responses use `store: false` and the existing local conversation persistence. API providers may still process submitted prompts under their policies: do **not** send sensitive citizen data without the appropriate legal/privacy basis.

The model is chosen by `AI_CHAT_MODEL`; `gpt-4.1-mini` is a conservative default, not an entitlement guarantee. Verify model availability on the OpenAI project and change it if needed.

If the API key is missing, the existing keyword KB fallback remains operational. If a model or network request fails, the AI client returns an empty result for fallback instead of exposing raw upstream errors.

### Optional alternative providers

For Gemini or Anthropic, set `AI_PROVIDER=gemini` or `anthropic`, configure the matching `AI_CHAT_MODEL`, and provide `AI_PROVIDER_API_KEY` instead. Unsupported providers are rejected, not redirected to some other provider endpoint.

### Test plan

Run from `backend/`: `gradle test --tests '*OpenAiResponsesClientTest' --tests '*CityAssistantPersonaTest'`. Those tests use an in-process fake HTTP endpoint; **no real API key or spend** is required. Full DB and end-to-end testing must still be performed before production.

## Privacy and security considerations

- Do not put the API key in React `VITE_*` variables, responses, screenshots, tickets or repositories.
- Keep model output as **suggestions**: it does not have authority to alter city data.
- OpenAI responses are requested with `store: false`; local conversation messages remain in the project's own database and must have a retention/deletion policy.
- Public endpoints are protected by shared PostgreSQL request budgets. Configure provider-side spending safeguards before enabling external processing.
- KB-based answers are not proof of legal correctness; verify official procedures from authoritative current sources.
