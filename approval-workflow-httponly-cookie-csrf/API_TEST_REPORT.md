# API Test Report — Approval Workflow Management System (HttpOnly Cookie + CSRF)

**Base URL:** `http://localhost:8080`  
**Swagger UI:** `http://localhost:8080/swagger-ui/index.html`  
**OpenAPI JSON:** `http://localhost:8080/v3/api-docs`  
**Database:** MongoDB 9.0.8 (`approval_flow_db`, collections: `users`, `requests`)  
**Automated Unit & Security Suite:** `mvnw.cmd clean test` — 26/26 tests passed (`AuthControllerTest`, `RequestControllerTest`, `JwtServiceTest`, `SecurityFlowTest`, `AuthServiceTest`, `RequestServiceTest`, `UserServiceTest`).

## 1. Swagger UI & OpenAPI Verification

- `GET /swagger-ui/index.html`: **200 OK** (sets `XSRF-TOKEN` cookie, `HttpOnly=false`).
- `GET /v3/api-docs`: **200 OK** (`18` paths, `22` operations across 3 groups: `Authentication` [4], `Users` [5], `Requests` [13]; security scheme `csrfToken` in header `X-XSRF-TOKEN`).
- Browser verification in Swagger UI confirmed `POST /api/auth/login` -> **200 OK** (sets `HttpOnly; SameSite=Lax` `accessToken` cookie), `GET /api/requests` -> **200 OK** (retains cookie), and `POST /api/auth/logout` -> **200 OK** (clears cookie).

## 2. All 22 Endpoints — Positive Test Results

| # | Method | Endpoint | Test Role / Account | Expected | Actual | Result | Notes |
|---|---|---|---|---|---|---|---|
| 1 | `GET` | `/api/auth/csrf` | Public | 200 | 200 | PASSED | Issues `XSRF-TOKEN` cookie and returns `{headerName, token}` |
| 2 | `POST` | `/api/auth/register` | Public + CSRF | 201 | 201 | PASSED | Created `neha.test@approvalflow.test` with role `USER`, BCrypt hash, no `passwordHash` in response |
| 3 | `POST` | `/api/auth/login` | Public + CSRF (`asha`, `ravi`, `admin`) | 200 | 200 | PASSED | Sets `HttpOnly; SameSite=Lax` `accessToken` cookie; JSON body has user profile only |
| 4 | `POST` | `/api/auth/logout` | `USER` (`asha@approvalflow.test`) + CSRF | 200 | 200 | PASSED | Clears `accessToken` cookie (`Max-Age=0`); subsequent `/api/users/me` returned 401 |
| 5 | `GET` | `/api/users/me` | `USER` (`asha@approvalflow.test`) | 200 | 200 | PASSED | Returned Asha Nair's profile |
| 6 | `GET` | `/api/users` | `ADMIN` (`admin@approvalflow.test`) | 200 | 200 | PASSED | Returned paginated users list |
| 7 | `GET` | `/api/users/{id}` | `ADMIN` (`admin@approvalflow.test`) | 200 | 200 | PASSED | Returned newly created user by ID |
| 8 | `PUT` | `/api/users/{id}` | `ADMIN` + CSRF | 200 | 200 | PASSED | Updated user name and email in MongoDB |
| 9 | `PATCH` | `/api/users/{id}/active` | `ADMIN` + CSRF | 200 | 200 | PASSED | Deactivated (`false`) and reactivated (`true`) user account |
| 10 | `POST` | `/api/requests` | `USER` (`asha@approvalflow.test`) + CSRF | 201 | 201 | PASSED | Created `DRAFT` request; `createdBy.userId` stored as BSON `ObjectId` |
| 11 | `GET` | `/api/requests` | `USER` (`asha`) & `ADMIN` (`admin`) | 200 | 200 | PASSED | `USER` sees own non-deleted requests only; `ADMIN` sees all non-deleted requests (status filter verified) |
| 12 | `GET` | `/api/requests/by-user/{userId}` | `USER` (`asha` own ID) | 200 | 200 | PASSED | Returned paginated requests for creator |
| 13 | `GET` | `/api/requests/{id}` | `USER` (`asha` own request) | 200 | 200 | PASSED | Returned full request including embedded SLA and history |
| 14 | `PUT` | `/api/requests/{id}` | `USER` (`asha` creator, `DRAFT`) + CSRF | 200 | 200 | PASSED | Updated title, description, priority; incremented `version` |
| 15 | `POST` | `/api/requests/{id}/submit` | `USER` (`asha` creator, `DRAFT`) + CSRF | 200 | 200 | PASSED | Transitioned `DRAFT` -> `PENDING`; set `submittedAt` and 3-day SLA |
| 16 | `PATCH` | `/api/requests/{id}/assign/{reviewerId}` | `ADMIN` + CSRF | 200 | 200 | PASSED | Assigned `Ravi Kumar` (`REVIEWER`) and appended `ASSIGNED` history |
| 17 | `POST` | `/api/requests/{id}/approve` | `REVIEWER` (`ravi.reviewer@approvalflow.test`) + CSRF | 200 | 200 | PASSED | Transitioned `PENDING` -> `APPROVED` with embedded `decision` |
| 18 | `POST` | `/api/requests/{id}/reject` | `REVIEWER` (`ravi.reviewer@approvalflow.test`) + CSRF | 200 | 200 | PASSED | Transitioned `PENDING` -> `REJECTED` with embedded `decision` |
| 19 | `POST` | `/api/requests/{id}/escalate` | `REVIEWER` (`ravi`) on overdue `REQ-2026-000003` + CSRF | 200 | 200 | PASSED | Transitioned `PENDING` -> `ESCALATED`; set `sla.breached=true` |
| 20 | `POST` | `/api/requests/{id}/close` | `ADMIN` + CSRF | 200 | 200 | PASSED | Transitioned `APPROVED` -> `CLOSED` with `closedAt` |
| 21 | `POST` | `/api/requests/{id}/archive` | `ADMIN` + CSRF | 200 | 200 | PASSED | Marked `CLOSED` request `archived=true` with `archivedAt` (`version=7`, `historyCount=6`) |
| 22 | `DELETE` | `/api/requests/{id}` | `USER` (`asha` creator, `DRAFT`) + CSRF | 200 | 200 | PASSED | Soft-deleted `DRAFT` request; subsequent `GET` returned `404` |

## 3. Negative & Security Test Cases

| Test Case | Expected | Actual | Result | Notes |
|---|---|---|---|---|
| `GET /api/requests` without login cookie | 401 | 401 | PASSED | JSON `ApiErrorResponse` |
| `POST /api/auth/register` without `X-XSRF-TOKEN` | 403 | 403 | PASSED | CSRF rejection JSON |
| `POST /api/auth/register` duplicate email | 400 | 400 | PASSED | `"Email is already registered"` |
| `POST /api/auth/login` inactive user (`suresh@approvalflow.test`) | 401 | 401 | PASSED | Rejected at login |
| `POST /api/auth/login` wrong password | 401 | 401 | PASSED | `"Invalid email or password"` |
| `GET /api/users` as `USER` (`asha`) | 403 | 403 | PASSED | `@PreAuthorize("hasRole('ADMIN')")` enforced |
| `POST /api/requests` without `X-XSRF-TOKEN` | 403 | 403 | PASSED | CSRF protection enforced |
| `POST /api/requests` blank title (validation) | 400 | 400 | PASSED | Field validation errors returned |
| `GET /api/requests/by-user/{otherId}` as `USER` | 403 | 403 | PASSED | Ownership rule enforced |
| `GET /api/requests/{id}` on soft-deleted request (`6744c0a1f1a2b3c4d5e6f707`) | 404 | 404 | PASSED | Soft-deleted document hidden |
| `POST /api/requests/{id}/escalate` before SLA `dueAt` | 400 | 400 | PASSED | `"SLA deadline has not passed"` |
| `POST /api/requests/{id}/close` on `PENDING` request (`6744c0a1f1a2b3c4d5e6f709`) | 400 | 400 | PASSED | Invalid workflow transition rejected |
| `GET /api/users/me` after `POST /api/auth/logout` | 401 | 401 | PASSED | Cleared cookie rejected |

## 4. Database Verification

- Confirmed `db.getSiblingDB("approval_flow_db").getCollectionNames()` returns `["users", "requests"]` only.
- Confirmed `createdBy.userId`, `assignedReviewer.userId`, and `decision.by.userId` are persisted as MongoDB `ObjectId` values.
