# DORA Auditor — Shared Progress & Agent Handoff

Single source of truth for **Antigravity** and **Claude** so both assistants stay in sync on what is done, what is in progress, and what comes next.

> **Read order for any agent starting a session:**
> 1. `AGENTS.md` (project rules, invariants, working mode)
> 2. `PROGRESS.md` (this file — current state & next step)
> 3. Run `git status` and `git diff` to see uncommitted work from the other agent or the user.

---

## Current Focus

- **Goal:** Finish a clean, working, demoable portfolio MVP quickly — then deepen understanding in parallel on interview-critical modules.
- **Mode:** **Portfolio Ship-First Mode** (active, agreed 2026-12-19 — see `AGENTS.md` §1)
- **Active branch:** `main`

---

## Coordination Protocol (Antigravity + Claude)

1. **Claim before editing:** Mark the step you are working on as `[~]` (in progress) with your agent name before modifying code.
2. **One step at a time:** Keep changes small and scoped to one checklist item.
3. **Never overwrite uncommitted work:** Inspect `git status` / `git diff` first. Do not revert changes you did not make.
4. **Verify honestly:** Run the relevant test command (`./mvnw test` or `uv run pytest`) and record the actual result in the Handoff Log.
5. **Update this file last:** Mark finished items `[x]`, update **Next Up**, and append one line to the **Handoff Log**.
6. **Do not duplicate status elsewhere:** `README.md` is updated as a dedicated step near release; avoid editing it piecemeal on every step.

---

## Status Checklist

### Already Completed
- [x] Architecture & diagrams (`docs/banner.svg`; `design/` is gitignored, so local only)
- [x] Local PostgreSQL 16 (`deploy/docker-compose.yml`)
- [x] `incident-svc` Flyway schema (`V1__init.sql`: `incident.incident`, `incident.idempotency_key`)
- [x] `incident-svc` RTS (EU 2024/1772) rules engine (7 criteria + `RtsClassificationEngine`)
- [x] `incident-svc` FSM (`IncidentStatus`, `Incident.transitionTo()`) + `@Version` optimistic locking
- [x] `incident-svc` dual-clock deadline calculation (`min(classifiedAt + 4h, awarenessAt + 24h)`)
- [x] `incident-svc` REST API (`POST /v1/incident` with idempotency, `GET /v1/incident/{id}`, `GET /v1/incidents`, `PATCH /v1/incident/{id}/status`) + RFC 7807 `GlobalExceptionHandler`
- [x] `incident-svc` unit tests (`RtsClassificationEngineTest`, `IncidentServiceImplTest`) + Javadoc pass
- [x] `agent-svc` project setup (`pyproject.toml`, `uv.lock`, `app/config.py`)
- [x] `agent-svc` Pydantic v2 schema (`app/schemas/incident.py` — `IncidentProposal`)
- [x] `agent-svc` basic Gemini structured extractor (`app/extractor.py`)
- [x] `agent-svc` regulatory markdown chunker (`app/rag/chunker.py`)
- [x] `agent-svc` RAG index glue (`app/rag/index.py` embedding/save/load) & synthetic test file (`tests/test_rag_index.py`)

### Roadmap — Ordered for Fast Portfolio Delivery

#### Step 0: `incident-svc` Correctness & RTS Alignment (Done)
- [x] Fix item 1: removed `.version(0L)` on new `Incident` entities in `IncidentServiceImpl` (leaves `version` `null` so Spring Data JPA calls `persist()` — still needs live Testcontainers check once Docker is running)
- [x] Fix item 2: aligned RTS (EU 2024/1772) rules and article citations (Art. 1–7, Art. 8(1), Art. 9(1)–(6): `maliciousUnauthorizedAccess` standalone under Art. 9(5)(b), `dataIntegrityImpacted` as 1 threshold under Art. 9(5)(a), duration >24h or `serviceDowntimeMinutes` >2h under Art. 3/9(3), economic impact costs/losses only under Art. 7/9(6), financial counterparts & transactions under Art. 1/9(1))
- [x] Fix item 3: late classification deadline per RTS (EU 2025/301) Art. 5(2) (`classifiedAt + 4h` when classified >= 24h after awareness)
- [x] Fix item 4: stopped silently defaulting/treating missing (`null`) regulatory metrics as "not major"; added `requiresHumanReview` and `missingFields` to `ClassificationResult` and `IncidentResponse`

#### Step 1: Finish Regulatory RAG Retrieval & Citations
- [x] Implement `search()` and `enforce_citations()` in `agent-svc/app/rag/index.py` (5/5 tests pass)
- [x] Add RTS 2024/1772 corpus from EUR-Lex (`scripts/fetch_regulation.py`, all 13 articles, wording unchanged), index builder (`app/rag/build.py`) and retrieval eval (`evals/retrieval.py`); `min_score` 0.6 checked and kept
- [ ] Add RTS 2025/301 (reporting time limits) and the DORA 2022/2554 incident articles the same way, then re-run the eval. `min_score` cannot reject same-domain questions the corpus does not answer, so the drafter needs a "not found" path

#### Step 2: Thin End-to-End Demo (alert → extract → `incident-svc` → classification)
*Synthetic alerts only; guardrails land in Step 3.*
- [x] Fix `agent-svc/app/extractor.py`: configured model, logged model + prompt version, shared lazy client (`app/gemini.py`), `ExtractionError` on empty/invalid output
- [x] `IncidentProposal`: reject impossible numbers; unstated facts are `None` instead of guessed
- [ ] Sync `IncidentProposal` with the new Java `IncidentRequest` fields (`maliciousUnauthorizedAccess`, `serviceDowntimeMinutes`, `affectedFinancialCounterpartsPercentage`, `affectedTransactionsPercentage`, `affectedTransactionsValuePercentage`)
- [ ] Take `source`, `sourceEventId`, `detectedAt`, `awarenessAt` from the API request, not the LLM. `isCriticalService` and `serviceId` may be `None` but Java requires them: a human or service catalogue must fill them before `POST /v1/incident`
- [ ] Expose a FastAPI extract-proposal endpoint in `agent-svc/main.py`
- [ ] Wire HTTP client (`httpx`) from `agent-svc` → `incident-svc` (`POST /v1/incident`, keeping AI advisory only)

#### Step 3: Guardrails (PII & Prompt-Injection)
- [ ] Add PII sanitizer (scrub emails, names, account numbers, IPs, tokens) before LLM calls
- [ ] Add prompt-injection boundary/defense for untrusted alert/log inputs + unit tests

#### Step 4: LangGraph Drafter + HITL Gate
- [ ] Build LangGraph drafting workflow (4h initial / 72h intermediate / 1-month final draft templates) grounded in RAG hits with citation enforcement
- [ ] Add Human-in-the-Loop `interrupt()` approval gate + checkpointer
- [ ] Expose FastAPI endpoints for drafting a report and resuming HITL

#### Step 5: Persistence & Verification
- [ ] Bug: enforce idempotency-key expiry in `incident-svc` (`IdempotencyKeyRecord.isExpired()` is never called, so keys never expire); failing test first
- [ ] Add append-only audit log table & writes in `incident-svc` (Flyway `V2__audit_log.sql`)
- [ ] Add Testcontainers integration test in `incident-svc` covering idempotency, FSM, and optimistic locking
- [ ] Build `agent-svc` eval harness (30–50 synthetic incidents + field accuracy, citation precision, hallucination rate metrics)

#### Step 6: Portfolio Polish & Deployment
- [ ] Add GitHub Actions CI (`./mvnw test`, `uv run pytest`, eval check)
- [ ] Add Dockerfiles for `incident-svc` and `agent-svc` (+ Helm/K8s manifests)
- [ ] Update root `README.md` and `agent-svc/README.md` to reflect actual implemented features, endpoints (`/v1/incident`), and Spring Boot version (`4.1.1`)
- [ ] Add 1-command local demo script / curl walkthrough for recruiters & interviewers

### Parked: `incident-svc` review findings (2026-12-20)
*From code review plus the regulation text. Items 1–4 fixed by Antigravity; remaining 3 items still open.*
- [x] `IncidentServiceImpl` sets `.version(0L)` on new incidents — removed `.version(0L)`; unit test verifies `null`, still confirm on real PostgreSQL once Docker Desktop is running
- [x] RTS 2024/1772 Art. 8(1) / 9 — fixed rules & article citations across `IncidentRequest`, all 7 criteria, and `RtsClassificationEngine`
- [x] RTS 2025/301 Art. 5(2) — late classification deadline now uses `classifiedAt + 4h` when classified >= 24h after awareness
- [x] Missing facts treated as "below threshold" — removed silent defaults in `IncidentRequest` and added `requiresHumanReview` + `missingFields`
- [ ] Persist the classification inputs and criteria met (audit evidence)
- [ ] Authenticate approvals; `actorId` is optional and unverified
- [ ] Concurrent requests with the same idempotency key likely give 500; malformed JSON / bad UUID give 500 and expose the exception message

### Deferred (Out of Scope for Now — see `AGENTS.md` §9)
- `compliance-svc` / GDPR Art. 17 crypto-shredding
- Mock NCA gateway (BaFin/EBA) + Resilience4j
- Chaos fault injection
- Kafka messaging (REST-only for MVP)
- APRA CPS 230

---

## Next Up

1. **`agent-svc` only for now.** Sync `IncidentProposal` with the 5 new Java fields (Step 2).
2. Add RTS 2025/301 to the corpus (Step 1), then the FastAPI extract endpoint (Step 2). Confirm incident creation on real PostgreSQL before the live call to `incident-svc`.

---

## Handoff Log

| Date | Agent | Step / Action | Files Touched | Verification | Notes |
|---|---|---|---|---|---|
| 2026-12-19 | Antigravity | Created shared progress & handoff tracker | `PROGRESS.md` | Inspected git status/log & source files (no tests run) | Uncommitted files already present: `AGENTS.md`, `agent-svc/pyproject.toml`, `agent-svc/app/rag/`, `agent-svc/tests/`, `skills/` |
| 2026-12-19 | Antigravity | Enabled Portfolio Ship-First Mode & added Claude pointer | `AGENTS.md`, `CLAUDE.md`, `PROGRESS.md` | Docs-only edit | Ready to start Step 1 (`search()` and `enforce_citations()`) |
| 2026-12-19 | Claude | Removed mode contradictions, corrected doc/code mismatches, moved thin E2E demo to Step 2 | `AGENTS.md`, `PROGRESS.md` | `uv run --frozen pytest`: 3 failed (`NotImplementedError`, expected Step 1 stubs); Java tests not run | Found idempotency TTL bug, added to Step 5 |
| 2026-12-19 | Claude | Implemented `search()` and `enforce_citations()`; study notes in Notion ("Dora Auditor" page) | `agent-svc/app/rag/index.py`, `agent-svc/tests/test_rag_index.py`, `PROGRESS.md` | `uv run --frozen pytest -q`: 5 passed | Citation check only sees the chunker's format and does not prove a source supports the claim |
| 2026-12-19 | Antigravity | Enriched 5 Notion subpages with generic deep-dive sections & doc links; added Google-style docstrings to all `agent-svc` functions | `agent-svc/app/rag/index.py`, `agent-svc/app/rag/chunker.py`, `agent-svc/app/extractor.py`, `agent-svc/main.py`, `PROGRESS.md` | `uv run --frozen pytest -q`: 5 passed; `py_compile` clean | Confirmed all `incident-svc/src/main` methods already have Javadocs (only private `HashUtils()` omitted) |
| 2026-12-20 | Claude | Hardened extractor and schema; recorded `incident-svc` review findings | `agent-svc/app/extractor.py`, `agent-svc/app/gemini.py`, `agent-svc/app/schemas/incident.py`, `agent-svc/app/rag/index.py`, `agent-svc/tests/test_extractor.py`, `PROGRESS.md` | `uv run --frozen pytest -q`: 13 passed; 2 live Gemini calls on synthetic alerts looked correct. Java: 13/14, 1 error (Docker not running) | No `incident-svc` code changed |
| 2026-12-20 | Antigravity | Fixed `incident-svc` items 1–4 (failing tests first) & synced `PROGRESS.md` (preserving Claude's `agent-svc` updates) | `IncidentServiceImpl.java`, `IncidentRequest.java`, `IncidentResponse.java`, `ClassificationResult.java`, `RegulatoryCriterion.java`, all 7 criterion classes, `RtsClassificationEngine.java`, `RtsClassificationEngineTest.java`, `IncidentServiceImplTest.java`, `PROGRESS.md` | `incident-svc/mvnw -o test -Dtest=RtsClassificationEngineTest,IncidentServiceImplTest`: 23/23 passed (12 RTS + 11 service). `IncidentSvcApplicationTests` not run (Docker daemon unavailable) | Confirm item 1 on real PostgreSQL once Docker Desktop is running; sync `IncidentProposal` in Step 2 with the 5 new Java request fields |
| 2026-12-20 | Claude | Added the real RTS 2024/1772 corpus, index builder and retrieval eval | `agent-svc/corpus/RTS_2024_1772.md`, `agent-svc/scripts/fetch_regulation.py`, `agent-svc/app/rag/build.py`, `agent-svc/app/rag/index.py` (comment), `agent-svc/evals/retrieval.py`, `agent-svc/tests/test_corpus.py`, `agent-svc/.gitignore` | `uv run --frozen pytest -q`: 16 passed. Live eval: recall@1 18/20, recall@4 20/20; at 0.6, off-topic rejected 5/5, near-miss 0/5 | `corpus/index.json` is generated and gitignored. Questions were written by Claude and are few, so treat the numbers as a baseline |
