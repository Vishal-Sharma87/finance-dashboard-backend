# Finance Dashboard Backend

A production-oriented REST API backend for a multi-role finance dashboard system. Built with Spring Boot 3, Spring Security 6, and MySQL, this project goes beyond basic CRUD — it implements stateless JWT authentication, a three-tier role-based access control model, financial record management with soft delete, aggregated dashboard analytics, and a full administrative user management suite, all backed by a layered test strategy using Mockito and MockMvc.

---

## Tech Stack

| Layer      | Technology                            |
| ---------- | ------------------------------------- |
| Language   | Java 21 (Eclipse Adoptium)            |
| Framework  | Spring Boot 3.5.13                    |
| Security   | Spring Security 6 + JWT (JJWT 0.12.3) |
| Database   | MySQL 8.0 (Docker)                    |
| ORM        | Spring Data JPA (Hibernate 6)         |
| Validation | Jakarta Validation                    |
| API Docs   | SpringDoc OpenAPI 2.3 (Swagger UI)    |
| Testing    | JUnit 5, Mockito, MockMvc, H2         |
| Utilities  | Lombok                                |

---

## Architecture Overview

The project follows a strict layered architecture:

```
Controller  →  Service  →  Repository  →  Database
     ↑              ↑
  DTOs only     Entities only
```

- Controllers never touch entities directly — all data flows through DTOs
- Services own all business logic and enforce domain rules
- Repositories are thin — only query definitions, no logic
- Security is enforced at both the route level (SecurityConfig) and method level (@PreAuthorize ready)
- All exceptions are handled centrally via GlobalExceptionHandler — no raw errors ever reach the client

---

## Getting Started

### Prerequisites

- Docker
- JDK 21
- Maven 3.x
- IntelliJ IDEA with [EnvFile plugin](https://plugins.jetbrains.com/plugin/7861-envfile)

### 1. Configure Environment

```bash
cp .env.example .env
```

Fill in your values in `.env`. The `.env.example` file documents all required variables.

### 2. Run the Application

Open the project in IntelliJ, then hit **Run**.

Spring Boot automatically starts the MySQL container via Docker Compose before the application boots. No manual `docker run` or `docker compose up` needed.

Hibernate manages the schema automatically via `ddl-auto: update`. No SQL scripts needed.

On first startup, `DataSeeder` bootstraps a default Admin account and logs the credentials to the console. This uses a single targeted `COUNT` query (`existsByRole`) rather than a full table scan — intentional for efficiency at any user table size.

**Default Admin Credentials**

- Email: `admin@finance.com`
- Password: `Admin@1234`

### 3. Explore the API

```
http://localhost:8080/swagger-ui.html
```

---

## Security Model

### JWT Authentication

The API uses stateless JWT authentication via Spring Security 6. No server-side sessions are stored. Every request is independently verified against the token signature and expiry claim.

```
POST /api/auth/login  →  returns signed JWT
All protected requests  →  Authorization: Bearer <token>
```

The JWT filter (`JwtAuthenticationFilter`) intercepts every request, extracts the token, validates it, and populates the `SecurityContext` before the request reaches any controller.

### Role-Based Access Control

Three roles with strictly enforced permissions:

| Role    | View Records | Create / Update | Delete Records | Manage Users |
| ------- | ------------ | --------------- | -------------- | ------------ |
| VIEWER  | Yes          | No              | No             | No           |
| ANALYST | Yes          | Yes             | No             | No           |
| ADMIN   | Yes          | Yes             | Yes            | Yes          |

Role enforcement happens at the route level in `SecurityConfig` using `HttpMethod`-specific rules, not just path-level guards. A VIEWER hitting `POST /api/records` gets `403 Forbidden` before the request reaches the service layer.

### Privilege Escalation Prevention

Public registration via `/api/auth/register` always assigns the `VIEWER` role — the role field is intentionally absent from the public registration DTO. Only an authenticated ADMIN can create users with elevated roles via the protected `/api/admin/users` endpoint. This is a deliberate security design decision, not a missing feature.

### Disabled Account Enforcement

Disabled users are rejected at the Spring Security layer via the `.disabled(!user.isActive())` flag on the `UserDetails` object. This means a disabled user cannot authenticate or access any endpoint — including those that only require `VIEWER` access. The `InternalAuthenticationServiceException` wrapping behavior of Spring Security is handled explicitly in `AuthService` to return clean `401` responses.

---

## API Reference

### Authentication (Public)

| Method | Endpoint             | Description                                          |
| ------ | -------------------- | ---------------------------------------------------- |
| POST   | `/api/auth/register` | Register a new account — always assigned VIEWER role |
| POST   | `/api/auth/login`    | Authenticate and receive a signed JWT                |

### Financial Records

| Method | Endpoint            | Access         | Description                                 |
| ------ | ------------------- | -------------- | ------------------------------------------- |
| POST   | `/api/records`      | ANALYST, ADMIN | Create a financial record                   |
| GET    | `/api/records`      | All roles      | Paginated, filterable record listing        |
| GET    | `/api/records/{id}` | All roles      | Fetch a single record by ID                 |
| PUT    | `/api/records/{id}` | ANALYST, ADMIN | Update a record                             |
| DELETE | `/api/records/{id}` | ADMIN          | Soft delete — record is hidden, not removed |

**Filter parameters for `GET /api/records`:**

| Parameter   | Type                  | Description                |
| ----------- | --------------------- | -------------------------- |
| `type`      | `INCOME` or `EXPENSE` | Filter by transaction type |
| `category`  | String                | Filter by category         |
| `startDate` | `yyyy-MM-dd`          | Filter from date           |
| `endDate`   | `yyyy-MM-dd`          | Filter to date             |
| `page`      | Integer               | Page index (default 0)     |
| `size`      | Integer               | Page size (default 10)     |

Filtering and pagination are handled in a single JPQL query in the repository layer — no in-memory filtering.

### Dashboard Analytics

| Method | Endpoint                 | Access    | Description                  |
| ------ | ------------------------ | --------- | ---------------------------- |
| GET    | `/api/dashboard/summary` | All roles | Aggregated financial summary |

Response includes:

- Total income and total expenses (separate `SUM` queries per type)
- Net balance (calculated in Java to avoid SQL rounding concerns)
- Category-wise totals (`GROUP BY category`)
- Monthly income and expense trends (`GROUP BY year, month, type`)
- 5 most recent transactions

All values are computed via targeted JPQL aggregation queries — no full table scans, no in-memory aggregation.

### User Management (ADMIN only)

| Method | Endpoint                              | Description                 |
| ------ | ------------------------------------- | --------------------------- |
| POST   | `/api/admin/users`                    | Create a user with any role |
| GET    | `/api/admin/users`                    | List all users              |
| GET    | `/api/admin/users/{id}`               | Get user by ID              |
| PATCH  | `/api/admin/users/{id}/role`          | Reassign a user's role      |
| PATCH  | `/api/admin/users/{id}/toggle-status` | Enable or disable a user    |
| DELETE | `/api/admin/users/{id}`               | Permanently delete a user   |

---

## Key Engineering Decisions

### BigDecimal for All Monetary Values

`float` and `double` cannot precisely represent decimal fractions in binary (0.1 + 0.2 ≠ 0.3 in IEEE 754). For financial data even sub-rupee rounding errors are unacceptable. All monetary fields use `BigDecimal` throughout — entities, DTOs, and aggregation queries.

### Soft Delete for Financial Records

Financial records are never hard deleted. A `deleted` boolean flag marks them as inactive. All queries explicitly filter on `deleted = false`. This preserves a full audit trail, supports potential recovery workflows, and reflects how real financial systems treat data — permanent deletion of transaction history is rarely acceptable under financial regulations.

### Last Admin Protection

`AdminService` prevents deleting or disabling the last active Admin in the system. Without this, a single misconfigured `DELETE` or `PATCH` call could permanently lock the system out of its own admin interface. The check runs before any destructive operation on an Admin-role user.

### Efficient Role Existence Check

`DataSeeder` uses `existsByRole(Role.ADMIN)` — a single SQL `COUNT` query — to check if an Admin already exists before seeding. Using `findAll().stream().anyMatch()` was explicitly considered and rejected: it performs a full table scan and loads every user object into memory regardless of table size.

Adding a database index on the `role` column was also considered and rejected. The column has low cardinality (only 3 possible values: VIEWER, ANALYST, ADMIN), which makes a B-tree index largely ineffective and adds unnecessary write overhead on every `INSERT` and `UPDATE`.

### DTO Separation

JPA entities are never serialized directly in API responses. Dedicated DTOs define the exact contract of each endpoint. This prevents accidental leakage of sensitive fields (`password`, `deleted`), avoids Hibernate lazy-loading exceptions during JSON serialization, and decouples the API contract from the database schema.

### Spring Security 6 Stateless Session

`SessionCreationPolicy.STATELESS` is enforced in `SecurityConfig`. No `HttpSession` is created or maintained. Each request is a self-contained, independently verifiable unit — a prerequisite for horizontal scalability.

---

## Testing Strategy

Two distinct layers of tests with clear separation of concern:

### Unit Tests (Mockito)

Located in `src/test/.../service/`

All external dependencies (repositories, JWT service, authentication manager) are mocked. Tests verify pure business logic in complete isolation from the database and Spring context.

Covers:

- Successful registration and token generation
- Duplicate email and duplicate username rejection
- Correct role assignment (always VIEWER on public register)
- Login with valid credentials
- Login with wrong password (`BadCredentialsException`)
- Login with disabled account (`InternalAuthenticationServiceException` wrapping)
- Record creation with current user resolution from `SecurityContext`
- Soft delete behavior — `deleted` flag set to `true`, not removed
- Record not found on fetching or updating a non-existent ID
- Record not found when accessing a soft-deleted record

### Integration Tests (MockMvc + H2)

Located in `src/test/.../controller/`

Full request-response cycle tested through the real Spring Security filter chain against an in-memory H2 database. Each test class resets the database in `@BeforeEach` to ensure isolation.

Covers:

- Valid registration returns `201` with correct role in response
- Empty request body returns `400` with per-field validation errors
- Invalid email format returns `400`
- Password below minimum length returns `400`
- Duplicate email registration returns `409`
- Valid login returns `200` with signed token
- Wrong password returns `401`
- Non-existent user login returns `401`
- Empty login body returns `400`

---

## Swagger UI

```
http://localhost:8080/swagger-ui.html
```

All endpoints are documented. To test secured endpoints, authenticate via `/api/auth/login`, copy the returned token, and use the Authorize button at the top of the Swagger page.

---

## Package Structure

```
financedashboardbackend/
├── config/       — DataSeeder, application bootstrap
├── controller/   — REST controllers (thin, no business logic)
├── dto/          — Request and response contracts
├── entity/       — JPA-mapped domain models
├── enums/        — Role, TransactionType
├── exception/    — GlobalExceptionHandler, AppException, ErrorResponse
├── repository/   — Spring Data JPA interfaces with custom JPQL queries
├── security/     — JwtService, JwtAuthenticationFilter, SecurityConfig, UserDetailsServiceImpl
└── service/      — Business logic, domain rules, data orchestration
```

---

## Assumptions

- Designed as an internal finance tool, not a public consumer application. Public registration is intentionally restricted to VIEWER to reflect this.
- Financial records track their creator via a `createdBy` foreign key — useful for future per-user filtering or audit trail features.
- `LocalDate` is used for transaction dates rather than `LocalDateTime` — financial transactions are date-based events, not time-based ones.
- The default seeded Admin password is intended to be changed after first login in any real deployment.

## Known Limitations

- JWT tokens cannot be invalidated before expiry. A disabled user's existing token remains valid for up to 24 hours. Production resolution: token blacklist or Redis-based session invalidation.
- Monthly trend data returns numeric month values (1-12). Name formatting is a frontend concern and intentionally omitted.
- Integration tests use H2 in-memory database. H2 is not fully identical to MySQL — MySQL-specific query behavior may differ in edge cases.
