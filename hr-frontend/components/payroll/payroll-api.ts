export type PayrollStatus = "DRAFT" | "APPROVED" | "PAID" | "COMPLETED" | "CANCELLED";
export type DeductionType = "FIXED" | "PERCENTAGE";
export type ContractorPaymentStatus = "PENDING" | "PAID" | "FAILED";
export type InvoiceSyncStatus = "NOT_SYNCED" | "SYNCING" | "SYNCED" | "SIMULATED" | "FAILED";
export type UnpaidLeaveDeductionStatus = "PENDING" | "APPLIED";

export interface Employee {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  active: boolean;
  department?: { name: string } | null;
  position?: { title: string } | null;
}

export interface Deduction {
  id?: number;
  name: string;
  type: DeductionType;
  amount: number;
  percentage?: number | null;
  tax?: boolean;
  description?: string | null;
}

export interface SalaryStructure {
  id: number;
  employeeId: number;
  employeeName: string;
  employeeEmail: string;
  basicSalary: number;
  housingAllowance: number;
  transportAllowance: number;
  otherAllowances: number;
  totalAllowances: number;
  grossSalary: number;
  currency: string;
  effectiveDate: string;
  active: boolean;
  deductions: Deduction[];
}

export interface Payslip {
  id: number;
  payrollRunId: number;
  period: string;
  employeeId: number;
  employeeName: string;
  employeeEmail: string;
  departmentName?: string | null;
  positionTitle?: string | null;
  basicSalary: number;
  housingAllowance: number;
  transportAllowance: number;
  otherAllowances: number;
  totalAllowances: number;
  grossPay: number;
  taxAmount: number;
  deductionsAmount: number;
  unpaidLeaveDeductionAmount?: number | null;
  unpaidLeaveDeductionStatus?: UnpaidLeaveDeductionStatus | null;
  totalDeductions: number;
  netPay: number;
  currency: string;
  generatedAt: string;
  status: string;
}

export interface PayrollRun {
  id: number;
  period: string;
  startDate: string;
  endDate: string;
  paymentDate?: string | null;
  status: PayrollStatus;
  totalBasicSalary: number;
  totalAllowances: number;
  totalGrossPay: number;
  totalTax: number;
  totalDeductions: number;
  totalNetPay: number;
  totalEmployees: number;
  processedAt: string;
  notes?: string | null;
  payslips?: Payslip[] | null;
}

export interface ContractorPayment {
  id: number;
  contractorName: string;
  amount: number;
  paymentDate: string;
  currency: string;
  description?: string | null;
  invoiceReference?: string | null;
  contractorReference?: string | null;
  externalInvoiceReference?: string | null;
  createdAt?: string | null;
  lastSynchronizedAt?: string | null;
  lastSyncError?: string | null;
  invoiceSyncMode?: string | null;
  paymentStatus?: ContractorPaymentStatus | null;
  invoiceSyncStatus?: InvoiceSyncStatus | null;
}

const configuredApiUrl = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
const normalizedApiUrl = configuredApiUrl.replace(/\/+$/, "");
export const API_BASE = normalizedApiUrl.endsWith("/api/v1")
  ? normalizedApiUrl
  : `${normalizedApiUrl}/api/v1`;

interface ApiErrorBody {
  message?: string;
  validationErrors?: Record<string, string>;
}

async function readJsonResponse<T>(response: Response): Promise<T> {
  const text = await response.text();
  if (!text) {
    if (response.ok || response.status === 204) return undefined as T;
    throw new Error(`Request failed with status ${response.status}`);
  }

  let body: unknown;
  try {
    body = JSON.parse(text);
  } catch {
    if (!response.ok) throw new Error(`Request failed with status ${response.status}`);
    throw new Error("The backend returned an invalid response.");
  }

  if (!response.ok) {
    const error = body as ApiErrorBody;
    const fieldErrors = error.validationErrors
      ? Object.values(error.validationErrors).join(" ")
      : "";
    throw new Error(fieldErrors || error.message || `Request failed with status ${response.status}`);
  }

  return body as T;
}

export async function apiRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers);
  if (init?.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, { ...init, headers });
  } catch {
    throw new Error("Could not reach the HR backend. Check the API URL and server status.");
  }
  return readJsonResponse<T>(response);
}

export async function apiDownload(path: string): Promise<Blob> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`);
  } catch {
    throw new Error("Could not reach the HR backend. Check the API URL and server status.");
  }
  if (!response.ok) {
    await readJsonResponse<unknown>(response);
    throw new Error(`Download failed with status ${response.status}`);
  }
  if (!response.headers.get("Content-Type")?.toLowerCase().includes("application/pdf")) {
    throw new Error("The backend did not return a PDF payslip.");
  }
  const blob = await response.blob();
  if (blob.size === 0) {
    throw new Error("The backend returned an empty PDF payslip.");
  }
  return blob;
}
