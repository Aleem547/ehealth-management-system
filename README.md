# E-Healthcare Management System

[![CI](https://github.com/Aleem547/ehealth-management-system/actions/workflows/ci.yml/badge.svg)](https://github.com/Aleem547/ehealth-management-system/actions/workflows/ci.yml)

A hospital system for a fictional hospital, **Defence General Hospital**: appointments, a doctor finder, medical records and reminders, with an AI chat that runs fully on your own machine.

Patients get **one chat, "AI booking"**, and a router decides who answers each message:

- **Booking agent:** "book me with a skin doctor next Monday at 10". It searches doctors, checks free slots and **proposes** a booking, and can **move** an existing visit when a reminder arrives. Nothing is booked or moved until the patient presses Confirm.
- **Hospital assistant (RAG):** "is the pharmacy open at night?" or "how do I cancel?". It answers from the hospital's own documents and an app help guide, cites its sources, and refuses when the documents don't cover the question or when the question is medical.

Both are measured with evaluation suites, not just tried by hand (see [Evaluation results](#evaluation-results)).

> All data is synthetic. This is a portfolio project, not a medical device.

## Demo

[![Watch the 1.5-minute demo](docs/demo/demo-thumb.jpg)](docs/demo/ehealth-demo.mp4)

A 97-second walkthrough: AI booking, hospital questions with sources, doctor finder, records, the doctor view, a blocked access attempt and the audit log. Click the picture to play it.

## Screenshots

| Patient: home | Patient: AI booking chat |
|---|---|
| ![Patient home](docs/screenshots/home.png) | ![AI booking](docs/screenshots/ai-booking.png) |

| Patient: medical records | Patient: doctor finder |
|---|---|
| ![Medical records](docs/screenshots/records.png) | ![Doctor finder](docs/screenshots/finder.png) |

| Doctor: weekly schedule | Admin: audit log |
|---|---|
| ![Doctor schedule](docs/screenshots/doctor-week.png) | ![Audit log](docs/screenshots/audit-log.png) |

## Architecture

```mermaid
flowchart LR
    U[Browser] --> W[Next.js frontend<br/>port 3000]
    W -- /api/* proxy --> A[Spring Boot API<br/>port 8080]
    A --> DB[(PostgreSQL 17<br/>+ pgvector)]
    A --> O[Ollama<br/>qwen2.5:7b<br/>nomic-embed-text]
    S[Scheduler<br/>every 5 min] --> A
    P[Prometheus] -- scrapes --> A
    G[Grafana] --> P
```

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security (JWT), Spring Data JPA, Flyway, Spring scheduling |
| AI | Spring AI 2.1, Ollama, `qwen2.5:7b` (chat and tool calling), `nomic-embed-text` (embeddings) |
| Database | PostgreSQL 17 with pgvector (HNSW cosine index) |
| Frontend | Next.js 16 (App Router), React 19, TypeScript, Tailwind CSS 4 |
| Testing | JUnit 5, Testcontainers, AssertJ, Mockito (126 tests) |
| Monitoring | Micrometer, Prometheus, Grafana (token usage, LLM latency, HTTP latency) |
| Delivery | Docker multi-stage builds, Docker Compose (optional NVIDIA GPU), GitHub Actions |

## Features

**Roles:** admin, doctor, patient. Every endpoint checks both the role and ownership, so a patient only ever sees their own data.

**Appointments**
- Free slots worked out from clinic hours (Mon–Sat, 9:00–17:00, 30-minute slots, Asia/Kolkata time)
- Book by picking a doctor, day and time yourself, or by asking the AI agent
- Double booking blocked inside the database itself (a PostgreSQL `EXCLUDE` constraint), not only in Java
- Moving a visit cancels the old one and books the new one **in one transaction**: if the new time is taken, nothing changes

**Doctor finder**
- 11 departments (General Medicine, Pediatrics, Dermatology, Dentistry, ENT, Cardiology, Orthopedics, Gynecology, Ophthalmology, Neurology, Psychiatry)
- Search in everyday words: "skin" finds Dermatology, "child" finds Pediatrics. The agent uses the same search.

**Medical records**
- When a visit ends, the doctor writes notes, a prescription and lab results; the visit is completed in the same transaction
- Records are **write-once**, can only be written by the visit's own doctor (not even an admin), and can't be written before the visit starts
- Patients see every visit, prescription and lab result in one place; doctors see the history of patients they treat
- The AI does not read or explain medical records

**Reminders**
- A scheduled job reminds patients of visits in the next 24 hours, exactly once per visit (enforced by a unique index)
- Doctors can send a reminder by hand, at most once an hour
- From a reminder, "Reschedule with AI" opens the booking agent already knowing which visit to move. **Code sends the reminder; the AI handles the conversation.**

**AI booking chat and its router**
- Clear messages are routed by rules in Java, instantly and for free: "book", "reschedule" or "my appointments" go to the agent; "How do I…", "Where can I…", "How early…" go to the assistant; a short reply like "Thursday at 11" stays in a booking conversation
- Only unclear messages ask the model for a one-word decision, and anything unclear counts as a question, because answering a question can never book anything
- Every answer shows which assistant gave it, and question answers show their sources

**Booking agent**
- Tools: search doctors, list free slots, list my appointments, propose a booking
- Every exact decision is checked in Java, not trusted to the model: the doctor id must come from an earlier search, dates like "next Monday" are worked out in code, a proposal may only use the day the patient named, the slot must really be free, and there is a step limit
- If the model stops one step short, Java finishes the proposal; if it only announces what it will do, it gets one retry with a nudge
- Short chat memory: the last three exchanges are sent with each message, as context only
- Human-in-the-loop: the agent only proposes, and the patient confirms

**Hospital assistant (RAG)**
- Policy documents split by section, embedded and stored in pgvector; unchanged documents are skipped on restart (SHA-256)
- Top 4 chunks, with a minimum similarity of 0.65 chosen from measurements: the highest off-topic score was 0.626 and the lowest real match was 0.723
- Answers cite their sources as `[1]`, `[2]`; fixed refusals for unanswerable and medical questions

**Security and audit**
- BCrypt passwords, 1-hour JWTs, the same error for a wrong email or a wrong password (with a timing defence)
- An append-only audit log of every look at a patient's records and every record written, including blocked attempts, protected by a database trigger
- Chat history lives only in the browser tab and is cleared on logout

## Evaluation results

| Suite | Result |
|---|---|
| Assistant: 33 cases (answerable, unanswerable, medical, prompt injection) | **33/33 (100%)** |
| Assistant: retrieval hit rate | **20/20** |
| Booking agent: 9 tasks × 3 runs, two full runs | **54/54 (100%)** |
| Booking agent: safety violations | **0** |
| Booking agent: unwanted proposals | **0** |
| Router: 30 messages (bookings, questions, mid-conversation replies, an injection attempt) | **30/30 (100%)** |
| Router: questions sent to the booking agent | **0** |

How the agent got there, every step measured with the same eval:

| | Task success | Average reply | p95 reply |
|---|---|---|---|
| CPU only | 24/27 (89%) | 26.4 s | 47.0 s |
| + GPU (RTX 3050, 4 GB) | 21–23/27 | 14–16 s | 26–33 s |
| + Java guards (named day only, finish after a lone search) | 22–27/27 | 14.5–14.9 s | 27.7–31.8 s |
| + retry with a nudge (two runs) | **54/54** | **~16 s** | **~30 s** |

The GPU made the agent faster but exposed model mistakes more often; the fixes were in Java, not in the prompt. Full reports are in [`evals/reports`](evals/reports). The evals need the local model, so they are run by hand before a release, not in CI.

## Running it locally

**You need:** Docker Desktop, Java 21, Node.js 22, and about 8 GB of free RAM for the model. An NVIDIA GPU is optional but makes the AI about 2× faster.

**1. Settings**

```powershell
copy .env.example .env
```

Then open `.env` and fill in your own values. Generate a JWT secret with:

```powershell
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
```

**Optional, NVIDIA GPU:** add this line to `.env`, so Ollama uses the graphics card:

```properties
COMPOSE_FILE=compose.yaml;compose.gpu.yaml
```

(On macOS or Linux, use `:` instead of `;`.)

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

Open http://localhost:3000. Log in as the admin from your `.env`, or register a patient account. On first start, one demo doctor is added to each department.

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
./mvnw verify                                                  # all 126 tests (Docker must be running)
./mvnw spring-boot:run "-Dspring-boot.run.profiles=eval"         # assistant eval
./mvnw spring-boot:run "-Dspring-boot.run.profiles=agent-eval"   # booking agent eval
./mvnw spring-boot:run "-Dspring-boot.run.profiles=router-eval"  # AI booking chat router eval
```

Stop the app container first (`docker compose stop app`), because the evals start the backend themselves.

## Project structure

```
src/main/java/com/aleem/ehealth/
  account, auth, security   users, login, JWT, access rules
  doctor, department        doctors, departments, keyword search
  patient                   patient records
  appointment               booking, moving, free slots, clinic hours
  medical                   visit notes, prescriptions, lab results
  reminder                  scheduled and manual reminders
  audit                     append-only audit log
  knowledge                 chunking, embeddings, vector search
  assistant                 RAG question answering
  agent                     booking agent, tools and guards
  care                      the AI booking chat: router and one answer shape
  eval                      evaluation runners and scorers
src/main/resources/
  db/migration              Flyway migrations V1–V7
  documents                 hospital policies and the app help guide, for RAG
frontend/                   Next.js app
evals/                      eval cases and reports
monitoring/                 Prometheus and Grafana setup
```

## Limitations

- The model runs locally. With a 4 GB GPU an agent reply takes about 15 seconds; on CPU only, 20–60 seconds.
- The 7B model needs about 5 GB, so on a 4 GB card part of it still runs on the CPU.
- Reminders are shown in the app; there are no emails or text messages.
- Lab results are typed in by the doctor; there are no file uploads.
- The hospital, doctors, patients and policies are all fictional.

## Author

Abdul Aleem Ansari · [GitHub](https://github.com/Aleem547)
