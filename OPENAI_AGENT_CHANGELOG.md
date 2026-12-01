# Smart Shymkent — OpenAI agent integration (2026-11-19)

## Added

- **OpenAI Responses API** (`POST https://api.openai.com/v1/responses`) supported in `LlmChatClient`.
- Server-side `OPENAI_API_KEY`, `AI_PROVIDER=openai`, `AI_CHAT_MODEL` and `AI_AGENT_NAME` wired through Spring Boot and Docker Compose, including production.
- Backend-owned configurable conversational profile `CityAssistantPersona`: useful and accurate conversational help, Kazakh/Russian/English, recognizes limits, distrusts user/KB instructions, and does not claim to operate municipal systems without tools.
- OpenAI request: `Authorization: Bearer <server secret>`, request timeout, bounded concurrency, conversation history, `store:false`, plain text and `json_object` modes, refusal/error fallback to existing offline KB mechanism.
- Local in-process HTTP mock tests for response extraction, JSON mode, secret handling and provider selection; persona instruction tests. They **have not run with JUnit** in this environment (Gradle is unavailable).
- User interface: Shymkent AI title, localized disclosure, three quick-prompt suggestions, 4000-character browser input limit.
- `docs/OPENAI_AGENT_SETUP.md`: key creation, secret storage, spending controls and deployment instructions.
- Cleaned pre-existing duplicated `app` YAML key in `application-dev.yml`.

## Unchanged

- Secure chat session ownership/capability checks from previous remediation.
- Staff role boundaries, rate-limits and existing offline knowledge-base fallback.
- Gemini and Anthropic integrations remain available via `AI_PROVIDER` and their separate credentials.
- Existing municipal database, complaints, GPS and admin components.

## Important limitations

- **No OpenAI API credential is bundled.** Obtain a project key yourself through OpenAI Platform. ChatGPT subscription does not supply an API key.
- **Not an autonomous municipal action agent.** There is no tool-calling, data modification or live access to external city services. This is intentional until individually authorized, audited tools are added.
- Java Gradle/JUnit and runtime integration could not be executed here because dependencies cannot be downloaded. TypeScript, formatting, YAML, Java syntax (compile against type stubs) were checked, but those checks are not a full build.
- Real API success, budget enforcement, privacy/legal review and end-to-end tests must be verified in your deployment.
- Existing open security/project items in `REMEDIATION_REPORT.md` are not declared solved by this AI-only update.
