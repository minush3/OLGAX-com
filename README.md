# 🏢 OLGAX HR Management System

[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Next.js](https://img.shields.io/badge/Next.js-16.4.2-black?style=for-the-badge&logo=next.js&logoColor=white)](https://nextjs.org/)
[![React](https://img.shields.io/badge/React-19.3.0-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev/)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-v4-38B2AC?style=for-the-badge&logo=tailwind-css&logoColor=white)](https://tailwindcss.com/)

A modern, full-stack enterprise Human Resource and Payroll Management System. **OLGAX HR** streamlines employee onboarding, organizational hierarchy, flexible salary structures, and automated payroll execution through a secure Java Spring Boot backend and an intuitive Next.js web application.

---

## 📑 Table of Contents

- [Overview & Key Features](#-key-features)
- [System Architecture](#-system-architecture)
- [Tech Stack](#-tech-stack)
- [Repository Structure](#-repository-structure)
- [Quick Start with Docker Compose](#-quick-start-with-docker-compose-recommended)
- [Manual / Local Development Setup](#-manual--local-development-setup)
  - [Prerequisites](#prerequisites)
  - [1. Database Setup](#1-database-setup)
  - [2. Backend Setup (`hr-system`)](#2-backend-setup-hr-system)
  - [3. Frontend Setup (`hr-frontend`)](#3-frontend-setup-hr-frontend)
- [Configuration & Environment Variables](#-configuration--environment-variables)
- [REST API Reference](#-rest-api-reference)
  - [Employee Endpoints](#employee-endpoints)
  - [Departments & Positions](#departments--positions)
  - [Salary Structures & Deductions](#salary-structures--deductions)
  - [Payroll Runs & Payslips](#payroll-runs--payslips)
  - [Contractor Payments](#contractor-payments)
- [Running Automated Tests](#-running-automated-tests)
- [Troubleshooting & FAQs](#-troubleshooting--faqs)
- [License](#-license)

---

## ✨ Key Features

- **👥 Employee Directory & Lifecycle Management**:
  - Full CRUD capabilities: create, update, search, filter, and remove employee records.
  - Comprehensive profile viewer modal with department and position association.
- **🏢 Organizational Structure**:
  - Department and position directory tracking for workforce organization.
- **💰 Dynamic Salary Structure & Deductions**:
  - Configurable base salaries, allowances, and bonuses.
  - Flexible deduction rules supporting both **fixed** amounts and **percentage-based** calculations (e.g., Pension/EPF, Taxes, Insurance).
  - Effective date tracking and active/historical salary structure management.
- **⚡ Automated Payroll Engine**:
  - Period-based payroll run triggers (`startDate`, `endDate`, `paymentDate`).
  - Automated calculation of gross pay, itemized deductions, and net salary.
  - Lifecycle state tracking (`DRAFT` → `APPROVED` → `PAID`).
  - Detailed payslip generation accessible per employee or payroll run.
  - Configurable deductions only: the v0.1 engine does not apply country-specific or automatic tax rules.
- **📊 Interactive Frontend Dashboards**:
  - Responsive web interface built with **Next.js 16**, **React 19**, and **Tailwind CSS v4**.
  - Real-time search, interactive dialogs, and comprehensive payroll management dashboard (`/payroll`).
- **🐳 Production-Ready Containerization**:
  - Multi-stage Docker builds for backend and frontend.
  - Built-in PostgreSQL healthcheck ensuring reliable orchestration boot order.
  - Runs with non-root security standards inside containers.

---

## 🏛 System Architecture

```mermaid
graph TD
    Client["User Browser / Client"]

    subgraph Docker Network [olgax_network]
        Frontend["Next.js Frontend (hr-frontend)<br/>Port: 3000"]
        Backend["Spring Boot REST API (hr-system)<br/>Port: 8080"]
        Database[("PostgreSQL 16 DB<br/>Port: 5432")]
    end

    Client -->|HTTP / UI| Frontend
    Frontend -->|REST API Requests| Backend
    Backend -->|Spring Data JPA / JDBC| Database
```

---

## 💻 Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend** | [Next.js 16](https://nextjs.org/) (App Router), [React 19](https://react.dev/), [TypeScript](https://www.typescriptlang.org/), [Tailwind CSS v4](https://tailwindcss.com/), [Lucide React](https://lucide.dev/), [Base UI](https://base-ui.com/) |
| **Backend** | [Java 21](https://openjdk.org/), [Spring Boot 4.x](https://spring.io/projects/spring-boot), Spring Data JPA, Hibernate, Jakarta Validation, Lombok |
| **Database** | [PostgreSQL 16](https://www.postgresql.org/) (Production/Docker), [H2 Database](https://www.h2database.com/) (Unit & Integration Testing) |
| **Build & Tooling** | Gradle 8.x wrapper, npm, Docker & Docker Compose |

---

## 📂 Repository Structure

```text
OLGAX-com/
├── .env.example             # Template environment configuration
├── docker-compose.yml       # Complete multi-service orchestration
├── hr-frontend/             # Next.js web application
│   ├── app/                 # Next.js App Router pages
│   │   ├── layout.tsx       # Sidebar navigation and global layout
│   │   ├── page.tsx         # Employee management dashboard
│   │   ├── departments/     # Department management
│   │   └── payroll/         # Interactive payroll run & payslip dashboard
│   ├── components/          # Reusable UI components & dialogs
│   ├── Dockerfile           # Multi-stage production container build
│   ├── package.json         # Node.js dependencies and scripts
│   └── tsconfig.json        # TypeScript configuration
├── hr-system/               # Spring Boot REST API
│   ├── src/main/java/com/olgax/hr/
│   │   ├── controller/      # REST endpoints (Employees, Payroll, Salary, etc.)
│   │   ├── dto/             # Request & response data transfer objects
│   │   ├── exception/       # Global exception handling & error responses
│   │   ├── model/           # JPA entities (Employee, Payslip, Deduction, etc.)
│   │   ├── repository/      # Spring Data JPA repositories
│   │   └── service/         # Business logic & calculation services
│   ├── src/main/resources/  # application.properties & database configs
│   ├── src/test/java/       # Comprehensive JUnit 5 & Mockito test suite
│   ├── build.gradle         # Gradle dependencies and plugins
│   ├── Dockerfile           # Multi-stage Temurin JDK 21 build
│   └── gradlew / gradlew.bat# Gradle build wrapper
└── README.md                # Project documentation
```

---

## 🐳 Quick Start with Docker Compose (Recommended)

The easiest way to launch the complete system (PostgreSQL + Spring Boot API + Next.js UI) is with Docker Compose.

### 1. Clone the repository

```bash
git clone https://github.com/minush3/OLGAX-com.git
cd OLGAX-com
```

### 2. Configure Environment Variables

Create your local `.env` file from the provided example:

```bash
# On Linux / macOS
cp .env.example .env

# On Windows (PowerShell)
Copy-Item .env.example .env
```

Edit `.env` and replace `REPLACE_WITH_A_LONG_RANDOM_PASSWORD` before starting. Never commit `.env`.

### 3. Launch Containers

```bash
docker compose up -d --build
```

Compose will automatically:
1. Boot PostgreSQL 16 and verify database readiness via healthchecks.
2. Build and run the Spring Boot backend service on port `8080`.
3. Build and launch the Next.js frontend on port `3000`.

### 4. Access the Applications

- **Web Frontend**: [http://localhost:3000](http://localhost:3000)
- **Backend API**: [http://localhost:8080](http://localhost:8080)
- **PostgreSQL**: `localhost:5433` (bound to loopback; credentials are in `.env`)

To stop the containers:

```bash
docker compose down
```

The named PostgreSQL volume `olgax_postgres_data` is preserved by `docker compose down`. Avoid `docker compose down -v` unless you explicitly intend to delete the database. See [DEPLOYMENT.md](./DEPLOYMENT.md) for operations and backup instructions.

---

## 🛠 Manual / Local Development Setup

If you prefer to run services individually without Docker:

### Prerequisites

- **Java Development Kit (JDK)**: Java 21 or higher
- **Node.js**: v20.x or v22.x LTS and `npm`
- **PostgreSQL**: Version 15+ running locally

---

### 1. Database Setup

Ensure PostgreSQL is running and create the application database:

```sql
CREATE DATABASE olgax_hr;
CREATE USER olgax_user WITH ENCRYPTED PASSWORD '<set-a-strong-password>';
GRANT ALL PRIVILEGES ON DATABASE olgax_hr TO olgax_user;
```

---

### 2. Backend Setup (`hr-system`)

Navigate to the `hr-system` directory:

```bash
cd hr-system
```

#### Run the Application:

- **Linux / macOS**:
  ```bash
  SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/olgax_hr \
  SPRING_DATASOURCE_USERNAME=olgax_user \
  SPRING_DATASOURCE_PASSWORD='<your-database-password>' \
  ./gradlew bootRun
  ```

- **Windows (PowerShell)**:
  ```powershell
  $env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/olgax_hr"
  $env:SPRING_DATASOURCE_USERNAME="olgax_user"
  $env:SPRING_DATASOURCE_PASSWORD="REPLACE_WITH_YOUR_DATABASE_PASSWORD"
  .\gradlew.bat bootRun
  ```

The backend server will start at `http://localhost:8080`.

---

### 3. Frontend Setup (`hr-frontend`)

Navigate to the `hr-frontend` directory in a new terminal:

```bash
cd hr-frontend
```

#### Install dependencies:

```bash
npm install
```

#### Run the development server:

```bash
npm run dev
```

Open [http://localhost:3000](http://localhost:3000) in your browser. The frontend will communicate with the backend at `http://localhost:8080`.

---

## ⚙️ Configuration & Environment Variables

The project uses standard environment variables. You can configure them in `.env` (for Docker Compose) or pass them directly in your shell:

| Variable | Description | Default Value |
| :--- | :--- | :--- |
| `POSTGRES_DB` | PostgreSQL database name | `olgax_hr` |
| `POSTGRES_USER` | PostgreSQL superuser / application user | `olgax_user` |
| `POSTGRES_PASSWORD` | PostgreSQL user password | Required; no default |
| `POSTGRES_PORT` | Host exposed port for PostgreSQL | `5433` |
| `BACKEND_PORT` | Host exposed port for Spring Boot API | `8080` |
| `FRONTEND_PORT` | Host exposed port for Next.js Web UI | `3000` |
| `BACKEND_BIND_ADDRESS` | Host address for the API port binding | `127.0.0.1` |
| `FRONTEND_BIND_ADDRESS` | Host address for the frontend port binding | `0.0.0.0` |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | Hibernate schema mode | `update` |
| `SPRING_JPA_SHOW_SQL` | Log SQL statements | `false` |
| `HR_ORGANIZATION_NAME` | Payslip organization heading | `OLGAX HR` |
| `HR_ORGANIZATION_LOGO` | Optional Spring resource location for a logo | Empty |

In Docker, the browser calls the same-origin `/api/v1` path and Next.js rewrites it to `http://backend:8080` on the Compose network. Do not set browser API requests to the Docker-only hostname `backend`.

---

## 📡 REST API Reference

All backend endpoints are prefixed with `/api/v1`.

### Employee Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/employees` | Retrieve all employees |
| `POST` | `/api/v1/employees` | Register a new employee |
| `GET` | `/api/v1/employees/{id}` | Get employee profile by ID |
| `PUT` | `/api/v1/employees/{id}` | Update employee details |
| `DELETE` | `/api/v1/employees/{id}` | Delete employee record |

#### Example: Register Employee (`POST /api/v1/employees`)

```json
{
  "firstName": "Jane",
  "lastName": "Doe",
  "email": "jane.doe@olgax.com"
}
```

---

### Departments & Positions

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/departments` | List all departments |
| `POST` | `/api/v1/departments` | Create a new department |
| `GET` | `/api/v1/positions` | List all positions |
| `POST` | `/api/v1/positions` | Create a new position |

---

### Salary Structures & Deductions

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/salary-structures` | List all structures (supports `?activeOnly=true`) |
| `POST` | `/api/v1/salary-structures` | Create a salary structure for an employee |
| `GET` | `/api/v1/salary-structures/{id}` | Get salary structure by ID |
| `GET` | `/api/v1/salary-structures/employee/{empId}`| Get active structure for an employee |
| `PUT` | `/api/v1/salary-structures/{id}` | Update salary structure details |
| `DELETE` | `/api/v1/salary-structures/{id}` | Delete a salary structure |
| `POST` | `/api/v1/salary-structures/{id}/deductions` | Add deduction rule (fixed or %) |
| `GET` | `/api/v1/salary-structures/{id}/deductions` | List deduction rules |
| `PUT` | `/api/v1/salary-structures/{id}/deductions/{dedId}` | Update a deduction rule |
| `DELETE` | `/api/v1/salary-structures/{id}/deductions/{dedId}` | Remove deduction rule |

#### Example: Create Salary Structure (`POST /api/v1/salary-structures`)

```json
{
  "employeeId": 1,
  "basicSalary": 5000.00,
  "housingAllowance": 500.00,
  "transportAllowance": 100.00,
  "otherAllowances": 250.00,
  "currency": "LKR",
  "effectiveDate": "2026-01-01",
  "active": true,
  "deductions": [
    { "name": "Health Insurance", "type": "FIXED", "amount": 75.00 },
    { "name": "Income Tax", "type": "PERCENTAGE", "percentage": 5.00 }
  ]
}
```

For v0.1, percentages are calculated against basic salary. Tax is not legally calculated: configure it as a deduction (use a deduction name containing `tax` to classify it as tax in the payslip). Gross pay is basic salary plus all allowances; net pay subtracts all configured deductions, including tax. No implicit tax is applied.

#### Unpaid Leave (Pending Dependency)

The Leave & Attendance module is being developed separately. This repository contains no Leave entities or API, so Payroll does not create a duplicate leave model or call an assumed endpoint. The provider interface accepts approved unpaid leave periods normalized by a future adapter, including a stable source reference for duplicate detection. No provider or deduction-policy implementation is registered today.

Unpaid-leave deductions are **not currently applied**. The payroll calculation supports an explicitly supplied deduction amount, but it does not calculate one; the UI and payslip mark the amount as pending until both the Leave API contract and HR-approved policy are available. The integration boundary throws explicit errors for missing providers, unavailable services, timeouts, invalid responses, and unconfigured policy rather than silently treating them as zero. Existing payroll runs remain available and visibly mark the deduction as pending.

Required from the Leave module team: API specification and service URL, authentication scheme (credentials provided through environment configuration), approved/unpaid status and type identifiers, stable leave record reference, employee ID mapping, leave-period and quantity/unit fields, pagination/filtering, and failure/timeout behavior. Required from the HR policy owner: salary basis, divisor, period-overlap and partial-day rules, and rounding policy. The existing unique payroll-period constraint prevents a second payroll run for the same period; cross-period leave deduplication requires the confirmed leave reference and overlap policy before it can be safely implemented.

---

### Payroll Runs & Payslips

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/v1/payroll-runs` | Trigger a new payroll run for a pay period |
| `GET` | `/api/v1/payroll-runs` | Get all payroll runs history |
| `GET` | `/api/v1/payroll-runs/{id}` | Get summary of a specific payroll run |
| `PATCH` | `/api/v1/payroll-runs/{id}/status` | Move a run from `DRAFT` to `APPROVED`, then `PAID` |
| `GET` | `/api/v1/payroll-runs/{id}/payslips` | List all generated payslips for a payroll run |
| `GET` | `/api/v1/payroll-runs/payslips/{payslipId}` | Get details of a specific payslip |
| `GET` | `/api/v1/payroll-runs/payslips/{payslipId}/pdf` | Download a generated payslip as a PDF |
| `GET` | `/api/v1/payroll-runs/employees/{empId}/payslips` | Get all payslips issued to an employee |

#### Example: Trigger Payroll Run (`POST /api/v1/payroll-runs`)

```json
{
  "period": "2026-10",
  "startDate": "2026-10-01",
  "endDate": "2026-10-31",
  "paymentDate": "2026-11-01"
}
```

Payroll runs and payslips are persisted in PostgreSQL. Only one payroll run can be created for each `YYYY-MM` period, and each payslip is unique per run and employee. To approve a draft, send `{"status":"APPROVED"}` to the status endpoint; to pay it, send `{"status":"PAID"}`. Other transitions are rejected.

The payslip PDF endpoint renders the persisted payslip, employee, and payroll-run fields and returns `application/pdf`; an unknown payslip ID returns `404`. The organization name defaults to `OLGAX HR` and can be set with `HR_ORGANIZATION_NAME`. No logo asset is present in this repository; an optional Spring resource location (for example `classpath:/brand/logo.png` or `file:/path/to/logo.png`) can be configured with `HR_ORGANIZATION_LOGO`.

### Contractor Payments

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/contractor-payments` | List contractor payments |
| `POST` | `/api/v1/contractor-payments` | Create a contractor payment |
| `GET` | `/api/v1/contractor-payments/{id}` | Get a contractor payment |
| `PUT` | `/api/v1/contractor-payments/{id}` | Update a contractor payment |
| `DELETE` | `/api/v1/contractor-payments/{id}` | Delete a contractor payment |
| `POST` | `/api/v1/contractor-payments/{id}/synchronize` | Run one invoice synchronization attempt |

Contractor payment requests accept `contractorName`, optional `contractorReference`, non-negative `amount`, `paymentDate`, optional `currency`, `description`, and `invoiceReference`. `paymentStatus` supports `PENDING`, `PAID`, and `FAILED` and is maintained separately from invoice synchronization. The response includes `externalInvoiceReference`, `createdAt`, `lastSynchronizedAt`, `lastSyncError`, `invoiceSyncMode`, and `invoiceSyncStatus`.

No Olgax Invoice API specification, URL, authentication method, or sandbox credentials are present in this project. The default `sandbox` adapter is deliberately local-only: calling the synchronization endpoint records `SIMULATED`, does not create an external invoice, does not change payment status, and never contacts Olgax Invoice. The API returns no external invoice reference for this simulation. A synchronization attempt is only run once per payment; failed attempts are retained rather than automatically retried, avoiding accidental duplicate submissions when an external outcome is uncertain. After an attempt, payment records cannot be edited or deleted. To enable a real integration, replace/add an `OlgaxInvoiceAdapter` implementation after obtaining the official API contract and configure its verified timeout, authentication, request/response mappings, and idempotency behavior. `SYNCED` must only be returned after the provider confirms success. Contractors are not modeled as employees, so these records do not introduce an employee foreign key.

---

## 🧪 Running Automated Tests

### Backend Unit & Integration Tests

The backend test suite verifies service layers, entity validations, and precision payroll calculations using Mockito and an in-memory H2 database:

```bash
cd hr-system

# Linux / macOS
./gradlew test

# Windows (PowerShell)
.\gradlew.bat test
```

Test reports are generated at `hr-system/build/reports/tests/test/index.html`.

### Frontend Code Quality

Check code styling and Next.js linting:

```bash
cd hr-frontend
npm run lint
```

---

## ❓ Troubleshooting & FAQs

### 1. `docker compose` fails with database connection refused
- Ensure the host port `5433` is available for PostgreSQL (the container listens on `5432` internally).
- Check container logs with `docker compose logs -f postgres`.
- The backend container uses `depends_on` with `service_healthy` to wait for PostgreSQL before starting up.

### 2. Gradle permission denied on Unix/macOS (`./gradlew: Permission denied`)
Make the Gradle wrapper executable:
```bash
chmod +x hr-system/gradlew
```

### 3. CORS errors when testing frontend against backend locally
The backend controllers are pre-configured with `@CrossOrigin(origins = "*")`. Ensure the backend is reachable at `http://localhost:8080`.

---

## 📄 License

This project is licensed under the [MIT License](LICENSE) (or proprietary to OLGAX as specified by repository owners).
