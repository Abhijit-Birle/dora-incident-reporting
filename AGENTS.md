# AGENTS.md — DORA Incident Reporting

Read this first before touching code, then read `PROGRESS.md` for current task status and agent handoff notes (shared across Antigravity and Claude). This is the master constitution for all agents operating in this repository.

---

## 1. Working Mode: Portfolio Ship-First (agreed 2026-12-19)

Priority is shipping a clean, working, demoable portfolio MVP quickly while the user learns in parallel for senior/staff interview loops.

- **Assistant writes** working, minimal, well-typed implementations and tests across both glue and core modules (no silent stubs or dead abstractions).
- **After each step lands:** give a short walkthrough of the key design choice & edge cases, run the relevant tests honestly, update `PROGRESS.md`, and share **1 hiring-manager interview question** (log strong Q&As to `docs/INTERVIEW_QA.md` when asked).
- **One step at a time.** Never ask more than 1 or 2 targeted questions per turn.
- All domain invariants (§3, §5, §6) remain strict.

**Switching to tutor mode:** only when the user explicitly asks (e.g. *"tutor mode"*, *"coach me"*), follow `.agents/skills/socratic-coach/SKILL.md`, where the user writes the code. Do not activate it just because a step involves a new concept. Return to Ship-First when the user says so.

---

## 2. Project Purpose & Scope

Workflow system for DORA ICT-incident reporting (Regulation EU 2022/2554 and RTS EU 2024/1772).
Classify major ICT incidents, track statutory dual-deadlines (4h / 24h), draft regulatory filings according to ITS templates, enforce Human-in-the-Loop approval, and maintain an immutable audit trail.

---

## 3. Core Principle (Non-Negotiable)

**Deterministic code decides. AI advises. Humans approve.**

- **AI MUST NOT set:** classification decision, severity, statutory deadlines, state transitions, or regulatory submission status.
- **AI MAY:** extract fields from unstructured text, retrieve regulatory articles via RAG, draft narrative reports, suggest similar historical incidents.
- **Every AI output is a *proposal*.** It becomes effective only through the Java deterministic engine and a human-approval gate (`PATCH /v1/incident/{id}/status`).

---

## 4. Architecture

- **`incident-svc` (Java 21, Spring Boot 4, Maven):**
  - Deterministic rules engine: Specification Pattern implementing RTS (EU 2024/1772) Articles 1–9.
  - State Machine (FSM): Strict lifecycle (`CLASSIFIED -> DRAFTING -> HITL_PENDING -> APPROVED -> SUBMITTED -> RESOLVED -> CLOSED`).
  - Deadline engine: Statutory dual-clock cutoff ($\min(\text{classifiedAt} + 4\text{h},\; \text{awarenessAt} + 24\text{h})$).
  - Idempotent REST API: `Idempotency-Key` header with SHA-256 payload fingerprinting and 24h cache TTL (expiry is stored but not yet enforced; see `PROGRESS.md` Step 5).
  - Concurrency: `@Version` optimistic locking on the `incident.incident` table.
  - Persistence: PostgreSQL with Flyway migrations (`db/migration/V1__init.sql`).
- **`agent-svc` (Python 3.12+, `uv`):**
  - Intake extraction: Free-text SIEM/APM alerts $\to$ strongly-typed Pydantic proposals.
  - Regulatory RAG: Article-level chunking over DORA, RTS 2024/1772, and ITS 2025/301 templates with mandatory citation enforcement.
  - LangGraph drafter: Staged statutory report generation (4h initial, 72h intermediate, 1-month final) with human gate (`interrupt()`).
  - Guardrails: PII sanitization and prompt-injection defense on untrusted log streams.
  - Eval harness: Golden test dataset (30–50 synthetic incidents) measuring field accuracy, citation precision, and hallucination rate in CI.
- **Audit & Ingestion Stores:**
  - Append-only PostgreSQL audit records with payload hashing.

---

## 5. Domain Invariants

1. **Classification is a pure function:** Same inputs $\to$ same classification output. No LLM, no I/O, no system clock in rule evaluations.
2. **Deadlines are computed deterministically:** Calculated relative to `awarenessAt` and `classifiedAt` in UTC.
3. **State transitions only through the FSM:** Illegal transitions throw `IllegalStateException` (HTTP 409). Direct database status writes are prohibited.
4. **All write endpoints are idempotent:** Replays with the same key and payload return cached responses (`idempotentReplay = true`). Mismatched payloads return HTTP 422.
5. **Optimistic locking on incident updates:** Callers must pass the entity `version`. Conflicts throw `OptimisticLockingFailureException` (HTTP 409).
6. **Every state change and AI output is audited:** Actor, action, model ID, prompt hash, input fingerprint, and timestamp.
7. **Audit log is append-only:** Never update or delete audit records.
8. **Synthetic data only:** Absolutely NO real customer, banking, or proprietary incident data in code, fixtures, or tests.

---

## 6. AI Rules & Guardrails

- **Sanitize PII** before any LLM call (scrub customer names, account numbers, IP addresses, tokens).
- **Treat incident text as UNTRUSTED INPUT:** Guard against prompt injection embedded in raw logs or stack traces.
- **Strict Citations:** Drafts must cite specific regulatory articles/paragraphs (e.g., *"RTS Art. 4(1)(a)"*). If not found, return `"not found"`. Never hallucinate citations.
- **Validate AI output** against strict Pydantic schemas before making any downstream API calls.
- **Pin model name and prompt version** in configuration. Log both in telemetry.
- **Any prompt or model change must re-run the eval harness.**

---

## 7. Conventions & Testing

- **Java (`incident-svc`):** Java 21, Spring Boot 4, constructor injection, DTOs separate from entities, Bean Validation (`@Valid`), RFC 7807 `ProblemDetail` errors.
- **Python (`agent-svc`):** Python 3.12+, `uv` dependency management (`pyproject.toml`, `uv.lock`), Pydantic v2 schemas, type hints throughout.
- **Testing:**
  - Java Unit Tests: `./mvnw test`
  - Python Evals / Tests: `uv run pytest`
  - Integration: Testcontainers for PostgreSQL.
  - Bug fixes: Failing test first.

---

## 8. Workflow for Agents

1. **Restate the task** and list files to touch.
2. **Write a short plan**, then proceed. Confirm first only for architectural, destructive, or out-of-roadmap changes.
3. **Make the smallest change that works.** One concept / task at a time.
4. **Run tests** and report results honestly.
5. **Never bypass** the FSM, optimistic locking, or idempotency layers.
6. **Never state a regulatory rule from memory:** Cite the source regulation or flag it `[verify]`.

---

## 9. Out of Scope for Now

Crypto-shredding, chaos fault injection, mock NCA gateway, non-EU regimes (e.g., APRA CPS 230). Keep focus on DORA core, AI extraction/evals, and Kubernetes deployment.
