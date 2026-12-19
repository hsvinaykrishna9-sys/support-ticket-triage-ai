# AI Support Ticket Triage Service

A Spring Boot REST service that triages incoming support tickets with an LLM. For every new ticket it:

1. retrieves the most similar **past resolved tickets** from PostgreSQL with **pgvector**,
2. lets the model **call functions** to read live order and account status from the database instead of guessing,
3. returns a **category**, a **priority** and a **draft first reply** as structured output,

all behind **JWT** authentication with role-based access (**AGENT**, **ADMIN**).

**Stack:** Java 17, Spring Boot 3.5, Spring AI 1.1 (Google Gemini), PostgreSQL 16 + pgvector, Spring Security (OAuth2 resource server, HS256 JWT), Spring Data JPA, springdoc OpenAPI, JUnit 5, Testcontainers, Docker.

> Customers, orders and past tickets are synthetic. "ShopSphere" is a fictional store.

## Architecture

```mermaid
flowchart LR
    C[Agent / client] -- JWT --> API[TicketController]
    API --> TS[TriageService]
    TS -- similar resolved tickets --> KB[(pgvector<br/>ticket_embeddings)]
    TS --> E[LlmTriageEngine<br/>Spring AI ChatClient]
    E -- function calling --> T[SupportTools<br/>getOrderStatus / getAccountStatus]
    T --> DB[(PostgreSQL<br/>customers, orders)]
    E -- structured output --> D[TriageDecision<br/>category, priority, reasoning, draftReply]
    D --> TS --> DB2[(tickets)]
    R[Resolve ticket] -- embed --> KB
```

* **RAG over past tickets.** 32 resolved tickets are embedded with `gemini-embedding-001` (768 dimensions) into a pgvector table with an HNSW cosine index. Each new ticket's subject and body is used as the query, and the top 3 matches, with their category, priority and resolution, go into the prompt. When an agent resolves a ticket, it is embedded too, so the knowledge base grows.
* **Function calling.** `SupportTools` exposes two `@Tool` methods. The model decides when to call them, and the ticket records which calls were made (`toolsUsed`), so a reviewer can see what the draft is based on.
* **Structured output.** `ChatClient...call().entity(TriageDecision.class)` maps the answer to a Java record with enum fields, so invalid categories cannot reach the database.
* **Failure handling.** If the model errors (quota, timeout), the ticket is still saved as `OTHER / MEDIUM` with a note that it needs manual triage. Missing fields get safe defaults.
* **Engines.** `triage.engine=llm` (default) uses Gemini. `triage.engine=rules` is a keyword fallback that follows the same contract, used for offline runs and tests.

## Run it

### Option 1: no setup at all (offline profile)

H2 in memory, keyword engine, in-memory vector store. No database, no API key.

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=offline
```

### Option 2: PostgreSQL + pgvector + Gemini (Docker)

```bash
cp .env.example .env   # add GEMINI_API_KEY (https://aistudio.google.com/apikey) and a JWT_SECRET
docker compose up --build
```

No key yet? `SPRING_PROFILES_ACTIVE=nokey docker compose up --build` runs the same Postgres setup with offline embeddings and the keyword engine.

On macOS, install Docker Desktop first, or run Postgres with `brew install postgresql@16 pgvector` and start the app with `mvn spring-boot:run`.

Open **http://localhost:8080/swagger-ui.html** for the interactive API docs.

## Using the API

Demo users (change the passwords with `SEED_AGENT_PASSWORD` / `SEED_ADMIN_PASSWORD`):

| User | Password | Role |
|---|---|---|
| `agent` | `agent-pass-123` | AGENT |
| `admin` | `admin-pass-123` | ADMIN |

```bash
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'content-type: application/json' \
  -d '{"username":"agent","password":"agent-pass-123"}' | jq -r .accessToken)

curl -s localhost:8080/api/tickets -H "Authorization: Bearer $TOKEN" -H 'content-type: application/json' -d '{
  "subject": "Money debited but payment failed",
  "body": "I paid by UPI, the site said payment failed but my bank shows the debit.",
  "customerEmail": "rahul.verma@example.com",
  "orderNumber": "ORD-1003"
}' | jq
```

Response from a local run (keyword engine, `nokey` profile, real pgvector):

```json
{
  "id": 33,
  "status": "TRIAGED",
  "category": "BILLING",
  "priority": "MEDIUM",
  "draftReply": "Hi,\n\nThanks for reaching out about \"Money debited but payment failed\". We have logged it with our billing team. Order ORD-1003 is currently PLACED.\n...\nShopSphere Support",
  "similarTicketIds": "2,32,14",
  "toolsUsed": "getOrderStatus(ORD-1003), getAccountStatus(rahul.verma@example.com)",
  "triageEngine": "rules"
}
```

Similar ticket #2 is "UPI payment failed but money deducted", retrieved from pgvector.

### Endpoints

| Method | Path | Role | Purpose |
|---|---|---|---|
| POST | `/api/auth/login` | public | Get a JWT |
| POST | `/api/tickets` | AGENT, ADMIN | Create and triage a ticket |
| GET | `/api/tickets?status=TRIAGED` | AGENT, ADMIN | List tickets (paged) |
| GET | `/api/tickets/{id}` | AGENT, ADMIN | One ticket |
| POST | `/api/tickets/{id}/retriage` | AGENT, ADMIN | Triage again, e.g. after the order changed |
| POST | `/api/tickets/{id}/resolve` | AGENT, ADMIN | Resolve; adds it to the knowledge base |
| GET / POST | `/api/admin/users` | ADMIN | List or create users |
| POST | `/api/admin/knowledge-base/reindex` | ADMIN | Re-embed all resolved tickets |

## Tests

```bash
mvn verify
```

17 JUnit 5 tests:

* `RuleBasedTriageEngineTest`: classification, priority and tool use of the fallback engine.
* `LlmTriageEngineTest`: Spring AI wiring with a mocked `ChatModel`. Checks that the similar tickets reach the prompt, both tools are registered, and the JSON answer maps to `TriageDecision`.
* `TriageServiceTest`: saves decisions, records similar ticket ids, falls back when the model fails.
* `ApiIntegrationTest`: the whole app over HTTP with MockMvc: 401 without a token, 403 for an agent on admin endpoints, create, triage, resolve, reindex, Swagger.
* `PgVectorIntegrationTest`: real PostgreSQL + pgvector in a Testcontainers container (runs in CI; skipped where Docker is missing).

## Configuration

| Variable | Default | Meaning |
|---|---|---|
| `GEMINI_API_KEY` | (empty) | Gemini API key for chat and embeddings |
| `GEMINI_MODEL` | `gemini-2.5-flash` | Chat model |
| `JWT_SECRET` | dev value | HS256 signing secret, 32+ characters. Always set it outside local dev. |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | local Postgres | Database connection |
| `SPRING_PROFILES_ACTIVE` | default | `offline` (H2, no key) or `nokey` (Postgres, no key) |

## Project layout

```
src/main/java/com/vinay/triage/
  ai/        LlmTriageEngine, RuleBasedTriageEngine, SupportTools (@Tool), TriageDecision, HashingEmbeddingModel
  service/   TriageService (pipeline), KnowledgeBaseService (pgvector), TicketService
  security/  SecurityConfig (JWT resource server, roles), TokenService
  web/       TicketController, AdminController, AuthController, DTOs, error handling
  domain/    JPA entities: Ticket, Customer, CustomerOrder, AppUser
  config/    DataSeeder, VectorStoreConfig, OpenApiConfig
```

## License

MIT
