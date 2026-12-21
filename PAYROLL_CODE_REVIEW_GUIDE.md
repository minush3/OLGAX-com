# OLGAX HR Payroll — Code-Review Learning Guide

This guide follows each feature through the UI, API/service layer, persistence, and tests. The main review habit is to verify each claim at all four boundaries; a screen or interface alone does not prove that the underlying feature is integrated.

## 1. Payroll calculation and salary setup

### What it does

Salary structures hold an employee’s basic salary, allowances, currency, effective date, active flag, and fixed/percentage deductions. A payroll run calculates gross pay, configured deductions, tax-classified deductions, and net pay.

### Why it is needed

Payroll needs a reusable source of employee compensation and a deterministic calculation before a run can be approved.

### How it works

`PayrollService.triggerPayrollRun` selects active employees and an active salary structure. `PayrollCalculationService.calculateForSalaryStructure` adds basic salary and allowances, evaluates fixed values or percentages of basic salary, classifies a deduction as tax when its name contains `tax`, and computes:

```text
gross = basic salary + allowances
total deductions = tax + other deductions + any explicitly supplied leave deduction
net = gross - total deductions
```

Amounts are rounded to two decimal places using `HALF_UP`. The engine does not calculate statutory tax. It also does not currently select salary structures by `effectiveDate`; see the open finding in the quality report.

### Frontend → backend → database

- The salary-component form in [`PayrollDashboard`](./hr-frontend/components/payroll/PayrollDashboard.tsx) validates inputs and submits to `/api/v1/salary-structures`.
- `SalaryStructureController` delegates to `SalaryStructureService`, which validates and maps salary/deduction DTOs to entities.
- `SalaryStructure` has a required employee foreign key; `Deduction` rows reference the salary structure.
- The run dialog posts selected dates/period to `/api/v1/payroll-runs`; the backend reloads salary structures and calculates from persisted values. The client’s live preview is only an estimate.

### What to review

Check percentage base, rounding, date eligibility, currency consistency, zero/negative net policy, and whether every UI preview matches backend rules. Confirm that edits to future-dated salary structures cannot affect an earlier period.

## 2. Payroll run lifecycle and payslip persistence

### What it does

A run saves the calculated snapshot for a payroll period, exposes it for review, then allows approval and payment marking.

### Why it is needed

Persisting each calculated payslip makes historical payroll inspectable even if a salary structure later changes.

### How it works

`PayrollRunController` exposes run creation and status updates. `PayrollService` rejects a pre-existing period, chooses eligible employees, creates payslips, totals the run, and saves the aggregate. The database uniquely constrains the run period and each `(payroll_run_id, employee_id)` payslip pair. The valid status transitions are `DRAFT → APPROVED → PAID`; marking paid updates payslip statuses and fills a missing payment date.

### Frontend → backend → database

- The run form in `PayrollDashboard` posts to `/payroll-runs`.
- The history and current-cycle sections retrieve saved run and payslip DTOs.
- Approve/paid buttons call `PATCH /payroll-runs/{id}/status`.
- `PayrollRun` owns the one-to-many payslip relation with cascade; each `Payslip` also references its employee.

### What to review

Test duplicate periods, invalid transitions, empty eligible populations, missing salary structures, concurrent run creation, persisted totals, and consistency between run and payslip statuses. The lifecycle marks payment status; it does not transfer money.

## 3. Payslip detail and PDF

### What it does

The detail view displays a saved payslip. The download endpoint generates a PDF from that persisted payslip, including identity, period, earnings, deductions, gross/net, payment date, status, and optional organization branding.

### Why it is needed

Employees and payroll operators need a durable, downloadable statement rather than a client-generated document based on editable form values.

### How it works

`PayrollRunController.downloadPayslipPdf` calls `PayslipPdfService.generate`. The service loads the payslip by ID inside a read-only transaction, reads employee/run data, draws the PDF using PDFBox, and returns bytes. Missing records become 404s; the endpoint sets `application/pdf` and an attachment filename.

### Frontend → backend → database

- `openPayslip` loads `/payroll-runs/payslips/{id}`.
- `downloadPayslip` calls `apiDownload`, validates the content type and non-empty blob, then triggers the browser download.
- The PDF generator reads `Payslip`, `Employee`, and `PayrollRun` records; it does not use hard-coded sample amounts.
- `PayslipPdfIntegrationTest` verifies PDF text and 404; `PayrollWorkflowIntegrationTest` verifies the end-to-end paid payslip download.

### What to review

Check file response headers, missing-record behavior, branding failures, currency/rounding, long content/layout, and authorization. The current API has no employee-level authorization for individual PDF IDs.

## 4. Olgax Invoice contractor-payment adapter

### What it does

The module records contractor payment data and exposes an integration boundary for synchronizing invoice information.

### Why it is needed

Keeping domain data and provider-specific mapping behind an adapter allows a real API client to be added when an official contract exists.

### How it works

`ContractorPaymentService.synchronize` locks and loads a record, sets synchronization metadata, maps it to `OlgaxInvoiceRequest`, and invokes `OlgaxInvoiceClient`. The sandbox adapter returns `SIMULATED` with no external reference and performs no network call. The same record is not synchronized again after success or failure.

### Frontend → backend → database

- The contractor form posts to `/contractor-payments`; detail and list views read the same API.
- “Simulate sync” posts to `/contractor-payments/{id}/synchronize`.
- The contractor row stores contractor/invoice reference strings, status, unique synchronization key, and last-sync metadata. There is no contractor foreign-key entity.

### What to review

Never infer provider success from a local simulation. Before a real adapter is enabled, verify API URL, auth, timeouts, response validation, external reference mapping, idempotency across duplicate create requests, retry/reconciliation behavior, and whether status changes require provider confirmation.

## 5. Approved unpaid-leave deduction boundary

### What it does

It defines interfaces for fetching approved unpaid-leave periods and for applying an HR-approved calculation policy without creating duplicate Leave entities or assuming a daily-rate formula.

### Why it is needed

Payroll must depend on the Leave module’s actual contract and an explicitly approved policy; inventing either could create incorrect deductions.

### How it works

`UnpaidLeaveDeductionService.calculate` requires an `ApprovedUnpaidLeaveProvider` and `UnpaidLeaveDeductionPolicy`, validates stable references and duplicate records, and returns the policy amount/source references. Neither implementation is currently registered. `PayrollService` therefore invokes the normal salary calculation without a leave amount; the payslip/UI mark leave as pending.

### Frontend → backend → database

- The dashboard and payslip detail disclose the missing provider/policy; they do not call a Leave endpoint.
- Payroll DTO/entity fields expose pending/applied status and an optional amount.
- Source leave references are not currently persisted, and cross-period overlap deduplication is not implemented.

### What to review

Confirm approved/unpaid identifiers, employee mapping, date overlap and partial-day rules, quantity units, pagination, timeouts, policy divisor, rounding, and source-reference persistence. Test API-unavailable behavior and ensure payroll cannot be finalized silently when the deduction must be present.

## 6. Docker service communication

### What it does

Compose runs the UI, API, and database as a local deployment stack.

### Why it is needed

Container DNS, health dependencies, secret configuration, and a persistent database volume must work together for repeatable deployment.

### How it works

`docker-compose.yml` puts services on a bridge network. The backend uses `postgres:5432`; the Next.js rewrite sends same-origin browser `/api/v1` calls to `http://backend:8080`. PostgreSQL host access is loopback-only on port 5433 by default; the named volume is `olgax_postgres_data`.

### What to review

Use `.env.example` only as a template, never log secrets, check `docker compose config`, inspect all health states, verify frontend proxy routes, and distinguish `docker compose down` (preserves the volume) from `down -v` (deletes it). On a VPS, place the public frontend behind a TLS reverse proxy and keep the database/API host bindings private.

## 7. A practical review sequence

1. Start with controller routes and DTO validation; record exactly what a caller can request.
2. Trace the service call to the calculation and entity mapping.
3. Inspect entity relations, unique constraints, nullability, and transaction boundaries.
4. Trace the React API call and verify that displayed states are server-backed.
5. Read tests for both expected behavior and gaps; prefer persisted integration tests for workflows.
6. Run validation commands:

   ```powershell
   Set-Location .\hr-system
   .\gradlew.bat test --no-daemon
   Set-Location ..\hr-frontend
   npm run build
   npx tsc --noEmit
   npx eslint components/payroll/PayrollDashboard.tsx components/payroll/payroll-api.ts
   Set-Location ..
   docker compose config --quiet
   ```

7. Separate verified features from adapter stubs, pending policy, internal status changes, and actual external confirmations.
8. Treat authorization, duplicate submissions, currency consistency, effective dates, and failure recovery as first-class review questions for payroll and payments.
