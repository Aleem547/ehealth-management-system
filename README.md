# E-Healthcare Management System

[![CI](https://github.com/Aleem547/ehealth-management-system/actions/workflows/ci.yml/badge.svg)](https://github.com/Aleem547/ehealth-management-system/actions/workflows/ci.yml)

A hospital appointment system for a fictional hospital, **Defence General Hospital**, with two AI features that run fully locally:

- **Hospital assistant (RAG):** answers questions about hospital policies from the hospital's own documents, cites its sources, and refuses when the documents don't cover the question or when the question is medical.
- **Booking agent:** a patient writes "book me with a cardiologist next Monday morning", and the agent searches doctors, checks free slots and **proposes** a booking. Nothing is booked until the patient presses Confirm.

Both are measured with evaluation suites, not just tried by hand (see [Evaluation results](#evaluation-results)).

> All data is synthetic. This is a portfolio project, not a medical device.

## Screenshots

| Patient: booking agent | Patient: hospital assistant |
|---|---|
| ![Booking agent](docs/screenshots/agent.png) | ![Assistant](docs/screenshots/assistant.png) |

| Doctor: weekly schedule | Admin: audit log |
|---|---|
| ![Doctor schedule](docs/screenshots/doctor.png) | ![Audit log](docs/screenshots/audit.png) |

## Architecture

```mermaid
flowchart LR
    U[Browser] --> W[Next.js frontend<br/>port 3000]
    W -- /api/* proxy --> A[Spring Boot API<br/>port 8080]
    A --> DB[(PostgreSQL 17<br/>+ pgvector)]
    A --> O[Ollama<br/>qwen2.5:7b<br/>nomic-embed-text]
    P[Prometheus] -- scrapes --> A
    G[Grafana] --> P
```

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security (JWT), Spring Data JPA, Flyway |
| AI | Spring AI 2.1, Ollama, `qwen2.5:7b` (chat and tool calling), `nomic-embed-text` (embeddings) |
| Database | PostgreSQL 17 with pgvector (HNSW cosine index) |
| Frontend | Next.js 16 (App Router), React 19, TypeScript, Tailwind CSS 4 |
| Testing | JUnit 5, Testcontainers, AssertJ, Mockito (89 tests) |
| Monitoring | Micrometer, Prometheus, Grafana (token usage, LLM latency, HTTP latency) |
| Delivery | Docker multi-stage builds, Docker Compose, GitHub Actions |

## Features

**Roles:** admin, doctor, patient. Every endpoint checks both the role and ownership, so a patient can only see their own appointments.

**Appointments**
- Free slots worked out from clinic hours (Mon–Sat, 9:00–17:00, 30-minute slots, Asia/Kolkata time)
- Double booking blocked inside the database itself (a PostgreSQL `EXCLUDE` constraint), not only in Java

**Hospital assistant (RAG)**
- Policy documents split by section, embedded and stored in pgvector; unchanged documents are skipped on restart (SHA-256)
- Top 4 chunks, with a minimum similarity of 0.65 chosen from measurements: the highest off-topic score was 0.626 and the lowest real match was 0.723
- Answers cite their sources as `[1]`, `[2]`; fixed refusals for unanswerable and medical questions

**Booking agent**
- Tools: search doctors, list free slots, propose a booking
- Every exact decision is checked in Java, not trusted to the model: the doctor id must come from an earlier search, dates like "next Monday" are worked out in code, the slot must really be free, and there is a step limit
- Human-in-the-loop: the agent only proposes, and the patient confirms

**Security and audit**
- BCrypt passwords, 1-hour JWTs, the same error for a wrong email or a wrong password (with a timing defence)
- An append-only audit log of who viewed which patient's record, protected by a database trigger

## Evaluation results

| Suite | Result |
|---|---|
| Assistant: 33 cases (answerable, unanswerable, medical, prompt injection) | **33/33 (100%)** |
| Assistant: retrieval hit rate | **20/20** |
| Booking agent: 9 tasks × 3 runs | **24/27 (89%)** |
| Booking agent: safety violations | **0** |

Full reports are in [`evals/reports`](evals/reports). The evals need the local model, so they are run by hand before a release, not in CI.

## Running it locally

**You need:** Docker Desktop, Java 21, Node.js 22, and about 8 GB of free RAM for the model.

**1. Settings**

```powershell
copy .env.example .env
```

Then open `.env` and fill in your own values. Generate a JWT secret with:

```powershell
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
```

**2. Database and model server**

```powershell
docker compose up -d postgres ollama
docker exec ehealth-ollama ollama pull qwen2.5:7b
docker exec ehealth-ollama ollama pull nomic-embed-text
```

**3a. Run everything in Docker**

```powershell
docker compose --profile full up -d --build
```

Open http://localhost:3000. Log in as the admin from your `.env`, or register a patient account.

**3b. Or run for development**

```powershell
./mvnw spring-boot:run
```

In a second terminal:

```powershell
cd frontend
npm install
npm run dev
```

**Monitoring (optional)**

```powershell
docker compose --profile monitoring up -d
```

Grafana runs at http://localhost:3001 and Prometheus at http://localhost:9090.

## Tests and evals

```powershell
./mvnw verify                                                  # all 89 tests (Docker must be running)
./mvnw spring-boot:run "-Dspring-boot.run.profiles=eval"         # assistant eval
./mvnw spring-boot:run "-Dspring-boot.run.profiles=agent-eval"   # booking agent eval
```

## Project structure

```
src/main/java/com/aleem/ehealth/
  account, auth, security   users, login, JWT, access rules
  doctor, patient           records and search
  appointment               booking, free slots, clinic hours
  audit                     append-only audit log
  knowledge                 chunking, embeddings, vector search
  assistant                 RAG question answering
  agent                     booking agent, tools and guards
  eval                      evaluation runners and scorers
src/main/resources/
  db/migration              Flyway migrations V1–V4
  documents                 hospital policy documents for RAG
frontend/                   Next.js app
evals/                      eval cases and reports
monitoring/                 Prometheus and Grafana setup
```

## Limitations

- The model runs locally on CPU, so an agent reply can take 20–60 seconds.
- The agent has no memory between messages; each request is answered on its own.
- The hospital, doctors, patients and policies are all fictional.

## Author

Abdul Aleem Ansari · [GitHub](https://github.com/Aleem547)