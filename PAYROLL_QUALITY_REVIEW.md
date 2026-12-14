# OLGAX HR Individual Contribution — Final Quality Review

**Review date:** 2026-12-14
**Scope:** Payroll processing, Olgax Invoice contractor payments, payslip PDFs, unpaid-leave integration readiness, frontend payroll, REST APIs, persistence, and Docker deployment.

## Executive summary

Payroll runs and payslips are persisted, their calculation and lifecycle are covered by tests, PDFs are generated from saved records, and the local Docker stack runs with a persistent PostgreSQL volume. The external invoice workflow is sandbox-only. Unpaid-leave deductions are deliberately pending because the Leave API contract and approved policy are not available.

The implementation is **not production-ready for real payroll or payments** until access controls are added, the leave dependency and policy are resolved, and the outstanding calculation/data-integrity findings below are addressed.

## A. Completed features

- Payroll run creation for selected or all active employees with active salary structures. The backend calculates amounts, generates a payslip per eligible employee, aggregates run totals, and saves the run and its payslips.
- Fixed and percentage deductions are applied; percentage deductions use basic salary. A configured deduction whose name contains `tax` is classified as tax. No implicit or jurisdiction-specific tax formula is used.
- Payroll status progression is `DRAFT → APPROVED → PAID`. Payslip statuses follow the run; a payment date is retained or set when a run is marked paid.
- Payslip details and PDF are read from persisted records. The PDF endpoint sets `application/pdf`; organization name and an optional logo are configurable.
- Contractor payment records include contractor/invoice references, amount, status, synchronization metadata, and errors. The sandbox returns `SIMULATED`, makes no external call, and does not claim that a real payment or invoice was sent.
- Docker Compose configures the frontend, backend, and PostgreSQL on a bridge network, with health checks, dependency conditions, environment-driven settings, and the existing persistent database volume.

## B. Partially completed features

- **Olgax Invoice:** The adapter boundary, mapping DTOs, synchronization status, idempotency key per record, and local sandbox are implemented. The actual provider integration is not: there is no verified API specification, URL, authentication method, or sandbox credential. A simulated response has no external invoice reference.
- **Unpaid leave:** Provider and policy interfaces, validation/error categories, pending status, and UI disclosure exist. No Leave API provider or approved deduction policy is registered. Payroll currently applies no unpaid-leave amount, and the leave service is not called from payroll run creation.
- **Duplicate prevention for contractor sync:** Repeating synchronization for the same payment record does not submit again. Separate duplicate `POST /contractor-payments` requests still create separate records and keys; that is not sufficient idempotency for a future real provider.
- **Frontend payroll:** Run creation, salary components, history, payslip detail/download, contractor tracking, and pending-leave messaging are implemented. Payroll totals are presented as LKR, so multi-currency payroll is not safely represented.

## C. Missing features and unresolved review findings

1. **Access control and payslip authorization — production blocker.** The controllers expose payroll and employee data without authentication/authorization, and controller CORS declarations allow all origins. A client able to reach the API can request payroll data and PDFs by ID. Add authenticated role/employee-level authorization before exposing this service.
2. **Leave policy and provider — blocking for complete deductions.** The Leave module contract, approved/unpaid identifiers, employee mapping, stable source references, and HR calculation/rounding/overlap policy are outstanding. Payroll can still be approved and paid while the deduction status is `PENDING`; the UI warns that the deduction is excluded. Do not treat this as a completed deduction integration.
3. **Salary effective date is not used in payroll selection.** Payroll selects `findByEmployeeIdAndActiveTrue` without comparing `effectiveDate` to the payroll period. A future-dated structure marked active could therefore be used too early. The treatment of a structure effective partway through a pay period also needs a confirmed proration rule.
4. **Mixed currencies can produce invalid run totals.** Salary structures permit currencies, but `PayrollService` sums numeric amounts across employees without grouping or rejecting different currencies. The frontend formats run totals as LKR. Either constrain a run to one currency or persist/display per-currency totals.
5. **Real invoice idempotency is incomplete.** Per-record repeat synchronization is guarded, but duplicate create requests can produce distinct records and distinct provider keys. Define a client idempotency key or a business-unique invoice identity before enabling real submissions.
6. **Failed invoice syncs have no retry/reconciliation path.** A failed attempt is retained and subsequent synchronization calls return the existing failure. This avoids an unsafe blind retry after an ambiguous timeout, but operators need an explicit, audited reconciliation/retry process once the real API contract is available.
7. **Payroll dates are only ordered, not cross-checked against `period`.** The API validates `startDate <= endDate` and the `YYYY-MM` shape, but does not ensure the dates correspond to that month. Decide whether non-calendar or partial periods are valid, then enforce that policy.
8. **Payment status is internal bookkeeping.** Contractor payment status can be selected in the form and does not represent confirmation from a bank or Olgax Invoice. The UI correctly separates it from invoice synchronization, but it is not a payment execution workflow.
9. **Schema migrations are not versioned.** Docker currently retains Hibernate `update`; introduce tested migrations before relying on controlled production schema changes.

## D. Bugs found and fixed in this review

- **Active salary structure transfer:** When an active salary structure was moved to a different employee, the service only deactivated the destination employee’s existing active structure if the moved structure had previously been inactive. That could leave two active structures and break repository lookups expecting one. The update now deactivates any other active destination structure when the requested structure is active. `SalaryStructureServiceTest` covers the regression.
- Removed a duplicate `NotNull` import from `PayrollRunRequestDto`.
- Added `PayrollWorkflowIntegrationTest`, which exercises a persisted employee and salary structure through payroll creation, duplicate-period rejection, approval, paid status, payslip persistence, and PDF download against the H2 test database.

The unresolved findings in section C were not “fixed” by guessing missing business policy or adding an unrequested authentication model.

## E. Database entities and relationships

| Entity | Relationship and persisted role |
| --- | --- |
| `Employee` | Employee master row; optionally many-to-one to `Department` and `Position`. |
| `SalaryStructure` | Many-to-one to `Employee`; stores basic salary, allowances, currency, effective date, and active flag. |
| `Deduction` | Many-to-one to `SalaryStructure`; fixed or percentage rule. Salary structure cascades its deductions. |
| `PayrollRun` | Stores period, dates, status, totals, and processed timestamp. One-to-many to payslips with cascade and orphan removal. `period` has a unique constraint. |
| `Payslip` | Required many-to-one to `PayrollRun` and `Employee`; stores the calculated snapshot and leave-deduction amount/status. `(payroll_run_id, employee_id)` is unique. |
| `ContractorPayment` | Standalone record; contractor and invoice references are strings, not foreign keys to contractor/invoice entities. Synchronization key is unique. |

No Leave entity or leave-source reference is stored. The payslip currently stores only the unpaid-leave amount/status fields, which are pending/empty unless a future integration supplies a confirmed amount.

## F. REST API endpoints

All listed APIs are prefixed with `/api/v1`.

### Payroll and payslips

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/payroll-runs` | Create and persist a draft run and payslips. |
| `GET` | `/payroll-runs` | List runs. |
| `GET` | `/payroll-runs/{id}` | Get a run and its payslips. |
| `PATCH` | `/payroll-runs/{id}/status` | Approve or mark paid subject to lifecycle checks. |
| `GET` | `/payroll-runs/{id}/payslips` | List saved payslips for a run. |
| `GET` | `/payroll-runs/payslips/{payslipId}` | Get one saved payslip. |
| `GET` | `/payroll-runs/payslips/{payslipId}/pdf` | Download a generated PDF. |
| `GET` | `/payroll-runs/employees/{employeeId}/payslips` | List an employee’s payslips. |

### Salary structures and deductions

| Method | Path |
| --- | --- |
| `GET`, `POST` | `/salary-structures` |
| `GET`, `PUT`, `DELETE` | `/salary-structures/{id}` |
| `GET` | `/salary-structures/employee/{employeeId}` |
| `POST`, `GET` | `/salary-structures/{id}/deductions` |
| `PUT`, `DELETE` | `/salary-structures/{id}/deductions/{deductionId}` |

### Contractor payments

| Method | Path |
| --- | --- |
| `GET`, `POST` | `/contractor-payments` |
| `GET`, `PUT`, `DELETE` | `/contractor-payments/{id}` |
| `POST` | `/contractor-payments/{id}/synchronize` |

There is no Leave API endpoint in this repository. No endpoint performs a real Olgax Invoice or bank payment operation.

## G. Important Java classes and methods

- [`PayrollRunController`](./hr-system/src/main/java/com/olgax/hr/controller/PayrollRunController.java): payroll, status, payslip, and PDF endpoints.
- [`PayrollService`](./hr-system/src/main/java/com/olgax/hr/service/PayrollService.java): `triggerPayrollRun`, `updatePayrollRunStatus`, and payslip/run response mapping.
- [`PayrollCalculationService`](./hr-system/src/main/java/com/olgax/hr/service/PayrollCalculationService.java): `calculateForSalaryStructure` and `calculateNetPay`; rounding is two decimals, `HALF_UP`.
- [`SalaryStructureService`](./hr-system/src/main/java/com/olgax/hr/service/SalaryStructureService.java): salary-structure/deduction CRUD and active-structure transfer handling.
- [`PayslipPdfService`](./hr-system/src/main/java/com/olgax/hr/service/PayslipPdfService.java): `generate` reads a saved payslip and creates the PDF with PDFBox.
- [`ContractorPaymentService`](./hr-system/src/main/java/com/olgax/hr/service/ContractorPaymentService.java): record CRUD and one-time synchronization lifecycle.
- [`OlgaxInvoiceClient`](./hr-system/src/main/java/com/olgax/hr/integration/olgax/OlgaxInvoiceClient.java) and [`SandboxOlgaxInvoiceAdapter`](./hr-system/src/main/java/com/olgax/hr/integration/olgax/SandboxOlgaxInvoiceAdapter.java): adapter boundary and local simulation.
- [`UnpaidLeaveDeductionService`](./hr-system/src/main/java/com/olgax/hr/integration/leave/UnpaidLeaveDeductionService.java): validates normalized provider records and invokes an injected policy; no provider/policy implementation is registered.

## H. Important React components

- [`PayrollDashboard`](./hr-frontend/components/payroll/PayrollDashboard.tsx): one dashboard with run, salary-component, history, tax-configuration, and contractor-payment sections; includes payslip and payment dialogs.
- [`payroll-api.ts`](./hr-frontend/components/payroll/payroll-api.ts): TypeScript API models, JSON/error handling, and PDF response validation.
- [`app/payroll/page.tsx`](./hr-frontend/app/payroll/page.tsx): route wrapper for the payroll dashboard.

In Docker, browser requests use same-origin `/api/v1`. Next.js rewrites those requests to `http://backend:8080` over the Compose network. The browser does not resolve the Compose-only `backend` hostname.

## I. Docker architecture

- PostgreSQL 16 runs as `postgres` with named volume `olgax_postgres_data`; it is published on host loopback port `5433` by default (container port `5432`).
- Spring Boot runs on Java 21 as a non-root user and connects to `postgres:5432`. Its host API port is loopback-bound by default at `8080`.
- Next.js 16 runs in standalone mode on Node 22 as a non-root user; host port `3000` is exposed by default.
- A Compose bridge network provides service DNS. PostgreSQL, backend, and frontend health checks gate startup order.
- Credentials/configuration come from environment values; `.env.example` contains a password placeholder. `docker compose down` preserves the named volume; `down -v` deletes it.

## J. Test results

| Check | Result |
| --- | --- |
| Backend `.\gradlew.bat test --no-daemon` | **Passed:** 28 tests across 12 test suites, 0 failures/errors. Includes unit and Spring Boot/H2 integration tests. |
| Database-backed payroll workflow | **Passed:** new H2/MockMvc test covers create → persist → duplicate rejection → approve → paid → PDF. This is H2, not a write test against the persistent PostgreSQL volume. |
| Payslip PDF endpoint integration | **Passed:** PDF content type, attachment header, persisted data extraction, and missing-payslip 404 are covered. |
| Frontend `npm run build` | **Passed.** |
| Frontend `npx tsc --noEmit` | **Passed.** |
| Full frontend `npm run lint` | **Failed on two existing errors** in unmodified `app/page.tsx:49` and `app/departments/page.tsx:41` (`react-hooks/set-state-in-effect`). |
| Targeted payroll ESLint | **Passed** for `PayrollDashboard.tsx` and `payroll-api.ts`. |
| `docker compose config --quiet` | **Passed.** Resolved config retains `olgax_postgres_data`. |
| Docker build/start and runtime smoke checks | **Passed:** frontend/backend/PostgreSQL healthy; frontend and proxied payroll API returned HTTP 200; database reported ready. |

The full lint failures are outside the payroll contribution and were not changed during this review.
