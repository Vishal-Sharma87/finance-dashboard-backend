# Finance Dashboard Backend

A robust, secure REST API built for the Zorvyn fintech assessment. This backend manages financial records, provides dashboard analytics, and features a full administrative suite with Role-Based Access Control (RBAC).

## 🚀 Tech Stack

* **Java 21** (Eclipse Adoptium)
* **Spring Boot 3.5.13**
* **MySQL 8.0** (Dockerized)
* **Spring Security & JWT** (Stateless Authentication)
* **Spring Data JPA** (Hibernate)
* **SpringDoc OpenAPI** (Swagger UI)
* **Lombok & Jakarta Validation**

## 🛠️ Getting Started

### 1. Prerequisites
* Docker
* JDK 21
* Maven 3.x

### 2. Database Setup (Docker)
Run the following command to start the MySQL container:

    docker run --name finance-mysql -e MYSQL_ROOT_PASSWORD=root1234 -e MYSQL_DATABASE=financedb -p 3306:3306 -d mysql:8.0


### 3. Run the Application
Once the database is running, navigate to the project root and start the server:
    mvn spring-boot:run

The server will start on `http://localhost:8080`.

On first startup, a default Admin account is automatically created via `DataSeeder`.

## 🔐 Security & Roles

The system uses **JWT (JSON Web Token)** for stateless authentication. Every protected request must include the token in the `Authorization` header:

```Authorization: Bearer <your_token>```

**Default Admin Credentials:**
* **Email:** `admin@finance.com`
* **Password:** `Admin@1234`

### Role Permissions

| Role | View Records | Create/Update Records | Delete Records | User Management |
|---|---|---|---|---|
| VIEWER | ✅ | ❌ | ❌ | ❌ |
| ANALYST | ✅ | ✅ | ❌ | ❌ |
| ADMIN | ✅ | ✅ | ✅ | ✅ |

> Public registration always assigns the VIEWER role. Only an ADMIN can create ANALYST or ADMIN accounts.

## 📖 API Reference

### Auth
| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Register as VIEWER |
| POST | `/api/auth/login` | Public | Login and receive JWT |

### Financial Records
| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/records` | ANALYST, ADMIN | Create a record |
| GET | `/api/records` | ALL | Get all records (paginated + filtered) |
| GET | `/api/records/{id}` | ALL | Get record by ID |
| PUT | `/api/records/{id}` | ANALYST, ADMIN | Update a record |
| DELETE | `/api/records/{id}` | ADMIN | Soft delete a record |

**Supported query parameters for GET `/api/records`:**
* `type` — INCOME or EXPENSE
* `category` — e.g. Salary, Rent
* `startDate` / `endDate` — format `yyyy-MM-dd`
* `page` / `size` — pagination (default: page=0, size=10)

### Dashboard
| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/api/dashboard/summary` | ALL | Total income, expenses, net balance, category wise totals, monthly trends, recent transactions |

### Admin — User Management
| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/api/admin/users` | ADMIN | Create user with any role |
| GET | `/api/admin/users` | ADMIN | List all users |
| GET | `/api/admin/users/{id}` | ADMIN | Get user by ID |
| PATCH | `/api/admin/users/{id}/role` | ADMIN | Update user role |
| PATCH | `/api/admin/users/{id}/toggle-status` | ADMIN | Enable or disable user |
| DELETE | `/api/admin/users/{id}` | ADMIN | Delete user |

## 📖 Swagger UI
Once running, explore and test all endpoints interactively:

    http://localhost:8080/swagger-ui.html

To test secured endpoints, login via `/api/auth/login`, copy the token, and click **Authorize** at the top of the Swagger page.

## 🏗️ Key Design Decisions

### 1. Soft Delete for Financial Records
Financial records are never permanently deleted. A `deleted` boolean flag marks them as removed. This preserves audit trails and data integrity — a standard requirement in financial systems.

### 2. BigDecimal for Monetary Values
All monetary amounts use `BigDecimal` instead of `float` or `double`. Floating point types introduce rounding errors which are unacceptable in financial calculations.

### 3. Role Seeding via DataSeeder
On first startup, `DataSeeder` checks for an existing Admin using a single targeted query (`existsByRole`) rather than loading all users into memory. This is efficient regardless of user table size.

### 4. Last Admin Protection
The system prevents deleting or disabling the last active Admin account, ensuring the system can never be locked out of its own management interface.

### 5. Stateless Authentication
JWT based stateless auth means no server side sessions are stored. Every request is independently verified, making the system horizontally scalable.

### 6. Separation of Public and Admin Registration
Public `/register` always assigns VIEWER role. A separate protected `/api/admin/users` endpoint allows Admins to create users with any role. This prevents privilege escalation.

## 🧪 Testing

The project includes two layers of tests:

* **Unit Tests** — Service layer tested in isolation using Mockito. Covers valid requests, duplicate handling, disabled accounts, wrong credentials, soft delete behavior, and not found scenarios.
* **Integration Tests** — Controller layer tested with MockMvc and an in-memory H2 database. Covers full request/response cycle including validation errors, authentication, and role enforcement.

## 📁 Package Structure
* `config`: Application and OpenAPI configurations.
* `controller`: REST API endpoints.
* `dto`: Request and Response Data Transfer Objects.
* `entity`: JPA Database models.
* `enums`: System roles and transaction types.
* `exception`: Global error handling and custom exceptions.
* `repository`: Database access layer.
* `security`: JWT filter, service, and security configurations.
* `service`: Core business logic.


## 📝 Assumptions

* The system is designed as an internal finance dashboard, not a public consumer application. This is why public registration is restricted to VIEWER only.
* Financial records belong to the user who created them, tracked via a `createdBy` foreign key.
* Soft delete is preferred over hard delete for all financial records to maintain an audit trail.
* A single default Admin is seeded on first startup to bootstrap the system. The password should be changed after first login.
* Date fields use `LocalDate` (date only, no time component) as financial transactions are date based, not timestamp based.