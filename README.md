# HireFlow
### Enterprise Recruitment & Applicant Tracking Platform (ATS)

[![CI/CD Pipeline](https://img.shields.io/badge/CI%2FCD-GitHub%20Actions-blue.svg)](.github/workflows/ci.yml)
[![Java](https://img.shields.io/badge/Java-21%20LTS-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-61dafb.svg)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5.6-blue.svg)](https://www.typescriptlang.org/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-3.4-38bdf8.svg)](https://tailwindcss.com/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791.svg)](https://www.postgresql.org/)
[![Flyway](https://img.shields.io/badge/Flyway-Migrations-red.svg)](backend/src/main/resources/db/migration/)
[![Docker](https://img.shields.io/badge/Docker-Ready-2496ed.svg)](docker-compose.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

---

## 1. Executive Overview

**HireFlow** is an enterprise applicant tracking system (ATS) and recruitment operations platform engineered to govern the complete talent acquisition lifecycle across multi-tenant organizations. The system combines strict relational integrity, backend-enforced hiring state machines, deterministic eligibility screening, structured interview calibration, and a tool-augmented applicant evaluation copilot within a clean modular monolith.

Architected with **Java 21** and **Spring Boot 3.3.4** on the backend, **React 18** with **TypeScript** and **Tailwind CSS** on the frontend, and **PostgreSQL 16** with **Flyway** migrations for persistence, HireFlow separates deterministic system invariants from advisory reasoning workflows so automated evaluation briefs never bypass domain rules or human approval.

```
Company Registration ➔ Admin Verification ➔ Job Requisition ➔ Candidate Application
       ➔ Deterministic Eligibility Engine ➔ Tool-Augmented Triage Brief ➔ Kanban Pipeline Review
       ➔ Multi-Round Interviews ➔ Scorecard Evaluation ➔ Formal Offer Issuance ➔ Official Hire
```

---

## 2. Core Capabilities & Architectural Invariants

### Recruiter Operations & ATS Pipeline
- **Dual-Mode Candidate Pipeline:** Switch dynamically between an information-dense **List Table** and an interactive 6-column **Kanban Pipeline Board** (`Submitted`, `Under Review`, `Shortlisted`, `Interview`, `Offered`, `Hired`).
- **Tool-Augmented Applicant Triage Briefs:** A bounded multi-step evaluation pipeline (`CandidateTriageAgent`) gathers tenant-isolated job specifications, skill/experience coverage, deterministic eligibility findings, and completed interview scorecards before synthesizing structured JSON fit briefs (`0–100` score, strengths, gap analysis, and role-specific interview probe questions) with inspectable tool-execution traces.
- **Requisition Brief Synthesizer & Cloning:** One-click cloning of existing openings alongside structured role description, responsibilities, and baseline eligibility drafting grounded in the organization's skills catalog.
- **Real-Time Search, Eligibility Filtering & CSV Export:** Filter applicants by candidate name, email, or automated eligibility status (`Eligible`, `Review Required`, `Ineligible`), and export pipeline datasets as CSV.
- **Interview Coordination & 5-Point Scorecards:** Conflict-free round scheduling (`TECHNICAL`, `BEHAVIORAL`, `MANAGERIAL`, `HR`) and structured scorecards capturing ratings and hiring recommendations (`STRONG_HIRE`, `HIRE`, `LEANING_HIRE`, `LEANING_REJECT`, `REJECT`).
- **Formal Offer Management & Talent Pool:** Compensation terms, expiration windows, sourced lead directories, bulk CSV ingestion, and a standalone Python 3 validation CLI (`hireflow-candidate-importer`).

### Candidate Portal & Document Pipeline
- **6-Step Visual Application Stepper:** Interactive stage tracker following submissions from initial intake through interview calibration and offer resolution.
- **Profile Completion & Structured Records:** Granular tracking of academic degrees, grading scales, work experiences, and technical skills.
- **Document Verification:** Resume ingestion enforcing **Apache Tika MIME-type detection**, 10 MB size guards, and SHA-256 checksum persistence.

### Platform Governance, Isolation & Guardrails
- **Deterministic Hiring Guardrails:** Post-synthesis policy validation (`GuardrailPolicyValidator`) verifies every advisory brief against `EligibilityEvaluationService` rules and `ApplicationStateMachine` transitions; hard ineligibility caps aggressive recommendations and requires explicit recruiter confirmation prior to stage transitions.
- **Prompt-Boundary Hardening & Graceful Fallback:** Candidate-supplied free text is isolated inside explicit context delimiters when dispatching to optional external inference providers (Gemini REST / OpenAI-compatible endpoints via Spring `RestClient`), falling back deterministically to the local rubric-synthesis engine when external credentials are absent or unreachable.
- **Strict Multi-Tenant Isolation & Security:** Company-scoped access enforced across service and repository contracts, paired with 15-minute signed JWT access tokens, SHA-256 hashed refresh-token rotation, admin employer verification gates, and immutable `audit_logs` records.

---

## 3. System Architecture

```mermaid
flowchart TD
    subgraph Client Tier [Web Client & Tooling]
        SPA["React 18 + TypeScript SPA<br/>(Nordic Marine Teal & Obsidian UI,<br/>TanStack Query v5, Tailwind CSS)"]
        CLI["Python 3 Talent Importer CLI<br/>(hireflow-candidate-importer)"]
    end

    subgraph Edge Tier [Ingress]
        NGINX["Nginx Alpine Reverse Proxy<br/>(Port 80 / Port 3000, Static SPA & API Proxy)"]
    end

    subgraph Application Tier [Spring Boot 3.3.4 Modular Monolith]
        SEC["Spring Security Filter Chain<br/>(Stateless JWT, Refresh Token Rotation, Tenant Isolation)"]
        
        subgraph Business Domain Modules
            AUTH["auth (Auth & Tokens)"]
            USER["user (Users & RBAC)"]
            COMP["company (Tenant & Approval)"]
            CAND["candidate (Profiles & Docs)"]
            JOB["job (Requisitions & Rules)"]
            APP["application (State Machine & Screening)"]
            INTV["interview (Rounds & Scorecards)"]
            OFR["offer (Formal Offers)"]
            TP["talentpool (Leads & CSV)"]
            COPILOT["copilot (Agentic Triage & Guardrails)"]
            NOTIF["notification (Event Dispatch)"]
            AUDIT["audit (Immutable Logs)"]
        end
    end

    subgraph Inference_Boundary [Optional Reasoning Gateway]
        LLM["Gemini / OpenAI-Compatible REST<br/>(Structured JSON Schema + Deterministic Fallback)"]
    end

    subgraph Persistence Tier [Data & Storage]
        PG[("PostgreSQL 16 Engine<br/>(23 3NF Tables, Flyway Migrations)")]
        FS[("Document Storage Service<br/>(Local Sandbox / AWS S3 Ready)")]
    end

    SPA -->|HTTPS / REST API| NGINX
    CLI -->|Bearer Token / JSON| NGINX
    NGINX -->|Reverse Proxy| SEC
    SEC --> AUTH & USER & COMP & CAND & JOB & APP & INTV & OFR & TP & COPILOT & NOTIF & AUDIT
    
    COPILOT -->|Timed JSON Request| LLM
    AUTH & USER & COMP & CAND & JOB & APP & INTV & OFR & TP & COPILOT & NOTIF & AUDIT -->|Spring Data JPA / Hibernate| PG
    CAND -->|Resumes & Transcripts| FS
```

### Bounded Agentic Triage Execution Flow

Every invocation of `POST /api/v1/recruiter/copilot/applications/{id}/evaluate` executes a deterministic 5-stage orchestration sequence:

1. **Tenant Verification & Context Loading (`load_job_specification`):** Confirms recruiter affiliation with the target job's `company_id` and extracts structured role competencies alongside eligibility criteria.
2. **Dossier & Competency Grounding (`inspect_candidate_dossier`):** Aggregates verified academic credentials, total experience duration, registered skills, and exact keyword overlap against the target requisition.
3. **Evaluation Signal Retrieval (`retrieve_interview_scorecards`):** Collects completed interview rounds and 5-point interviewer feedback ratings attached to the application.
4. **Structured Synthesis (`synthesize_structured_brief`):** Generates a schema-constrained evaluation brief via the configured inference gateway (`GEMINI_REST` / `OPENAI_COMPATIBLE`) when credentials are supplied, or via the built-in deterministic scoring engine in offline environments.
5. **Policy Enforcement & Persistence (`validate_governance_guardrails`):** Clamps out-of-range outputs, prevents advisory recommendations from violating `ApplicationStateMachine` or hard academic `INELIGIBLE` flags, persists the brief and step-level latency trace to `candidate_evaluation_briefs`, and records an audit event (`AI_CANDIDATE_EVALUATED`).

---

## 4. Technology Stack Specification

| Component | Technology | Version | Purpose / Architectural Role |
|---|---|---|---|
| **Backend Language** | Java (LTS) | 21 | Type-safe modular domain services and orchestration |
| **Backend Framework** | Spring Boot | 3.3.4 | Dependency injection, REST APIs, Spring `RestClient` |
| **Security & Auth** | Spring Security / JJWT | 0.12.6 | RFC 7519 JWT access tokens, SHA-256 refresh rotation, BCrypt |
| **ORM & Persistence** | Spring Data JPA / Hibernate | 6.5.3 | Relational mapping, optimistic locking, transactional boundaries |
| **Database Engine** | PostgreSQL | 16 | Normalized relational integrity across 23 tables |
| **Database Migrations** | Flyway | 10.x | Versioned schema evolution (`V1`–`V3`) |
| **Reasoning Gateway** | Spring `RestClient` / Jackson | 3.3.4 | Structured JSON synthesis (Gemini / OpenAI) + deterministic fallback |
| **Document Validation** | Apache Tika | 2.9.2 | Content-based MIME detection and SHA-256 checksums |
| **API Documentation** | Springdoc OpenAPI | 2.6.0 | Interactive Swagger UI explorer at `/swagger-ui/index.html` |
| **Frontend Framework** | React / TypeScript | 18.3 / 5.6 | Modular component architecture and strict type contracts |
| **Build & Dev Tool** | Vite | 5.4.21 | Fast HMR dev server and optimized production bundling |
| **Server-State** | TanStack Query | v5 | Server cache synchronization and optimistic invalidation |
| **Design System** | Tailwind CSS | 3.4 | Nordic Marine Teal (`#0D9488`) and Obsidian (`#06080D`) system |
| **Containerization** | Docker & Docker Compose | 3.8+ | Multi-stage builds, Nginx SPA reverse proxy, local orchestration |
| **Secondary Utility** | Python 3 / pytest | 3.10+ | Standalone candidate CSV validation and import CLI |

---

## 5. Quick Start Guide

### Option A: Complete Stack via Docker Compose (Recommended)

Run PostgreSQL 16, the Spring Boot backend, and the React frontend in one command:

```bash
docker compose up --build -d
```

- **Web Application:** [http://localhost:3000](http://localhost:3000) (or `http://localhost:80`)
- **Backend API & Swagger UI:** [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)
- **PostgreSQL Database:** `localhost:5432` (`hireflow` / `hireflow_secret_password`)

---

### Option B: Local In-Memory Mode (Zero Docker, Zero Database Setup)

The backend ships with an isolated in-memory profile (`local`) powered by H2 in PostgreSQL compatibility mode, and runs all workflows deterministically without requiring external inference API keys:

#### 1. Start the Spring Boot Backend
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```
*(Listens on `http://localhost:8080` with pre-seeded organizations, requisitions, applicants, and interviews. Optionally set `HIREFLOW_AI_API_KEY` or `GEMINI_API_KEY` to enable external Gemini/OpenAI structured inference.)*

#### 2. Start the React Frontend
```bash
cd frontend
npm install
npm run dev
```
*(Listens on `http://localhost:5173`)*

---

### Option C: Standard Local Development (with PostgreSQL)

#### 1. Start PostgreSQL Container
```bash
docker run --name hireflow-postgres \
  -e POSTGRES_DB=hireflow \
  -e POSTGRES_USER=hireflow \
  -e POSTGRES_PASSWORD=hireflow_secret_password \
  -p 5432:5432 -d postgres:16-alpine
```

#### 2. Start Backend & Frontend
```bash
# Terminal 1: Backend
cd backend && mvn clean spring-boot:run

# Terminal 2: Frontend
cd frontend && npm run dev
```

---

## 6. Seeded Demo Accounts Cheat Sheet

| Role | Email | Password | Primary Workflow to Inspect |
|---|---|---|---|
| **Platform Administrator** | `admin@hireflow.dev` | `AdminPass123!` | Verify pending companies, inspect immutable audit logs |
| **Verified Recruiter (TechCorp)** | `recruiter@techcorp.com` | `RecruiterPass123!` | Draft/clone jobs, Kanban board, run agentic candidate triage briefs |
| **Verified Recruiter (InnoSoft)** | `recruiter@innosoft.com` | `RecruiterPass123!` | Sourced talent pool, schedule rounds, evaluate interview scorecards |
| **Pending Recruiter (PendingCo)** | `recruiter@pendingco.com` | `RecruiterPass123!` | Verification gate blocking publication prior to admin approval |
| **Active Candidate (Jane Doe)** | `jane.candidate@example.com` | `CandidatePass123!` | 6-step application stepper, inspect offer details, accept offer |
| **Junior Candidate (John Smith)** | `john.smith@example.com` | `CandidatePass123!` | Profile completion, resume upload, apply to published openings |

---

## 7. Automated Test Suites & Verification

The codebase includes **62 automated tests** across backend services, integration lifecycles, guardrail verification, frontend components, and Python CLI validation:

```bash
# 1. Backend Unit, Guardrail & Integration Tests (35 tests - JUnit 5 / Spring Boot Test)
cd backend && mvn test

# 2. Frontend Component Tests (18 tests across 6 suites - Vitest / RTL)
cd frontend && npm test

# 3. Frontend Production Type-Check & Build Verification
cd frontend && npm run build

# 4. Standalone Candidate Importer Tests (9 tests - pytest)
cd tools/candidate-importer && pytest -v
```

---

## 8. Comprehensive Documentation Library

| Document | Topic & Content |
|---|---|
| [Architecture Specification](docs/ARCHITECTURE.md) | Modular monolith design, domain boundaries, and sequence diagrams |
| [Database Design & ER Diagram](docs/DATABASE_DESIGN.md) | Normalized 3NF tables, constraints, indexes, and Mermaid ER schema |
| [API Documentation](docs/API_DOCUMENTATION.md) | Complete REST API endpoint reference and error schemas |
| [Manual Testing & QA Guide](docs/MANUAL_TESTING_GUIDE.md) | Step-by-step manual test procedures for all roles and negative edge cases |
| [Authentication & Security](docs/AUTHENTICATION_AND_SECURITY.md) | JWT access tokens, SHA-256 refresh rotation, RBAC, and tenant isolation |
| [Business Workflows & State Machine](docs/BUSINESS_WORKFLOWS.md) | Recruitment lifecycle, finite state machine, and eligibility rules |
| [Local Development Setup](docs/LOCAL_SETUP.md) | Developer workstation setup guide |
| [Docker & Orchestration Guide](docs/DOCKER_SETUP.md) | Container configurations, multi-stage builds, volumes, and networks |
| [AWS Cloud Deployment Guide](docs/AWS_DEPLOYMENT.md) | Production deployment architecture on AWS (ECS Fargate, RDS PostgreSQL, S3) |
| [Testing Strategy & Report](docs/TESTING_STRATEGY.md) | Testing pyramid, unit tests, integration tests, and Vitest suites |
| [Implementation Log](docs/IMPLEMENTATION_LOG.md) | Chronological engineering record across build phases |
| [Developer Contribution Guide](docs/DEVELOPMENT_GUIDE.md) | Coding conventions, DTO contracts, and Git workflow standards |

---

## 9. Repository Structure

```text
HireFlow/
├── .github/workflows/ci.yml           # GitHub Actions CI/CD pipeline
├── backend/
│   ├── src/main/java/com/hireflow/
│   │   ├── auth/                      # Authentication & token rotation
│   │   ├── company/                   # Multi-tenant employer governance
│   │   ├── candidate/                 # Profiles, educations, resumes (Tika + SHA-256)
│   │   ├── job/                       # Requisitions & academic criteria
│   │   ├── application/               # Finite state machine & deterministic screening
│   │   ├── copilot/                   # Tool-augmented triage agent, LLM gateway & guardrails
│   │   ├── interview/                 # Conflict-checked rounds & scorecards
│   │   ├── offer/                     # Offer lifecycle & acceptance
│   │   ├── talentpool/                # Passive leads & CSV ingestion
│   │   ├── analytics/                 # Funnel & platform metrics
│   │   ├── notification/              # In-app notification dispatch
│   │   └── audit/                     # Immutable security audit sink
│   ├── src/main/resources/db/migration/ # Flyway SQL migrations (V1–V3)
│   └── src/test/                      # 35 JUnit 5 unit & MockMvc integration tests
├── frontend/
│   ├── src/components/copilot/        # EvaluationBriefPanel & tool-trace UI
│   ├── src/features/                  # Recruiter, Candidate, Admin & Public pages
│   ├── src/services/                  # Typed Axios client contracts
│   └── src/components/**/__tests__/   # 18 Vitest component tests
├── tools/candidate-importer/          # Python 3 CSV validation CLI & pytest suite
├── docs/                              # Engineering & QA documentation suite
├── docker-compose.yml                 # Local full-stack container orchestration
├── .env.example                       # Reference environment variables
└── LICENSE                            # Apache License 2.0
```

---

## 10. License

This project is licensed under the Apache License 2.0. See the [LICENSE](LICENSE) file for details.
