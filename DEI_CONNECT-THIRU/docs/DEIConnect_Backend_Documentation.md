# DEIConnect — Backend Documentation

**Diversity, Equity & Inclusion Management Platform**
Domain: HR & Workforce · REST API backend (Spring Boot 3.x, Java 17, stateless JWT + RBAC)

---

## 1. Overview

DEIConnect is an enterprise platform for managing the full DEI lifecycle: voluntary demographic
data collection, inclusion surveys, multi-year DEI goals, Employee Resource Groups (ERGs), pay
equity reviews, cross-module reporting, and in-app notifications.

Because the platform handles **sensitive demographic and pay data**, privacy and anonymity are
first-class, mandatory requirements enforced in the **service layer** — never afterthoughts.

This backend exposes a JSON REST API consumed by an Angular/React frontend (frontend is out of
scope for this codebase).

---

## 2. Technical Stack

| Concern | Choice |
|---|---|
| Language / Runtime | Java 17 |
| Framework | Spring Boot 3.2.x |
| Persistence | Spring Data JPA / Hibernate |
| Database | MySQL (primary); code kept portable to PostgreSQL / SQL Server |
| Security | Spring Security, stateless JWT (HS256), method-level RBAC |
| Validation | Jakarta Bean Validation |
| Boilerplate | Lombok |
| JWT library | `io.jsonwebtoken` (jjwt) 0.12.x |

---

## 3. Architecture

### Layered design
```
Controller (REST, @PreAuthorize, @Valid)
      │
Service (business logic + privacy guardrails A–F)
      │
Repository (Spring Data JPA)
      │
Entity (JPA, never exposed at REST layer — DTOs + mappers instead)
```

### Package layout
```
com.deiconnect
├── common
│   ├── audit         AuditLogWriter (guardrail D contract)
│   ├── config        JpaAuditingConfig, PrivacyProperties
│   ├── entity        BaseAuditEntity (created/lastModified timestamps)
│   ├── enums         Role (shared, 6 system roles)
│   ├── error         ApiError, ApiFieldError (standard error body)
│   └── exception     domain exceptions + GlobalExceptionHandler
├── security          JWT provider/filter, SecurityConfig, DeiUserPrincipal, SecurityUtils
├── iam               4.1 Identity & Access Management
├── diversity         4.2 Workforce Diversity Data Management
├── survey            4.3 Inclusion Survey & Sentiment Management
├── goal              4.4 DEI Goal Setting & Progress Tracking
├── erg               4.5 Employee Resource Group Management
├── payequity         4.6 Pay Equity & Equitable Practices Management
├── reporting         4.7 DEI Analytics & Reporting
└── notification      4.8 Notifications & Alerts
```
Each module follows: `entity, enums, dto, mapper, repository, service, controller`.

---

## 4. Security Model

- **Stateless JWT.** Login issues an HS256 token carrying claims: `sub` (email), `uid` (user id),
  `eid` (EmployeeID), `role`. Every request is authenticated from the token — no server session,
  no per-request DB lookup (scales to the 50,000+ survey-peak requirement).
- **RBAC.** Authorities are `ROLE_<RoleName>`. Endpoints are gated with method-level
  `@PreAuthorize(...)`. The service layer adds **row-level ownership** checks where the role gate
  is not enough (guardrails E/F).
- **Public endpoints:** `/api/auth/**` (register, login). Everything else requires a valid JWT.
- **Auth header:** `Authorization: Bearer <token>`.

### System roles (exact enum names)
| Role | Responsibilities |
|---|---|
| `EMPLOYEE` | Submit own self-ID data; take active surveys (anonymously); join/leave ERGs; manage own notifications |
| `DEI_MANAGER` | Create/track DEI goals; generate representation & inclusion metrics (aggregated); manage ERGs |
| `HR_BIZ_PARTNER` | Run pay equity analyses; review pay-gap flags; own remediation (raw pay data restricted to this role + ADMIN) |
| `ERG_LEAD` | Govern own ERG chapter: membership, events, budget |
| `EXECUTIVE` | Read-only consumer of scorecards/dashboards (aggregated + suppressed); recorded as ERG sponsor |
| `ADMIN` | Configure categories/templates/frameworks/reports; manage users/roles; publish reports; sole AuditLog reader |

---

## 5. Data Privacy & Anonymity Guardrails (enforced in the service layer)

| ID | Guardrail | How it is enforced |
|---|---|---|
| **A** | **Minimum group size / k-anonymity** | Before returning any disaggregated demographic/survey/pay metric, the count is checked against a configured threshold (`app.privacy.default-min-group-size`, or the survey's `MinResponseThreshold`). Below threshold → the group is **suppressed** (numeric fields nulled, `suppressed: true`) or not persisted at all. |
| **B** | **Anonymised responses** | Inclusion-survey submissions are folded directly into running aggregates; **no individual-response table exists**, open-text is never persisted, and no endpoint returns a person's answers. |
| **C** | **Consent enforcement** | Demographic data is aggregated only where `ConsentStatus = CONSENTED`; Declined/Pending are excluded from all analytics (enforced in the SQL). |
| **D** | **Audit logging** | Every read/write of sensitive demographic, pay, or survey data writes an `AuditLog` entry via the reusable `AuditLogWriter`. |
| **E** | **Least privilege** | Raw demographic/pay rows are restricted to the narrowest roles; broader roles reach only aggregated, threshold-checked views — via **physically separate endpoints**, not post-filtering. |
| **F** | **Ownership scoping** | EMPLOYEE may act only on their own self-ID data, ERG membership, survey participation, and notifications; ERG_LEAD only on their own chapter. Enforced via `SecurityUtils` ownership checks. |

### Phase-1 constraints
- Notifications are **in-app only** (no email/SMS).
- Demographic and compensation data are **self-declared / internally uploaded** — no HRIS or live
  payroll integration.
- Pay equity analysis metrics (`MedianGapPercent`, `AdjustedGapPercent`, `SignificanceLevel`) are
  calculated by the service from the analysis' pay-gap flags using simple threshold logic.

---

## 6. API Conventions

- **Base path:** all endpoints are under `/api`.
- **Auth:** `Authorization: Bearer <jwt>` on every endpoint except `/api/auth/**`.
- **Pagination:** list endpoints accept Spring `Pageable` params: `?page=0&size=20&sort=field,asc`.
- **Enums:** all status/type/category fields are string enums (sent/received as their names).
- **HTTP verbs:** `POST` create, `GET` read, `PUT` update/state-transition, `DELETE` remove.

### Standard error response
All errors return this JSON shape:
```json
{
  "timestamp": "2026-06-12T10:15:30Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Cannot publish a snapshot whose group size is below the minimum threshold",
  "path": "/api/representation-snapshots/5/publish",
  "fieldErrors": [
    { "field": "email", "message": "must be a well-formed email address", "rejectedValue": "bad" }
  ]
}
```
`fieldErrors` is present only for validation (400) failures.

### Exception → HTTP status mapping
| Exception | Status |
|---|---|
| `ResourceNotFoundException` | 404 Not Found |
| `ConsentRequiredException`, `ForbiddenOperationException` | 403 Forbidden |
| `PrivacyThresholdViolationException`, `AnonymityViolationException` | 422 Unprocessable Entity |
| `ConflictException` | 409 Conflict |
| Validation (`@Valid`) failure | 400 Bad Request |
| Unauthenticated request to protected endpoint | 401 Unauthorized |
| Authenticated but lacking role/ownership | 403 Forbidden |

---

## 7. Modules & Endpoints

> Legend for **Auth**: the roles allowed. "authenticated" = any logged-in user. Additional
> row-level ownership checks (where noted) are applied inside the service.

---

### 4.1 Identity & Access Management (`com.deiconnect.iam`)

**Purpose:** Registration, stateless JWT login, role-based user management, and the system-written
audit trail. This is the identity backbone every other module authorizes against.

**Entities:** `User` (central entity; surrogate `id` = spec UserID, unique `employeeId` business
key, BCrypt `passwordHash`), `AuditLog` (append-only, ADMIN-readable).
**Enums:** `Role` (shared), `UserStatus` (ACTIVE/INACTIVE).

#### Authentication endpoints (public)
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/auth/login` | public | Verifies credentials, returns a JWT + identity snapshot. |

> **There is no self-registration.** User accounts are created **only by ADMIN** via
> `POST /api/users`. An initial ADMIN is seeded at startup (see §9, Bootstrap admin) so the first
> administrator can log in and create everyone else.

#### User endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/users` | ADMIN | Create any user with any role/status. |
| GET | `/api/users` | DEI_MANAGER, HR_BIZ_PARTNER, ERG_LEAD, EXECUTIVE, ADMIN | List users (paginated); optional `?role=`. |
| GET | `/api/users/me` | authenticated | Current user's profile. |
| GET | `/api/users/{id}` | authenticated | Read a user; EMPLOYEE restricted to own id. |
| PUT | `/api/users/me` | authenticated | Update own name/email only. |
| PUT | `/api/users/{id}` | ADMIN | Update role/status/department/grade. |
| DELETE | `/api/users/{id}` | ADMIN | **Soft delete** → status INACTIVE (preserves referential integrity & audit trail). |

#### Audit log endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/audit-logs` | ADMIN | List audit entries; optional `?userId=` & `?entityType=`. No write endpoint (system-written). |

**Guardrails:** D (audit on register/login/user mutations), E (AuditLog ADMIN-only; self-registration cannot pick a privileged role), F (non-ADMIN acts only on own profile).

---

### 4.2 Workforce Diversity Data Management (`com.deiconnect.diversity`)

**Purpose:** Employees voluntarily submit consent-gated self-ID data; DEI managers produce
**anonymised representation metrics** from it. Designed so individuals cannot be re-identified.

**Entities:** `DemographicProfile` (one per employee, `OneToOne`→User, consent-gated),
`RepresentationSnapshot` (aggregated, **no link to individuals** — anonymity by design).
**Enums:** `ConsentStatus`, `DisclosureStatus`, `DemographicDimension`, `SnapshotStatus`.

#### Demographic profile endpoints (owner-scoped — EMPLOYEE only)
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/demographic-profiles` | EMPLOYEE | Create own profile (one per employee); consent mandatory. |
| GET | `/api/demographic-profiles/me` | EMPLOYEE | Read own profile. |
| PUT | `/api/demographic-profiles/me` | EMPLOYEE | Update own profile (incl. withdrawing consent). |

> There is intentionally **no endpoint to list/read other employees' raw profiles** (guardrail E).

#### Representation snapshot endpoints (aggregated)
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/representation-snapshots/generate` | DEI_MANAGER | Aggregate consented profiles by dimension/scope into DRAFT snapshots; sub-threshold groups dropped. |
| GET | `/api/representation-snapshots` | DEI_MANAGER, EXECUTIVE | List snapshots (paginated); filters `dimension`, `departmentId`, `gradeId`, `status`. Suppression re-applied. |
| GET | `/api/representation-snapshots/{id}` | DEI_MANAGER, EXECUTIVE | Get one snapshot (suppressed if below threshold). |
| PUT | `/api/representation-snapshots/{id}/publish` | DEI_MANAGER | DRAFT→PUBLISHED; rejected (422) if below minimum group size. |

**Guardrails:** A (sub-threshold groups never persisted; suppressed on read; publish blocked below threshold), C (only CONSENTED profiles aggregated), D (all profile/snapshot operations audited), E (no raw-profile endpoint for managers).

---

### 4.3 Inclusion Survey & Sentiment Management (`com.deiconnect.survey`)

**Purpose:** ADMIN builds survey templates with a typed question bank; managers launch/close;
employees respond **anonymously**; managers/executives read department/grade inclusion scores.

**Entities:** `InclusionSurvey` (owns questions), `SurveyQuestion`, `SurveyResponseSummary`
(running aggregate — the only place survey input is stored), `SurveyParticipation` (*added* —
a ballot ledger preventing double submission, storing **no answers**).
**Enums:** `SurveyType`, `SurveyStatus`, `QuestionType`, `SurveyDimension`, `SummaryScope`, `SummaryStatus`.

#### Survey endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/surveys` | ADMIN | Create template (DRAFT); optional inline questions. |
| PUT | `/api/surveys/{id}` | ADMIN | Edit metadata (DRAFT only). |
| DELETE | `/api/surveys/{id}` | ADMIN | Delete (DRAFT only; cascades questions). |
| GET | `/api/surveys` | EMPLOYEE, DEI_MANAGER, EXECUTIVE, ADMIN | List; optional `?status=`. EMPLOYEE silently restricted to ACTIVE. |
| GET | `/api/surveys/{id}` | EMPLOYEE, DEI_MANAGER, EXECUTIVE, ADMIN | Get survey + questions; EMPLOYEE sees ACTIVE only. |
| PUT | `/api/surveys/{id}/launch` | DEI_MANAGER, ADMIN | DRAFT→ACTIVE (requires ≥1 question). |
| PUT | `/api/surveys/{id}/close` | DEI_MANAGER, ADMIN | ACTIVE→CLOSED. |
| PUT | `/api/surveys/{id}/publish` | ADMIN | CLOSED→PUBLISHED (results published). |

#### Question endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/surveys/{surveyId}/questions` | EMPLOYEE, DEI_MANAGER, EXECUTIVE, ADMIN | List questions (ordered). EMPLOYEE while ACTIVE. |
| POST | `/api/surveys/{surveyId}/questions` | ADMIN | Add question (DRAFT only). |
| PUT | `/api/surveys/{surveyId}/questions/{questionId}` | ADMIN | Update question (DRAFT only). |
| DELETE | `/api/surveys/{surveyId}/questions/{questionId}` | ADMIN | Delete question (DRAFT only). |

#### Response & summary endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/surveys/{surveyId}/responses` | EMPLOYEE | **Anonymous submission**; folded into running aggregates. Returns an acknowledgement only. |
| GET | `/api/surveys/{surveyId}/summaries` | DEI_MANAGER, EXECUTIVE, ADMIN | Aggregated inclusion scores; suppressed below MinResponseThreshold. |
| PUT | `/api/surveys/{surveyId}/summaries/{summaryId}/publish` | ADMIN | COMPUTED→PUBLISHED; rejected (422) below threshold. |

**Scoring:** inclusion index per submission = mean of normalized numeric answers (Likert 1–5 → 0–100, Binary 0/1 → 0/100; open-text ignored). Summaries hold a running mean per department/grade.
**Guardrails:** A (summaries suppressed below threshold; publish blocked), B (no individual-response storage; open-text never persisted; submit returns only an ack), D (survey lifecycle, question CRUD, submission, summary views/publish audited).

---

### 4.4 DEI Goal Setting & Progress Tracking (`com.deiconnect.goal`)

**Purpose:** DEI managers set multi-year representation targets with an accountability owner and
record periodic progress; executives monitor read-only. **Gap and trend are computed server-side.**

**Entities:** `DEIGoal` (owner→User; owns progress entries), `GoalProgressEntry`.
**Enums:** `GoalDimension`, `GoalStatus`, `ProgressTrend`, `ProgressStatus`.

#### Goal endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/goals` | DEI_MANAGER | Create goal (starts ACTIVE); validates `ownerId`. |
| PUT | `/api/goals/{id}` | DEI_MANAGER | Update goal incl. status (Achieved/OffTrack/Superseded). |
| GET | `/api/goals` | DEI_MANAGER, EXECUTIVE, ADMIN | List; filters `dimension`, `status`, `ownerId`. |
| GET | `/api/goals/{id}` | DEI_MANAGER, EXECUTIVE, ADMIN | Get one goal. |

#### Progress endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/goals/{goalId}/progress` | DEI_MANAGER | Add reading; `gapToTarget` and `trend` computed; starts DRAFT. |
| GET | `/api/goals/{goalId}/progress` | DEI_MANAGER, EXECUTIVE, ADMIN | List progress entries (paginated). |
| PUT | `/api/goals/{goalId}/progress/{progressId}` | DEI_MANAGER | Update DRAFT entry; gap/trend recomputed. |
| PUT | `/api/goals/{goalId}/progress/{progressId}/confirm` | DEI_MANAGER | DRAFT→CONFIRMED (then immutable). |

**Computation:** `gapToTarget = targetValue − actualValue`; `trend` compares this reading's actual to the prior entry in the goal's "better" direction (`targetValue ≥ baselineValue` ⇒ higher-is-better).
**Note:** spec's `CommentaryID` is modelled as a free-text `commentary` field (no Commentary entity defined).
**Guardrails:** D (goal/progress mutations audited); derived fields never trusted from the client.

---

### 4.5 Employee Resource Group Management (`com.deiconnect.erg`)

**Purpose:** Employees discover/join ERG chapters; ERG leads govern their own chapter's members
and events/budget; managers/admins set up chapters and assign leadership/sponsorship; executives
review sponsored chapters. **MemberCount is derived from active memberships.**

**Entities:** `ERG` (two User FKs: `executiveSponsor`, `ergLead`; *added* `mission`; owns
memberships + events), `ERGMembership` (employee→User), `ERGEvent` (`budgetSpent` as BigDecimal).
**Enums:** `ErgFocus`, `ErgStatus`, `MembershipRole`, `MembershipStatus`, `EventType`, `EventStatus`.

#### ERG endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/ergs` | DEI_MANAGER, ADMIN | Create chapter (ACTIVE, memberCount 0); requires `ergLeadId`. |
| PUT | `/api/ergs/{id}` | DEI_MANAGER, ADMIN, ERG_LEAD | Update. ERG_LEAD: own chapter, descriptive fields only (cannot reassign sponsor/lead). |
| GET | `/api/ergs` | all authenticated | Directory; filters `focus`, `status`. |
| GET | `/api/ergs/{id}` | all authenticated | Get one chapter. |

#### Membership endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/ergs/{ergId}/memberships` | EMPLOYEE | Self-join (reactivates a prior membership if previously left). |
| DELETE | `/api/ergs/{ergId}/memberships/me` | EMPLOYEE | Self-leave → INACTIVE. |
| GET | `/api/ergs/{ergId}/memberships/me` | EMPLOYEE | Own membership in this chapter. |
| GET | `/api/ergs/{ergId}/memberships` | DEI_MANAGER, ERG_LEAD, EXECUTIVE, ADMIN | List members (paginated). |
| PUT | `/api/ergs/{ergId}/memberships/{membershipId}` | ERG_LEAD | Update member role/status (own chapter only). |

#### Event endpoints
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/ergs/{ergId}/events` | ERG_LEAD | Create event (own chapter). |
| PUT | `/api/ergs/{ergId}/events/{eventId}` | ERG_LEAD | Update event (own chapter). |
| DELETE | `/api/ergs/{ergId}/events/{eventId}` | ERG_LEAD | Delete event (own chapter). |
| GET | `/api/ergs/{ergId}/events` | all authenticated | List events (paginated). |
| GET | `/api/ergs/{ergId}/events/{eventId}` | all authenticated | Get one event. |

**Guardrails:** F (ERG_LEAD confined to own chapter for edits/members/events; EMPLOYEE confined to own membership), D (chapter/membership/event mutations audited). `memberCount` recomputed after every membership change.

---

### 4.6 Pay Equity & Equitable Practices Management (`com.deiconnect.payequity`)

**Purpose:** HR business partners record pay equity analyses and the disparity flags they surface,
assign remediation owners, and track remediation. **Most sensitive module** — raw gaps live behind
an HR/ADMIN-only surface; managers/executives see only suppressed, published summaries.

**Entities:** `PayEquityAnalysis` (runBy→User; `ControlVariables` as a set; owns flags),
`PayGapFlag` (analysis→; remediationOwner→User). No individual compensation rows are stored.
**Enums:** `PayDimension`, `ControlVariable`, `AnalysisStatus`, `FlagStatus`.

#### Raw surface — HR_BIZ_PARTNER / ADMIN only
| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/pay-equity/analyses` | HR_BIZ_PARTNER | Run/create analysis (DRAFT); `runBy` set server-side. |
| PUT | `/api/pay-equity/analyses/{id}` | HR_BIZ_PARTNER | Update analysis (DRAFT only). |
| PUT | `/api/pay-equity/analyses/{id}/publish` | HR_BIZ_PARTNER | DRAFT→PUBLISHED. |
| GET | `/api/pay-equity/analyses` | HR_BIZ_PARTNER, ADMIN | List (full, raw); filters `dimension`, `status`. |
| GET | `/api/pay-equity/analyses/{id}` | HR_BIZ_PARTNER, ADMIN | Get full analysis. |
| POST | `/api/pay-equity/analyses/{analysisId}/flags` | HR_BIZ_PARTNER | Create a pay gap flag. |
| PUT | `/api/pay-equity/analyses/{analysisId}/flags/{flagId}` | HR_BIZ_PARTNER | Remediate (set owner + status). |
| GET | `/api/pay-equity/analyses/{analysisId}/flags` | HR_BIZ_PARTNER, ADMIN | List flags (full, raw gap regardless of group size). |

#### Aggregated surface — DEI_MANAGER, EXECUTIVE, HR_BIZ_PARTNER, ADMIN
| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/pay-equity/published/analyses` | DEI_MANAGER, EXECUTIVE, HR_BIZ_PARTNER, ADMIN | PUBLISHED analyses only; summary (no run-by). |
| GET | `/api/pay-equity/published/analyses/{id}` | same | Published analysis summary (404 if not published). |
| GET | `/api/pay-equity/published/analyses/{analysisId}/flags` | same | Flags of a published analysis; gap & count **suppressed** below min group size; remediation owner never exposed. |

**Guardrails:** E (raw surface unreachable by aggregated roles — separate endpoints, not filtering), A (published flags suppressed below threshold), D (reads **and** writes audited — pay is most sensitive). Analysis gap/significance values are calculated server-side from the analysis flags.

---

### 4.7 DEI Analytics & Reporting (`com.deiconnect.reporting`)

**Purpose:** ADMIN defines/publishes DEI reports (which metrics, what scope); managers/HR/executives
pull a **live dashboard** that stitches representation, inclusion, ERG, goal, and pay-equity figures
into one payload. Reads only already-suppressed aggregates, so privacy composes.

**Entity:** `DEIReport` (aggregate; `metrics` as a set; *added* nullable `scopeValue`).
**Enums:** `ReportScope`, `ReportMetric`, `ReportStatus`.

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/reports` | ADMIN | Create report definition (DRAFT; generatedDate = today). |
| PUT | `/api/reports/{id}` | ADMIN | Edit scope/metrics (DRAFT only). |
| PUT | `/api/reports/{id}/publish` | ADMIN | DRAFT→PUBLISHED. |
| DELETE | `/api/reports/{id}` | ADMIN | Delete report. |
| GET | `/api/reports` | DEI_MANAGER, HR_BIZ_PARTNER, EXECUTIVE, ADMIN | List definitions; non-ADMIN see PUBLISHED only. |
| GET | `/api/reports/{id}` | same | Get definition (consumers: PUBLISHED only). |
| GET | `/api/reports/{id}/data` | same | **Computed dashboard** — live metric values for the report's scope. |

**Metric sources (`/data`):** RepresentationByDimension → published RepresentationSnapshots;
InclusionIndex → average of published SurveyResponseSummaries; ERGMembershipRate → distinct active
members ÷ active users; GoalAttainmentRate → achieved ÷ total goals; PayEquityGap → published
analyses' org/dimension-level gaps.
**Guardrails:** A (every source pre-suppressed; report cannot surface a sub-threshold value), D (report mutations + data views audited), least privilege (consumers see PUBLISHED only).

---

### 4.8 Notifications & Alerts (`com.deiconnect.notification`)

**Purpose:** Each user has a private in-app inbox they fully control; the rest of the platform has
an internal hook to push alerts. **In-app only** (Phase 1).

**Entity:** `Notification` (user→User; own `createdDate`).
**Enums:** `NotificationCategory`, `NotificationStatus`.
**Internal API:** `NotificationEmitter.emit(userId, category, message)` — other modules inject this
to emit alerts (survey launch, goal milestone, ERG event, pay-equity completion, report published).

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/notifications` | authenticated | List own notifications; optional `?status=`. |
| GET | `/api/notifications/unread-count` | authenticated | Count of own UNREAD (badge). |
| GET | `/api/notifications/{id}` | authenticated | Get own notification (ownership enforced). |
| PUT | `/api/notifications/{id}/read` | authenticated | Mark own notification READ. |
| PUT | `/api/notifications/{id}/dismiss` | authenticated | Dismiss own notification. |
| PUT | `/api/notifications/read-all` | authenticated | Mark all own UNREAD → READ (bulk). |
| POST | `/api/notifications/emit` | ADMIN | Emit a system notification to a specific user. |

**Guardrails:** F (every read/update resolves to the caller's own notifications; cross-user access rejected), least privilege (only ADMIN emits via the API; otherwise system-internal).

---

## 8. Cross-Cutting: Audit Log

`AuditLog(AuditID, UserID, Action, EntityType, RecordID, Timestamp)` is written by the reusable
`AuditLogWriter` whenever sensitive data is read or written. It is **system-written** (no create/
update/delete endpoint) and **ADMIN-readable** via `GET /api/audit-logs`. Example actions:
`REGISTER`, `LOGIN`, `CREATE_PROFILE`, `GENERATE_SNAPSHOT`, `SUBMIT_SURVEY`, `RUN_ANALYSIS`,
`VIEW_PUBLISHED_FLAGS`, `VIEW_REPORT_DATA`, `EMIT_NOTIFICATION`.

---

## 9. Configuration & Running

### Key configuration (`application.yml`, override via environment variables)
| Property | Env var | Default | Purpose |
|---|---|---|---|
| `spring.datasource.url` | `DB_URL` | local MySQL `deiconnect` | JDBC URL |
| `spring.datasource.username` | `DB_USERNAME` | `root` | DB user |
| `spring.datasource.password` | `DB_PASSWORD` | `root` | DB password |
| `spring.jpa.hibernate.ddl-auto` | `JPA_DDL_AUTO` | `update` | Schema management (use `validate` + migrations in prod) |
| `app.jwt.secret` | `JWT_SECRET` | dev secret | HS256 signing key (**override in prod**, ≥ 32 chars) |
| `app.jwt.expiration-ms` | `JWT_EXPIRATION_MS` | `86400000` | Token lifetime (24h) |
| `app.privacy.default-min-group-size` | `PRIVACY_MIN_GROUP_SIZE` | `5` | k-anonymity suppression floor |
| `server.port` | `SERVER_PORT` | `7000` | HTTP port |
| `app.bootstrap.enabled` | `BOOTSTRAP_ADMIN_ENABLED` | `true` | Seed initial ADMIN on startup |
| `app.bootstrap.email` | `BOOTSTRAP_ADMIN_EMAIL` | `admin@deiconnect.local` | Initial admin login |
| `app.bootstrap.password` | `BOOTSTRAP_ADMIN_PASSWORD` | `ChangeMe!123` | Initial admin password (**rotate after first login**) |
| `app.bootstrap.employee-id` | `BOOTSTRAP_ADMIN_EMPLOYEE_ID` | `ADMIN001` | Initial admin EmployeeID |
| `app.bootstrap.name` | `BOOTSTRAP_ADMIN_NAME` | `System Administrator` | Initial admin name |

### Build & run
```bash
# Build
mvn clean package

# Run
java -jar target/deiconnect-backend-0.0.1-SNAPSHOT.jar
#   or
mvn spring-boot:run
```

### Bootstrap admin
On startup, `AdminUserInitializer` seeds an ADMIN from `app.bootstrap.*` **only if** no user with
the configured admin email exists. This is required because user creation is ADMIN-only and there
is no self-registration. **Override the default password** (`BOOTSTRAP_ADMIN_PASSWORD`) and rotate
it after first login.

### Quick start (auth flow)
```bash
# 1. Log in as the seeded admin → returns { "token": "...", ... }
curl -X POST http://localhost:7000/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@deiconnect.local","password":"ChangeMe!123"}'

# 2. As ADMIN, create a user (any role)
curl -X POST http://localhost:7000/api/users \
  -H "Authorization: Bearer <admin-token>" \
  -H "Content-Type: application/json" \
  -d '{"employeeId":"E1001","name":"Ada Lovelace","email":"ada@corp.com",
       "password":"Passw0rd!","role":"DEI_MANAGER",
       "departmentName":"SOFTWARE_ENGINEERING"}'

# 3. That user logs in and calls a protected endpoint
curl http://localhost:7000/api/notifications/unread-count \
  -H "Authorization: Bearer <token>"
```

---

## 10. Design Decisions & Deviations from the Spec

| Area | Decision |
|---|---|
| `User.passwordHash` | Added (not in entity list) — required for JWT auth; never exposed in any DTO. |
| Surrogate keys | Every table has a `Long id` (= the spec's named ID, e.g. UserID/SurveyID); business keys like `EmployeeID` are unique columns. |
| User creation | **ADMIN-only** (`POST /api/users`). No self-registration; the only public auth endpoint is login. An initial ADMIN is seeded at startup (`app.bootstrap.*`). |
| User deletion | `DELETE /api/users/{id}` is a **soft delete** (status INACTIVE) — User is referenced (non-cascading) by many entities. |
| `SurveyParticipation` | **Added entity** — prevents double survey submission, stores no answers (anonymity preserved). |
| Survey `KeyThemeSentiment` | Left null / not auto-computed (NLP out of Phase-1 scope). |
| `GoalProgressEntry.CommentaryID` | Modelled as a free-text `commentary` field (no Commentary entity defined). |
| `ERG.mission` | **Added field** — the feature list mentions mission statements though the entity omits it. |
| `DEIReport.scopeValue` | **Added nullable field** — identifies the specific department/grade/period target. |
| Pay equity statistics | `MedianGapPercent`/`AdjustedGapPercent`/`SignificanceLevel` are calculated server-side from pay-gap flags using simple threshold logic. |
| Report values | Computed live on `/data` from suppressed sources (not snapshotted at publish time). |
| Notification emission | `NotificationEmitter` interface is available but **not yet wired** into earlier modules. |

---

## 11. Module ↔ Base Path Quick Reference

| Module | Base path(s) |
|---|---|
| Identity & Access | `/api/auth`, `/api/users`, `/api/audit-logs` |
| Workforce Diversity | `/api/demographic-profiles`, `/api/representation-snapshots` |
| Inclusion Survey | `/api/surveys` (+ `/questions`, `/responses`, `/summaries`) |
| DEI Goals | `/api/goals` (+ `/progress`) |
| ERG Management | `/api/ergs` (+ `/memberships`, `/events`) |
| Pay Equity | `/api/pay-equity/analyses`, `/api/pay-equity/published` |
| Analytics & Reporting | `/api/reports` |
| Notifications | `/api/notifications` |

---

*Generated for the DEIConnect backend (Spring Boot 3.x, Java 17). All eight modules implemented
across a layered architecture with JWT/RBAC security and the A–F privacy guardrails enforced in
the service layer.*
