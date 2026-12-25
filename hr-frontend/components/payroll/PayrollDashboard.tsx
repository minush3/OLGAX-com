"use client";

import { FormEvent, ReactNode, useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  ArrowRight,
  BadgeDollarSign,
  Banknote,
  BriefcaseBusiness,
  CalendarDays,
  Check,
  CheckCircle2,
  ChevronRight,
  CircleDollarSign,
  Download,
  FileClock,
  FileText,
  Info,
  LoaderCircle,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  ShieldCheck,
  Trash2,
  Wallet,
  X,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import {
  apiDownload,
  apiRequest,
  ContractorPayment,
  ContractorPaymentStatus,
  DeductionType,
  Employee,
  PayrollRun,
  PayrollStatus,
  Payslip,
  SalaryStructure,
} from "@/components/payroll/payroll-api";

type TabId = "run" | "components" | "history" | "tax" | "contractors";
type Notice = { tone: "success" | "error" | "info"; message: string };
type DeductionForm = {
  name: string;
  type: DeductionType;
  amount: string;
  percentage: string;
  tax: boolean;
  description: string;
};
type SalaryForm = {
  employeeId: string;
  basicSalary: string;
  housingAllowance: string;
  transportAllowance: string;
  otherAllowances: string;
  currency: string;
  effectiveDate: string;
  active: boolean;
  deductions: DeductionForm[];
};
type ContractorForm = {
  contractorName: string;
  contractorReference: string;
  amount: string;
  paymentDate: string;
  currency: string;
  description: string;
  invoiceReference: string;
  paymentStatus: ContractorPaymentStatus;
};

const EMPTY_PAYSLIPS: Payslip[] = [];
const DEFAULT_CURRENCY = "LKR";

const TABS: { id: TabId; label: string; icon: typeof Wallet }[] = [
  { id: "run", label: "Run Monthly Payroll", icon: Wallet },
  { id: "components", label: "Salary Components", icon: BriefcaseBusiness },
  { id: "history", label: "Payroll History", icon: FileClock },
  { id: "tax", label: "Tax Rate Settings", icon: BadgeDollarSign },
  { id: "contractors", label: "Contractor Payments", icon: Banknote },
];

const INPUT_CLASS =
  "h-10 rounded-xl border-slate-200 bg-white text-sm shadow-none focus-visible:border-indigo-400 focus-visible:ring-indigo-100";

function localDate(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function periodFor(date: Date): string {
  return localDate(date).slice(0, 7);
}

function periodDates(period: string) {
  const [year, month] = period.split("-").map(Number);
  return {
    startDate: `${period}-01`,
    endDate: localDate(new Date(year, month, 0)),
  };
}

function formatMoney(value: number | null | undefined, currency = DEFAULT_CURRENCY): string {
  const numericValue = Number(value);
  if (value == null || !Number.isFinite(numericValue)) return "Check input";
  const amount = numericValue;
  return `${currency} ${amount.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function employeeName(employee: Employee): string {
  return `${employee.firstName} ${employee.lastName}`;
}

function getErrorMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Something went wrong. Please try again.";
}

function emptySalaryForm(employeeId = ""): SalaryForm {
  return {
    employeeId,
    basicSalary: "",
    housingAllowance: "0",
    transportAllowance: "0",
    otherAllowances: "0",
    currency: DEFAULT_CURRENCY,
    effectiveDate: localDate(new Date()),
    active: true,
    deductions: [],
  };
}

function salaryFormFromStructure(structure: SalaryStructure): SalaryForm {
  return {
    employeeId: String(structure.employeeId),
    basicSalary: String(structure.basicSalary),
    housingAllowance: String(structure.housingAllowance),
    transportAllowance: String(structure.transportAllowance),
    otherAllowances: String(structure.otherAllowances),
    currency: structure.currency || DEFAULT_CURRENCY,
    effectiveDate: structure.effectiveDate,
    active: structure.active,
    deductions: (structure.deductions || []).map((deduction) => ({
      name: deduction.name,
      type: deduction.type,
      amount: deduction.amount == null ? "" : String(deduction.amount),
      percentage: deduction.percentage == null ? "" : String(deduction.percentage),
      tax: deduction.tax === true,
      description: deduction.description || "",
    })),
  };
}

function emptyContractorForm(): ContractorForm {
  return {
    contractorName: "",
    contractorReference: "",
    amount: "",
    paymentDate: localDate(new Date()),
    currency: DEFAULT_CURRENCY,
    description: "",
    invoiceReference: "",
    paymentStatus: "PENDING",
  };
}

function contractorFormFromPayment(payment: ContractorPayment): ContractorForm {
  return {
    contractorName: payment.contractorName,
    contractorReference: payment.contractorReference || "",
    amount: String(payment.amount),
    paymentDate: payment.paymentDate,
    currency: payment.currency || DEFAULT_CURRENCY,
    description: payment.description || "",
    invoiceReference: payment.invoiceReference || "",
    paymentStatus: payment.paymentStatus || "PENDING",
  };
}

function calculatePreview(form: SalaryForm) {
  const amount = (input: string, allowZero = true) => {
    const parsed = Number(input);
    if (!Number.isFinite(parsed) || parsed < 0) return Number.NaN;
    if (!allowZero && parsed <= 0) return Number.NaN;
    return parsed;
  };
  const roundMoney = (value: number) =>
    Math.round((value + Number.EPSILON) * 100) / 100;
  const basic = roundMoney(amount(form.basicSalary, false));
  const allowances = roundMoney(
    amount(form.housingAllowance, true)
      + amount(form.transportAllowance, true)
      + amount(form.otherAllowances, true),
  );
  let tax = 0;
  let deductions = 0;
  for (const deduction of form.deductions) {
    const rawValue = deduction.type === "PERCENTAGE"
      ? amount(deduction.percentage)
      : amount(deduction.amount);
    if (!Number.isFinite(rawValue) || (deduction.type === "PERCENTAGE" && rawValue > 100)) {
      return {
        basic,
        allowances,
        gross: Number.NaN,
        tax: Number.NaN,
        deductions: Number.NaN,
        totalDeductions: Number.NaN,
        net: Number.NaN,
      };
    }
    const value = roundMoney(
      deduction.type === "PERCENTAGE"
        ? basic * (rawValue / 100)
        : rawValue,
    );
    if (deduction.tax) tax += value;
    else deductions += value;
  }
  const gross = roundMoney(basic + allowances);
  tax = roundMoney(tax);
  deductions = roundMoney(deductions);
  const totalDeductions = roundMoney(tax + deductions);
  const net = roundMoney(gross - totalDeductions);
  return {
    basic,
    allowances,
    gross,
    tax,
    deductions,
    totalDeductions,
    net,
  };
}

function StatusBadge({ status }: { status: string | null | undefined }) {
  const styles: Record<string, string> = {
    DRAFT: "bg-amber-50 text-amber-700 ring-amber-200",
    APPROVED: "bg-blue-50 text-blue-700 ring-blue-200",
    PAID: "bg-emerald-50 text-emerald-700 ring-emerald-200",
    COMPLETED: "bg-emerald-50 text-emerald-700 ring-emerald-200",
    PENDING: "bg-amber-50 text-amber-700 ring-amber-200",
    FAILED: "bg-rose-50 text-rose-700 ring-rose-200",
    SYNCING: "bg-blue-50 text-blue-700 ring-blue-200",
    ACTIVE: "bg-emerald-50 text-emerald-700 ring-emerald-200",
    INACTIVE: "bg-slate-100 text-slate-600 ring-slate-200",
    SYNCED: "bg-emerald-50 text-emerald-700 ring-emerald-200",
    SIMULATED: "bg-violet-50 text-violet-700 ring-violet-200",
    NOT_SYNCED: "bg-slate-100 text-slate-600 ring-slate-200",
    CANCELLED: "bg-slate-100 text-slate-600 ring-slate-200",
  };
  const label = status ? status.replaceAll("_", " ").toLowerCase() : "not recorded";
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-1 text-[11px] font-semibold capitalize ring-1 ring-inset ${styles[status || ""] || "bg-slate-100 text-slate-600 ring-slate-200"}`}>
      {label}
    </span>
  );
}

function NoticeBanner({ notice, onDismiss }: { notice: Notice; onDismiss: () => void }) {
  const tone = {
    success: "border-emerald-200 bg-emerald-50 text-emerald-800",
    error: "border-rose-200 bg-rose-50 text-rose-800",
    info: "border-blue-200 bg-blue-50 text-blue-800",
  }[notice.tone];
  const Icon = notice.tone === "success" ? CheckCircle2 : notice.tone === "error" ? AlertCircle : Info;
  return (
    <div role={notice.tone === "error" ? "alert" : "status"} className={`flex items-start gap-3 rounded-xl border px-4 py-3 text-sm ${tone}`}>
      <Icon className="mt-0.5 size-4 shrink-0" />
      <p className="flex-1">{notice.message}</p>
      <button type="button" aria-label="Dismiss notification" onClick={onDismiss} className="rounded p-0.5 opacity-70 hover:opacity-100">
        <X className="size-4" />
      </button>
    </div>
  );
}

function EmptyState({ title, description, icon: Icon = FileText }: {
  title: string;
  description: string;
  icon?: typeof FileText;
}) {
  return (
    <div className="flex flex-col items-center justify-center px-6 py-14 text-center">
      <span className="mb-4 grid size-12 place-items-center rounded-2xl bg-slate-100 text-slate-500">
        <Icon className="size-5" />
      </span>
      <h3 className="text-sm font-semibold text-slate-800">{title}</h3>
      <p className="mt-1 max-w-md text-sm leading-6 text-slate-500">{description}</p>
    </div>
  );
}

function SectionHeading({ eyebrow, title, description, actions }: {
  eyebrow?: string;
  title: string;
  description?: string;
  actions?: ReactNode;
}) {
  return (
    <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div>
        {eyebrow && <p className="mb-1 text-[11px] font-bold uppercase tracking-[0.16em] text-indigo-600">{eyebrow}</p>}
        <h2 className="text-xl font-bold tracking-tight text-slate-900">{title}</h2>
        {description && <p className="mt-1 max-w-2xl text-sm leading-6 text-slate-500">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}

function StatCard({ label, value, detail, icon: Icon, tone }: {
  label: string;
  value: string;
  detail: string;
  icon: typeof Wallet;
  tone: "indigo" | "rose" | "emerald";
}) {
  const iconTone = {
    indigo: "bg-indigo-50 text-indigo-600",
    rose: "bg-rose-50 text-rose-600",
    emerald: "bg-emerald-50 text-emerald-600",
  }[tone];
  return (
    <article className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm shadow-slate-200/40">
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
          <p className="mt-3 text-2xl font-bold tracking-tight text-slate-900">{value}</p>
        </div>
        <span className={`grid size-10 place-items-center rounded-xl ${iconTone}`}><Icon className="size-5" /></span>
      </div>
      <p className="mt-3 text-xs text-slate-500">{detail}</p>
    </article>
  );
}

function Field({ label, children, error, hint }: {
  label: string;
  children: ReactNode;
  error?: string;
  hint?: string;
}) {
  return (
    <label className="block space-y-1.5">
      <span className="text-xs font-semibold text-slate-700">{label}</span>
      {children}
      {error && <span className="block text-xs text-rose-600">{error}</span>}
      {!error && hint && <span className="block text-xs text-slate-500">{hint}</span>}
    </label>
  );
}

export default function PayrollDashboard() {
  const currentPeriod = useMemo(() => periodFor(new Date()), []);
  const currentDates = useMemo(() => periodDates(currentPeriod), [currentPeriod]);
  const [activeTab, setActiveTab] = useState<TabId>("run");
  const [payrollRuns, setPayrollRuns] = useState<PayrollRun[]>([]);
  const [salaryStructures, setSalaryStructures] = useState<SalaryStructure[]>([]);
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [contractorPayments, setContractorPayments] = useState<ContractorPayment[]>([]);
  const [currentRun, setCurrentRun] = useState<PayrollRun | null>(null);
  const [initialLoading, setInitialLoading] = useState(true);
  const [currentRunLoading, setCurrentRunLoading] = useState(false);
  const [loadError, setLoadError] = useState("");
  const [notice, setNotice] = useState<Notice | null>(null);
  const [mutating, setMutating] = useState(false);
  const [runMutationId, setRunMutationId] = useState<number | null>(null);

  const [runDialogOpen, setRunDialogOpen] = useState(false);
  const [runForm, setRunForm] = useState({
    period: currentPeriod,
    startDate: currentDates.startDate,
    endDate: currentDates.endDate,
    paymentDate: currentDates.endDate,
    notes: "",
  });
  const [runErrors, setRunErrors] = useState<Record<string, string>>({});

  const [salaryDialogOpen, setSalaryDialogOpen] = useState(false);
  const [editingStructureId, setEditingStructureId] = useState<number | null>(null);
  const [salaryForm, setSalaryForm] = useState<SalaryForm>(emptySalaryForm());
  const [salaryErrors, setSalaryErrors] = useState<Record<string, string>>({});
  const [salarySearch, setSalarySearch] = useState("");
  const [salaryFilter, setSalaryFilter] = useState<"ALL" | "ACTIVE" | "INACTIVE">("ACTIVE");

  const [runStatusFilter, setRunStatusFilter] = useState<"ALL" | PayrollStatus>("ALL");
  const [employeeSearch, setEmployeeSearch] = useState("");

  const [historySearch, setHistorySearch] = useState("");
  const [historyStatusFilter, setHistoryStatusFilter] = useState<"ALL" | PayrollStatus>("ALL");
  const [historyPayslips, setHistoryPayslips] = useState<{ run: PayrollRun; payslips: Payslip[] } | null>(null);
  const [historyPayslipsLoading, setHistoryPayslipsLoading] = useState(false);

  const [selectedPayslip, setSelectedPayslip] = useState<Payslip | null>(null);
  const [payslipLoading, setPayslipLoading] = useState(false);
  const [downloadingPayslipId, setDownloadingPayslipId] = useState<number | null>(null);

  const [taxSearch, setTaxSearch] = useState("");

  const [contractorDialogOpen, setContractorDialogOpen] = useState(false);
  const [editingContractorId, setEditingContractorId] = useState<number | null>(null);
  const [contractorForm, setContractorForm] = useState<ContractorForm>(emptyContractorForm());
  const [contractorErrors, setContractorErrors] = useState<Record<string, string>>({});
  const [contractorSearch, setContractorSearch] = useState("");
  const [contractorStatusFilter, setContractorStatusFilter] = useState<"ALL" | ContractorPaymentStatus>("ALL");
  const [selectedContractorPayment, setSelectedContractorPayment] = useState<ContractorPayment | null>(null);
  const [syncingPaymentId, setSyncingPaymentId] = useState<number | null>(null);

  const fetchData = useCallback(async () => {
    return Promise.all([
        apiRequest<PayrollRun[]>("/payroll-runs"),
        apiRequest<SalaryStructure[]>("/salary-structures"),
        apiRequest<Employee[]>("/employees"),
        apiRequest<ContractorPayment[]>("/contractor-payments"),
      ]);
  }, []);

  const applyFetchedData = useCallback(([runs, structures, employeeRows, payments]: Awaited<ReturnType<typeof fetchData>>) => {
      setPayrollRuns(runs);
      setSalaryStructures(structures);
      setEmployees(employeeRows);
      setContractorPayments(payments);
  }, []);

  const refreshData = useCallback(async () => {
    setInitialLoading(true);
    setLoadError("");
    try {
      applyFetchedData(await fetchData());
    } catch (error) {
      setLoadError(getErrorMessage(error));
    } finally {
      setInitialLoading(false);
    }
  }, [applyFetchedData, fetchData]);

  useEffect(() => {
    let active = true;
    const loadInitialData = async () => {
      try {
        const data = await fetchData();
        if (active) applyFetchedData(data);
      } catch (error) {
        if (active) setLoadError(getErrorMessage(error));
      } finally {
        if (active) setInitialLoading(false);
      }
    };
    void loadInitialData();
    return () => { active = false; };
  }, [applyFetchedData, fetchData]);

  const currentRunId = useMemo(
    () => payrollRuns.find((run) => run.period === currentPeriod)?.id ?? null,
    [payrollRuns, currentPeriod],
  );

  useEffect(() => {
    let active = true;
    const loadCurrentRun = async () => {
      await Promise.resolve();
      if (!active) return;
      if (currentRunId == null) {
        setCurrentRunLoading(false);
        return;
      }
      setCurrentRunLoading(true);
      try {
        const run = await apiRequest<PayrollRun>(`/payroll-runs/${currentRunId}`);
        if (active) setCurrentRun(run);
      } catch (error: unknown) {
        if (active) setNotice({ tone: "error", message: getErrorMessage(error) });
      } finally {
        if (active) setCurrentRunLoading(false);
      }
    };
    void loadCurrentRun();
    return () => { active = false; };
  }, [currentRunId]);

  const summaryRun = currentRunId == null ? null : currentRun;
  const currentPayslips = summaryRun?.payslips ?? EMPTY_PAYSLIPS;
  const currentRunExists = payrollRuns.some((run) => run.period === currentPeriod);

  const filteredCurrentPayslips = useMemo(() => {
    const query = employeeSearch.trim().toLowerCase();
    return currentPayslips.filter((slip) => {
      const employeeMatches = !query
        || slip.employeeName.toLowerCase().includes(query)
        || String(slip.employeeId).includes(query)
        || slip.employeeEmail.toLowerCase().includes(query);
      const statusMatches = runStatusFilter === "ALL" || slip.status === runStatusFilter;
      return employeeMatches && statusMatches;
    });
  }, [currentPayslips, employeeSearch, runStatusFilter]);

  const filteredStructures = useMemo(() => {
    const query = salarySearch.trim().toLowerCase();
    return salaryStructures.filter((structure) => {
      const matchesSearch = !query
        || structure.employeeName.toLowerCase().includes(query)
        || structure.employeeEmail.toLowerCase().includes(query)
        || String(structure.employeeId).includes(query);
      const matchesStatus = salaryFilter === "ALL"
        || (salaryFilter === "ACTIVE" ? structure.active : !structure.active);
      return matchesSearch && matchesStatus;
    });
  }, [salaryStructures, salarySearch, salaryFilter]);

  const filteredRuns = useMemo(() => {
    const query = historySearch.trim().toLowerCase();
    return [...payrollRuns]
      .sort((a, b) => b.period.localeCompare(a.period))
      .filter((run) => {
        const matchesSearch = !query || run.period.toLowerCase().includes(query);
        const matchesStatus = historyStatusFilter === "ALL" || run.status === historyStatusFilter;
        return matchesSearch && matchesStatus;
      });
  }, [payrollRuns, historySearch, historyStatusFilter]);

  const taxRules = useMemo(() => salaryStructures.flatMap((structure) =>
    (structure.deductions || [])
    .filter((deduction) => deduction.tax)
      .map((deduction) => ({ structure, deduction })),
  ), [salaryStructures]);

  const filteredTaxRules = useMemo(() => {
    const query = taxSearch.trim().toLowerCase();
    return taxRules.filter(({ structure, deduction }) =>
      !query
      || structure.employeeName.toLowerCase().includes(query)
      || deduction.name.toLowerCase().includes(query)
      || String(structure.employeeId).includes(query),
    );
  }, [taxRules, taxSearch]);

  const filteredContractorPayments = useMemo(() => {
    const query = contractorSearch.trim().toLowerCase();
    return [...contractorPayments]
      .sort((a, b) => b.paymentDate.localeCompare(a.paymentDate))
      .filter((payment) => {
        const matchesSearch = !query
          || payment.contractorName.toLowerCase().includes(query)
          || (payment.contractorReference || "").toLowerCase().includes(query)
          || (payment.invoiceReference || "").toLowerCase().includes(query)
          || (payment.externalInvoiceReference || "").toLowerCase().includes(query)
          || String(payment.id).includes(query);
        const matchesStatus = contractorStatusFilter === "ALL"
          || payment.paymentStatus === contractorStatusFilter;
        return matchesSearch && matchesStatus;
      });
  }, [contractorPayments, contractorSearch, contractorStatusFilter]);

  const preview = useMemo(() => calculatePreview(salaryForm), [salaryForm]);

  function showError(error: unknown) {
    setNotice({ tone: "error", message: getErrorMessage(error) });
  }

  function openRunDialog() {
    setRunErrors({});
    setRunForm({
      period: currentPeriod,
      startDate: currentDates.startDate,
      endDate: currentDates.endDate,
      paymentDate: currentDates.endDate,
      notes: "",
    });
    setRunDialogOpen(true);
  }

  async function submitPayrollRun(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const errors: Record<string, string> = {};
    if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(runForm.period)) errors.period = "Use YYYY-MM format.";
    if (!runForm.startDate) errors.startDate = "Start date is required.";
    if (!runForm.endDate) errors.endDate = "End date is required.";
    if (runForm.startDate && runForm.endDate && runForm.startDate > runForm.endDate) {
      errors.endDate = "End date cannot be before the start date.";
    }
    if (runForm.period && /^\d{4}-\d{2}$/.test(runForm.period)
      && runForm.startDate && runForm.endDate
      && (runForm.startDate.slice(0, 7) !== runForm.period
        || runForm.endDate.slice(0, 7) !== runForm.period)) {
      errors.period = "Payroll dates must fall within the selected period.";
    }
    setRunErrors(errors);
    if (Object.keys(errors).length) return;

    setMutating(true);
    try {
      const run = await apiRequest<PayrollRun>("/payroll-runs", {
        method: "POST",
        body: JSON.stringify({ ...runForm, paymentDate: runForm.paymentDate || null }),
      });
      setPayrollRuns((items) => [run, ...items.filter((item) => item.id !== run.id)]);
      setCurrentRun(run.period === currentPeriod ? run : currentRun);
      setRunDialogOpen(false);
      setNotice({ tone: "success", message: `Payroll for ${run.period} was generated as a draft.` });
    } catch (error) {
      showError(error);
    } finally {
      setMutating(false);
    }
  }

  async function updateRunStatus(run: PayrollRun, status: "APPROVED" | "PAID") {
    setRunMutationId(run.id);
    try {
      const updated = await apiRequest<PayrollRun>(`/payroll-runs/${run.id}/status`, {
        method: "PATCH",
        body: JSON.stringify({ status }),
      });
      setPayrollRuns((items) => items.map((item) => item.id === updated.id ? updated : item));
      if (currentRun?.id === updated.id) setCurrentRun(updated);
      setNotice({
        tone: "success",
        message: status === "APPROVED" ? `Payroll ${run.period} approved.` : `Payroll ${run.period} marked paid and locked.`,
      });
    } catch (error) {
      showError(error);
    } finally {
      setRunMutationId(null);
    }
  }

  function openNewSalaryStructure() {
    const defaultEmployee = employees.find((employee) => employee.active);
    setEditingStructureId(null);
    setSalaryForm(emptySalaryForm(defaultEmployee ? String(defaultEmployee.id) : ""));
    setSalaryErrors({});
    setSalaryDialogOpen(true);
  }

  function openEditSalaryStructure(structure: SalaryStructure) {
    setEditingStructureId(structure.id);
    setSalaryForm(salaryFormFromStructure(structure));
    setSalaryErrors({});
    setSalaryDialogOpen(true);
  }

  function validateSalaryForm(): boolean {
    const errors: Record<string, string> = {};
    const numericFields: [keyof SalaryForm, string][] = [
      ["basicSalary", "Basic salary"],
      ["housingAllowance", "Housing allowance"],
      ["transportAllowance", "Transport allowance"],
      ["otherAllowances", "Other allowances"],
    ];
    if (!salaryForm.employeeId) errors.employeeId = "Select an employee.";
    if (!salaryForm.effectiveDate) errors.effectiveDate = "Effective date is required.";
    if (!/^[A-Z]{3}$/.test(salaryForm.currency)) errors.currency = "Enter a 3-letter currency code.";
    for (const [field, label] of numericFields) {
      const value = Number(salaryForm[field]);
      if (!Number.isFinite(value)) errors[field] = `${label} must be a valid number.`;
      else if (field === "basicSalary" ? value <= 0 : value < 0) {
        errors[field] = field === "basicSalary" ? "Must be greater than zero." : "Cannot be negative.";
      } else if (Math.round(value * 100) !== value * 100) {
        errors[field] = "Use no more than 2 decimal places.";
      }
    }
    salaryForm.deductions.forEach((deduction, index) => {
      if (!deduction.name.trim()) {
        errors[`deduction-${index}-name`] = "Name is required.";
      } else if (deduction.name.trim().length > 100) {
        errors[`deduction-${index}-name`] = "Name must be 100 characters or fewer.";
      }
      const value = Number(deduction.type === "FIXED" ? deduction.amount : deduction.percentage);
      if (!Number.isFinite(value) || value < 0) {
        errors[`deduction-${index}-value`] = "Enter a valid non-negative value.";
      } else if (deduction.type === "PERCENTAGE" && value > 100) {
        errors[`deduction-${index}-value`] = "Percentage cannot exceed 100.";
      } else if (Math.round(value * 100) !== value * 100) {
        errors[`deduction-${index}-value`] = "Use no more than 2 decimal places.";
      }
    });
    setSalaryErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function submitSalaryStructure(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!validateSalaryForm()) return;
    const requestBody = {
      employeeId: Number(salaryForm.employeeId),
      basicSalary: Number(salaryForm.basicSalary),
      housingAllowance: Number(salaryForm.housingAllowance),
      transportAllowance: Number(salaryForm.transportAllowance),
      otherAllowances: Number(salaryForm.otherAllowances),
      currency: salaryForm.currency,
      effectiveDate: salaryForm.effectiveDate,
      active: salaryForm.active,
      deductions: salaryForm.deductions.map((deduction) => ({
        name: deduction.name.trim(),
        type: deduction.type,
        amount: deduction.type === "FIXED" ? Number(deduction.amount) : 0,
        percentage: deduction.type === "PERCENTAGE" ? Number(deduction.percentage) : null,
        tax: deduction.tax,
        description: deduction.description.trim() || null,
      })),
    };
    setMutating(true);
    try {
      const endpoint = editingStructureId == null
        ? "/salary-structures"
        : `/salary-structures/${editingStructureId}`;
      const saved = await apiRequest<SalaryStructure>(endpoint, {
        method: editingStructureId == null ? "POST" : "PUT",
        body: JSON.stringify(requestBody),
      });
      setSalaryStructures((items) => {
        const updated = items.map((item) =>
          saved.active && item.employeeId === saved.employeeId && item.id !== saved.id
            ? { ...item, active: false }
            : item,
        );
        return editingStructureId == null
          ? [saved, ...updated]
          : updated.map((item) => item.id === saved.id ? saved : item);
      });
      setSalaryDialogOpen(false);
      setNotice({ tone: "success", message: `Salary structure saved for ${saved.employeeName}.` });
    } catch (error) {
      showError(error);
    } finally {
      setMutating(false);
    }
  }

  async function deleteSalaryStructure(structure: SalaryStructure) {
    if (!window.confirm(`Delete the salary structure for ${structure.employeeName}?`)) return;
    setMutating(true);
    try {
      await apiRequest<void>(`/salary-structures/${structure.id}`, { method: "DELETE" });
      setSalaryStructures((items) => items.filter((item) => item.id !== structure.id));
      setNotice({ tone: "success", message: `Salary structure for ${structure.employeeName} deleted.` });
    } catch (error) {
      showError(error);
    } finally {
      setMutating(false);
    }
  }

  function addSalaryDeduction() {
    setSalaryForm((form) => ({
      ...form,
      deductions: [...form.deductions, { name: "", type: "FIXED", amount: "", percentage: "", tax: false, description: "" }],
    }));
  }

  function updateSalaryDeduction(index: number, patch: Partial<DeductionForm>) {
    setSalaryForm((form) => ({
      ...form,
      deductions: form.deductions.map((deduction, current) =>
        current === index ? { ...deduction, ...patch } : deduction,
      ),
    }));
    setSalaryErrors((errors) => {
      const next = { ...errors };
      delete next[`deduction-${index}-name`];
      delete next[`deduction-${index}-value`];
      return next;
    });
  }

  async function openRunPayslips(run: PayrollRun) {
    setHistoryPayslipsLoading(true);
    try {
      const slips = await apiRequest<Payslip[]>(`/payroll-runs/${run.id}/payslips`);
      setHistoryPayslips({ run, payslips: slips });
    } catch (error) {
      showError(error);
    } finally {
      setHistoryPayslipsLoading(false);
    }
  }

  async function openPayslip(payslip: Payslip) {
    setPayslipLoading(true);
    try {
      const details = await apiRequest<Payslip>(`/payroll-runs/payslips/${payslip.id}`);
      setHistoryPayslips(null);
      setSelectedPayslip(details);
    } catch (error) {
      showError(error);
    } finally {
      setPayslipLoading(false);
    }
  }

  async function downloadPayslip(payslip: Payslip) {
    setDownloadingPayslipId(payslip.id);
    try {
      const blob = await apiDownload(`/payroll-runs/payslips/${payslip.id}/pdf`);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = `payslip-${payslip.id}.pdf`;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setNotice({ tone: "success", message: `Payslip ${payslip.id} downloaded.` });
    } catch (error) {
      showError(error);
    } finally {
      setDownloadingPayslipId(null);
    }
  }

  function openNewContractorPayment() {
    setEditingContractorId(null);
    setContractorForm(emptyContractorForm());
    setContractorErrors({});
    setContractorDialogOpen(true);
  }

  function openEditContractorPayment(payment: ContractorPayment) {
    setEditingContractorId(payment.id);
    setContractorForm(contractorFormFromPayment(payment));
    setContractorErrors({});
    setContractorDialogOpen(true);
  }

  async function submitContractorPayment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const errors: Record<string, string> = {};
    if (!contractorForm.contractorName.trim()) errors.contractorName = "Contractor name is required.";
    else if (contractorForm.contractorName.trim().length > 150) errors.contractorName = "Must be 150 characters or fewer.";
    if (contractorForm.contractorReference.length > 100) errors.contractorReference = "Must be 100 characters or fewer.";
    if (contractorForm.description.length > 1000) errors.description = "Must be 1000 characters or fewer.";
    const amount = Number(contractorForm.amount);
    if (!Number.isFinite(amount) || amount < 0) errors.amount = "Enter a valid non-negative amount.";
    else if (Math.round(amount * 100) !== amount * 100) errors.amount = "Use no more than 2 decimal places.";
    if (!contractorForm.paymentDate) errors.paymentDate = "Payment date is required.";
    if (!/^[A-Z]{3}$/.test(contractorForm.currency)) errors.currency = "Enter a 3-letter currency code.";
    if (contractorForm.invoiceReference.length > 100) errors.invoiceReference = "Must be 100 characters or fewer.";
    setContractorErrors(errors);
    if (Object.keys(errors).length) return;

    const payload = {
      contractorName: contractorForm.contractorName.trim(),
      contractorReference: contractorForm.contractorReference.trim() || null,
      amount,
      paymentDate: contractorForm.paymentDate,
      currency: contractorForm.currency,
      description: contractorForm.description.trim() || null,
      invoiceReference: contractorForm.invoiceReference.trim() || null,
      paymentStatus: contractorForm.paymentStatus,
    };
    setMutating(true);
    try {
      const endpoint = editingContractorId == null
        ? "/contractor-payments"
        : `/contractor-payments/${editingContractorId}`;
      const saved = await apiRequest<ContractorPayment>(endpoint, {
        method: editingContractorId == null ? "POST" : "PUT",
        body: JSON.stringify(payload),
      });
      setContractorPayments((items) => editingContractorId == null
        ? [saved, ...items]
        : items.map((item) => item.id === saved.id ? saved : item));
      setContractorDialogOpen(false);
      setNotice({ tone: "success", message: `Payment record saved for ${saved.contractorName}.` });
    } catch (error) {
      showError(error);
    } finally {
      setMutating(false);
    }
  }

  async function deleteContractorPayment(payment: ContractorPayment) {
    if (!window.confirm(`Delete the payment record for ${payment.contractorName}?`)) return;
    setMutating(true);
    try {
      await apiRequest<void>(`/contractor-payments/${payment.id}`, { method: "DELETE" });
      setContractorPayments((items) => items.filter((item) => item.id !== payment.id));
      setNotice({ tone: "success", message: `Payment record ${payment.id} deleted.` });
    } catch (error) {
      showError(error);
    } finally {
      setMutating(false);
    }
  }

  async function synchronizeContractorPayment(payment: ContractorPayment) {
    setSyncingPaymentId(payment.id);
    try {
      const saved = await apiRequest<ContractorPayment>(`/contractor-payments/${payment.id}/synchronize`, {
        method: "POST",
      });
      setContractorPayments((items) => items.map((item) => item.id === saved.id ? saved : item));
      setSelectedContractorPayment(saved);
      setNotice({
        tone: saved.invoiceSyncStatus === "SIMULATED" ? "info" : saved.invoiceSyncStatus === "SYNCED" ? "success" : "error",
        message: saved.invoiceSyncStatus === "SIMULATED"
          ? "Sandbox simulation recorded. No request was sent to Olgax Invoice."
          : saved.invoiceSyncStatus === "SYNCED"
            ? "Olgax Invoice confirmed synchronization."
            : saved.lastSyncError || "Invoice synchronization failed.",
      });
    } catch (error) {
      showError(error);
    } finally {
      setSyncingPaymentId(null);
    }
  }

  const displayCurrentRun = summaryRun;
  const leaveDeductionPending = displayCurrentRun?.payslips?.some(
    (payslip) => !payslip.unpaidLeaveDeductionStatus
      || payslip.unpaidLeaveDeductionStatus === "PENDING",
  ) ?? false;
  const workflowIndex = !displayCurrentRun ? 0
    : displayCurrentRun.status === "DRAFT" ? 1
      : displayCurrentRun.status === "APPROVED" ? 2
        : displayCurrentRun.status === "PAID" || displayCurrentRun.status === "COMPLETED" ? 3 : 0;

  return (
    <div className="min-h-full bg-[#f7f8fc] px-4 py-6 sm:px-6 lg:px-9 lg:py-8">
      <div className="mx-auto max-w-[1500px] space-y-6">
        <header className="flex flex-col gap-5 border-b border-slate-200 pb-6 xl:flex-row xl:items-center xl:justify-between">
          <div>
            <div className="mb-2 flex flex-wrap items-center gap-2">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700 ring-1 ring-inset ring-indigo-100">
                <CalendarDays className="size-3.5" />
                Current period · {currentPeriod}
              </span>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-white px-3 py-1 text-xs font-medium text-slate-500 ring-1 ring-inset ring-slate-200">
                <span className={`size-1.5 rounded-full ${loadError ? "bg-rose-500" : initialLoading ? "bg-amber-400" : "bg-emerald-500"}`} />
                {loadError ? "Connection issue" : initialLoading ? "Connecting" : "Live payroll data"}
              </span>
            </div>
            <p className="text-[11px] font-bold uppercase tracking-[0.18em] text-indigo-600">People operations · Payroll</p>
            <h1 className="mt-1 text-2xl font-bold tracking-tight text-slate-950 sm:text-3xl">Payroll Operations</h1>
            <p className="mt-1 max-w-2xl text-sm leading-6 text-slate-500">
              Prepare compensation, review payroll calculations, and track employee and contractor payments.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Button
              variant="outline"
              onClick={() => setActiveTab("tax")}
              className="h-10 rounded-xl border-slate-200 bg-white px-4 text-slate-700"
            >
              <ShieldCheck className="mr-2 size-4 text-indigo-600" />
              Configure Tax Rules
            </Button>
            <Button
              onClick={openRunDialog}
              disabled={initialLoading || currentRunExists}
              title={currentRunExists ? `A run for ${currentPeriod} already exists.` : undefined}
              className="h-10 rounded-xl bg-indigo-600 px-4 font-semibold text-white shadow-sm shadow-indigo-200 hover:bg-indigo-700"
            >
              <Plus className="mr-2 size-4" />
              Run Payroll
            </Button>
          </div>
        </header>

        {notice && <NoticeBanner notice={notice} onDismiss={() => setNotice(null)} />}
        <div role="status" className="flex items-start gap-3 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm leading-6 text-amber-900">
          <Info className="mt-0.5 size-4 shrink-0 text-amber-600" />
          <p><strong>Unpaid-leave deduction is pending.</strong> The Leave API contract and HR-approved calculation policy are not available yet, so payroll currently excludes these deductions.</p>
        </div>
        {loadError && (
          <div role="alert" className="flex flex-col gap-3 rounded-2xl border border-rose-200 bg-white p-4 text-sm text-rose-800 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-2">
              <AlertCircle className="mt-0.5 size-4 shrink-0" />
              <div><p className="font-semibold">Could not load payroll data</p><p className="mt-0.5 text-rose-700">{loadError}</p></div>
            </div>
            <Button variant="outline" onClick={() => void refreshData()} disabled={initialLoading} className="rounded-xl border-rose-200">
              <RefreshCw className={`mr-2 size-4 ${initialLoading ? "animate-spin" : ""}`} />Retry
            </Button>
          </div>
        )}

        <nav aria-label="Payroll sections" className="-mx-1 flex gap-1 overflow-x-auto border-b border-slate-200 px-1">
          {TABS.map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              type="button"
              aria-current={activeTab === id ? "page" : undefined}
              onClick={() => setActiveTab(id)}
              className={`inline-flex shrink-0 items-center gap-2 border-b-2 px-3 py-3 text-sm font-semibold transition-colors sm:px-4 ${
                activeTab === id
                  ? "border-indigo-600 text-indigo-700"
                  : "border-transparent text-slate-500 hover:border-slate-300 hover:text-slate-800"
              }`}
            >
              <Icon className="size-4" />{label}
            </button>
          ))}
        </nav>

        {initialLoading ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-12 text-center text-sm text-slate-500">
            <LoaderCircle className="mx-auto mb-3 size-6 animate-spin text-indigo-600" />
            Loading payroll data from the HR backend…
          </div>
        ) : (
          <>
            {activeTab === "run" && (
              <div className="space-y-6">
                <section className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm shadow-slate-200/30 sm:p-6">
                  <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                    <div>
                      <p className="text-[11px] font-bold uppercase tracking-[0.16em] text-indigo-600">Current payroll cycle</p>
                      <h2 className="mt-1 text-lg font-bold text-slate-900">{currentPeriod}</h2>
                      <p className="mt-1 text-sm text-slate-500">
                        {currentDates.startDate} – {currentDates.endDate}
                        {displayCurrentRun ? ` · ${displayCurrentRun.totalEmployees} employees in this run` : " · No payroll run created yet"}
                      </p>
                    </div>
                    {displayCurrentRun && <StatusBadge status={displayCurrentRun.status} />}
                  </div>
                  <div className="mt-6 grid gap-3 md:grid-cols-3">
                    {[
                      { title: "Input Adjustments", description: "Review salary components before creating the run.", icon: Pencil, index: 0 },
                      { title: "Review Calculations", description: "Check generated payslips and approve the draft.", icon: FileText, index: 1 },
                      { title: "Finalize and Lock", description: "Mark the approved run as paid to lock it.", icon: ShieldCheck, index: 2 },
                    ].map((step) => {
                      const completed = workflowIndex > step.index;
                      const current = workflowIndex === step.index;
                      return (
                        <div key={step.title} className={`rounded-xl border p-4 ${
                          current ? "border-indigo-200 bg-indigo-50/60" : completed ? "border-emerald-200 bg-emerald-50/50" : "border-slate-200 bg-slate-50/70"
                        }`}>
                          <div className="flex items-start gap-3">
                            <span className={`grid size-9 shrink-0 place-items-center rounded-lg ${
                              completed ? "bg-emerald-100 text-emerald-700" : current ? "bg-indigo-100 text-indigo-700" : "bg-white text-slate-400"
                            }`}>
                              {completed ? <Check className="size-4" /> : <step.icon className="size-4" />}
                            </span>
                            <div className="min-w-0 flex-1">
                              <p className="text-sm font-semibold text-slate-900">{step.title}</p>
                              <p className="mt-1 text-xs leading-5 text-slate-500">{step.description}</p>
                            </div>
                          </div>
                          {step.index === 0 && (
                            <Button variant="outline" size="sm" onClick={() => setActiveTab("components")} className="mt-3 rounded-lg bg-white">
                              Salary components <ChevronRight className="ml-1 size-3.5" />
                            </Button>
                          )}
                          {step.index === 1 && displayCurrentRun?.status === "DRAFT" && (
                            <Button
                              size="sm"
                              disabled={runMutationId === displayCurrentRun.id || leaveDeductionPending}
                              onClick={() => void updateRunStatus(displayCurrentRun, "APPROVED")}
                              className="mt-3 rounded-lg bg-indigo-600 text-white hover:bg-indigo-700"
                            >
                              {runMutationId === displayCurrentRun.id && <LoaderCircle className="mr-2 size-3.5 animate-spin" />}
                              Approve calculations
                            </Button>
                          )}
                          {step.index === 2 && displayCurrentRun?.status === "APPROVED" && (
                            <Button
                              size="sm"
                              disabled={runMutationId === displayCurrentRun.id || leaveDeductionPending}
                              onClick={() => void updateRunStatus(displayCurrentRun, "PAID")}
                              className="mt-3 rounded-lg bg-emerald-600 text-white hover:bg-emerald-700"
                            >
                              {runMutationId === displayCurrentRun.id && <LoaderCircle className="mr-2 size-3.5 animate-spin" />}
                              Finalize and mark paid
                            </Button>
                          )}
                        </div>
                      );
                    })}
                  </div>
                  <div className="mt-4 flex items-start gap-2 rounded-xl bg-slate-50 px-4 py-3 text-xs leading-5 text-slate-500">
                    <Info className="mt-0.5 size-4 shrink-0 text-indigo-500" />
                    Salary components are payroll inputs. A generated draft is a saved calculation; the backend does not currently support editing individual draft-run adjustments.
                  </div>
                </section>

                <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                  <StatCard
                    label="Total Gross Pay"
                    value={formatMoney(summaryRun?.totalGrossPay, summaryRun?.payslips?.[0]?.currency ?? DEFAULT_CURRENCY)}
                    detail={summaryRun ? `Payroll cycle ${summaryRun.period}` : "No current-period run"}
                    icon={CircleDollarSign}
                    tone="indigo"
                  />
                  <StatCard
                    label="Total Deductions"
                    value={formatMoney(summaryRun?.totalDeductions, summaryRun?.payslips?.[0]?.currency ?? DEFAULT_CURRENCY)}
                    detail={summaryRun ? `${formatMoney(summaryRun.totalTax)} tax included` : "No current-period run"}
                    icon={ArrowRight}
                    tone="rose"
                  />
                  <StatCard
                    label="Net Salary Payable"
                    value={formatMoney(summaryRun?.totalNetPay, summaryRun?.payslips?.[0]?.currency ?? DEFAULT_CURRENCY)}
                    detail={summaryRun ? `${summaryRun.totalEmployees} employee payslips` : "No current-period run"}
                    icon={Wallet}
                    tone="emerald"
                  />
                </section>

                <section className="overflow-hidden rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-200/30">
                  <div className="flex flex-col gap-4 border-b border-slate-100 p-5 lg:flex-row lg:items-end lg:justify-between">
                    <div>
                      <h2 className="text-base font-bold text-slate-900">Employee payroll</h2>
                      <p className="mt-1 text-sm text-slate-500">
                        {displayCurrentRun ? `Payslips generated for ${displayCurrentRun.period}.` : "Create a payroll run to generate employee calculations."}
                      </p>
                    </div>
                    <div className="flex flex-col gap-2 sm:flex-row">
                      <div className="relative min-w-56">
                        <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-slate-400" />
                        <Input value={employeeSearch} onChange={(event) => setEmployeeSearch(event.target.value)} placeholder="Search employee or ID" className={`${INPUT_CLASS} pl-9`} />
                      </div>
                      <select value={runStatusFilter} onChange={(event) => setRunStatusFilter(event.target.value as "ALL" | PayrollStatus)} className="h-10 rounded-xl border border-slate-200 bg-white px-3 text-sm text-slate-700">
                        <option value="ALL">All statuses</option>
                        <option value="DRAFT">Draft</option>
                        <option value="APPROVED">Approved</option>
                        <option value="PAID">Paid</option>
                      </select>
                    </div>
                  </div>
                  {currentRunLoading ? (
                    <div className="p-12 text-center text-sm text-slate-500"><LoaderCircle className="mx-auto mb-2 size-5 animate-spin text-indigo-600" />Loading payslips…</div>
                  ) : !displayCurrentRun ? (
                    <EmptyState title="No payroll run for this period" description="Create a run after reviewing the active salary structures. The backend prevents duplicate runs for the same period." icon={CalendarDays} />
                  ) : filteredCurrentPayslips.length === 0 ? (
                    <EmptyState title={currentPayslips.length ? "No matching employees" : "No payslips in this run"} description={currentPayslips.length ? "Try a different employee search or status filter." : "This run has no generated payslip records."} />
                  ) : (
                    <Table className="min-w-[1180px]">
                      <TableHeader className="bg-slate-50/80">
                        <TableRow>
                          <TableHead className="pl-5">Employee</TableHead>
                          <TableHead className="text-right">Basic salary</TableHead>
                          <TableHead className="text-right">Allowances</TableHead>
                          <TableHead className="text-right">Deductions</TableHead>
                          <TableHead className="text-right">Gross pay</TableHead>
                          <TableHead className="text-right">Tax</TableHead>
                          <TableHead className="text-right">Net pay</TableHead>
                          <TableHead>Status</TableHead>
                          <TableHead className="pr-5 text-right">Preview</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {filteredCurrentPayslips.map((slip) => (
                          <TableRow key={slip.id}>
                            <TableCell className="pl-5">
                              <p className="font-semibold text-slate-800">{slip.employeeName}</p>
                              <p className="mt-0.5 text-xs text-slate-500">ID {slip.employeeId} · {slip.employeeEmail}</p>
                            </TableCell>
                            <TableCell className="text-right tabular-nums">{formatMoney(slip.basicSalary, slip.currency)}</TableCell>
                            <TableCell className="text-right tabular-nums">{formatMoney(slip.totalAllowances, slip.currency)}</TableCell>
                            <TableCell className="text-right tabular-nums text-rose-700">{formatMoney(slip.deductionsAmount, slip.currency)}</TableCell>
                            <TableCell className="text-right font-medium tabular-nums">{formatMoney(slip.grossPay, slip.currency)}</TableCell>
                            <TableCell className="text-right tabular-nums">{formatMoney(slip.taxAmount, slip.currency)}</TableCell>
                            <TableCell className="text-right font-bold tabular-nums text-emerald-700">{formatMoney(slip.netPay, slip.currency)}</TableCell>
                            <TableCell><StatusBadge status={slip.status} /></TableCell>
                            <TableCell className="pr-5 text-right">
                              <Button variant="outline" size="sm" disabled={payslipLoading} onClick={() => void openPayslip(slip)} className="rounded-lg">
                                <FileText className="mr-1.5 size-3.5" />Preview
                              </Button>
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                  {displayCurrentRun && <div className="border-t border-slate-100 px-5 py-3 text-xs text-slate-500">Showing {filteredCurrentPayslips.length} of {currentPayslips.length} payslips for {displayCurrentRun.period}.</div>}
                </section>
              </div>
            )}

            {activeTab === "components" && (
              <div className="space-y-5">
                <SectionHeading
                  eyebrow="Compensation setup"
                  title="Salary Components"
                  description="Manage effective-dated employee salary structures and their configured allowance and deduction rules."
                  actions={
                    <Button onClick={openNewSalaryStructure} disabled={!employees.length} className="rounded-xl bg-indigo-600 text-white hover:bg-indigo-700">
                      <Plus className="mr-2 size-4" />Add salary structure
                    </Button>
                  }
                />
                <div className="flex flex-col gap-3 sm:flex-row">
                  <div className="relative flex-1 sm:max-w-sm">
                    <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-slate-400" />
                    <Input value={salarySearch} onChange={(event) => setSalarySearch(event.target.value)} placeholder="Search employee, email or ID" className={`${INPUT_CLASS} pl-9`} />
                  </div>
                  <select value={salaryFilter} onChange={(event) => setSalaryFilter(event.target.value as typeof salaryFilter)} className="h-10 rounded-xl border border-slate-200 bg-white px-3 text-sm text-slate-700">
                    <option value="ACTIVE">Active structures</option>
                    <option value="INACTIVE">Historical structures</option>
                    <option value="ALL">All structures</option>
                  </select>
                </div>
                {!employees.length && (
                  <div className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">Create employees before assigning salary structures.</div>
                )}
                <div className="overflow-hidden rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-200/30">
                  {filteredStructures.length === 0 ? (
                    <EmptyState title={salaryStructures.length ? "No matching salary structures" : "No salary structures yet"} description={salaryStructures.length ? "Change your search or structure filter." : "Create a structure to configure employee compensation."} icon={BriefcaseBusiness} />
                  ) : (
                    <Table className="min-w-[900px]">
                      <TableHeader className="bg-slate-50/80">
                        <TableRow>
                          <TableHead className="pl-5">Employee</TableHead>
                          <TableHead className="text-right">Basic</TableHead>
                          <TableHead className="text-right">Allowances</TableHead>
                          <TableHead className="text-right">Gross</TableHead>
                          <TableHead>Deductions</TableHead>
                          <TableHead>Effective</TableHead>
                          <TableHead>Status</TableHead>
                          <TableHead className="pr-5 text-right">Actions</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {filteredStructures.map((structure) => (
                          <TableRow key={structure.id}>
                            <TableCell className="pl-5">
                              <p className="font-semibold text-slate-800">{structure.employeeName}</p>
                              <p className="mt-0.5 text-xs text-slate-500">ID {structure.employeeId} · {structure.employeeEmail}</p>
                            </TableCell>
                            <TableCell className="text-right tabular-nums">{formatMoney(structure.basicSalary, structure.currency)}</TableCell>
                            <TableCell className="text-right tabular-nums">{formatMoney(structure.totalAllowances, structure.currency)}</TableCell>
                            <TableCell className="text-right font-semibold tabular-nums">{formatMoney(structure.grossSalary, structure.currency)}</TableCell>
                            <TableCell className="text-slate-600">{structure.deductions?.length || 0} configured</TableCell>
                            <TableCell className="text-slate-600">{structure.effectiveDate}</TableCell>
                            <TableCell><StatusBadge status={structure.active ? "ACTIVE" : "INACTIVE"} /></TableCell>
                            <TableCell className="pr-5 text-right">
                              <div className="inline-flex gap-1">
                                <Button variant="outline" size="sm" onClick={() => openEditSalaryStructure(structure)} className="rounded-lg">
                                  <Pencil className="mr-1.5 size-3.5" />Edit
                                </Button>
                                <Button variant="ghost" size="icon-sm" disabled={mutating} aria-label={`Delete ${structure.employeeName} salary structure`} onClick={() => void deleteSalaryStructure(structure)} className="text-slate-500 hover:text-rose-600">
                                  <Trash2 className="size-4" />
                                </Button>
                              </div>
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                </div>
              </div>
            )}

            {activeTab === "history" && (
              <div className="space-y-5">
                <SectionHeading
                  eyebrow="Payroll archive"
                  title="Payroll History"
                  description="Review saved payroll cycles, payment dates, disbursed totals, and historical payslips."
                  actions={<Button variant="outline" onClick={() => void refreshData()} disabled={initialLoading} className="rounded-xl bg-white"><RefreshCw className={`mr-2 size-4 ${initialLoading ? "animate-spin" : ""}`} />Refresh history</Button>}
                />
                <div className="flex flex-col gap-3 sm:flex-row">
                  <div className="relative flex-1 sm:max-w-sm">
                    <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-slate-400" />
                    <Input value={historySearch} onChange={(event) => setHistorySearch(event.target.value)} placeholder="Search payroll period" className={`${INPUT_CLASS} pl-9`} />
                  </div>
                  <select value={historyStatusFilter} onChange={(event) => setHistoryStatusFilter(event.target.value as "ALL" | PayrollStatus)} className="h-10 rounded-xl border border-slate-200 bg-white px-3 text-sm text-slate-700">
                    <option value="ALL">All statuses</option>
                    <option value="DRAFT">Draft</option>
                    <option value="APPROVED">Approved</option>
                    <option value="PAID">Paid</option>
                    <option value="COMPLETED">Completed (legacy)</option>
                  </select>
                </div>
                <div className="overflow-hidden rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-200/30">
                  {filteredRuns.length === 0 ? (
                    <EmptyState title={payrollRuns.length ? "No matching payroll periods" : "No payroll history"} description={payrollRuns.length ? "Adjust your search or status filter." : "Payroll runs will appear here after they are created."} icon={FileClock} />
                  ) : (
                    <Table className="min-w-[850px]">
                      <TableHeader className="bg-slate-50/80">
                        <TableRow>
                          <TableHead className="pl-5">Payroll cycle</TableHead>
                          <TableHead>Date range</TableHead>
                          <TableHead>Payment date</TableHead>
                          <TableHead className="text-right">Employees</TableHead>
                          <TableHead className="text-right">Gross pay</TableHead>
                          <TableHead className="text-right">Total disbursed</TableHead>
                          <TableHead>Status</TableHead>
                          <TableHead className="pr-5 text-right">Payslips</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {filteredRuns.map((run) => (
                          <TableRow key={run.id}>
                            <TableCell className="pl-5 font-semibold text-slate-800">{run.period}</TableCell>
                            <TableCell className="text-xs text-slate-600">{run.startDate} – {run.endDate}</TableCell>
                            <TableCell className="text-slate-600">{run.paymentDate || "—"}</TableCell>
                            <TableCell className="text-right tabular-nums">{run.totalEmployees}</TableCell>
                            <TableCell className="text-right tabular-nums">{formatMoney(run.totalGrossPay)}</TableCell>
                            <TableCell className="text-right font-semibold tabular-nums text-emerald-700">
                              {run.status === "PAID" || run.status === "COMPLETED" ? formatMoney(run.totalNetPay) : "Not paid"}
                            </TableCell>
                            <TableCell><StatusBadge status={run.status} /></TableCell>
                            <TableCell className="pr-5 text-right">
                              <Button variant="outline" size="sm" disabled={historyPayslipsLoading} onClick={() => void openRunPayslips(run)} className="rounded-lg">
                                {historyPayslipsLoading ? <LoaderCircle className="mr-1.5 size-3.5 animate-spin" /> : <FileText className="mr-1.5 size-3.5" />}
                                View payslips
                              </Button>
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                </div>
              </div>
            )}

            {activeTab === "tax" && (
              <div className="space-y-5">
                <SectionHeading
                  eyebrow="Configurable deductions"
                  title="Tax Rate Settings"
                  description="Review employee tax deductions configured on salary structures. These are configuration inputs, not country-specific tax calculations."
                />
                <div className="flex items-start gap-3 rounded-2xl border border-blue-200 bg-blue-50 p-4 text-sm leading-6 text-blue-900">
                  <Info className="mt-0.5 size-4 shrink-0 text-blue-600" />
                  <p>
                    The payroll API supports explicit tax deductions within each employee salary structure. Percentage deductions are calculated against basic salary; no automatic tax rule is applied. Use Edit to configure an employee’s tax deduction.
                  </p>
                </div>
                <div className="relative max-w-sm">
                  <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-slate-400" />
                  <Input value={taxSearch} onChange={(event) => setTaxSearch(event.target.value)} placeholder="Search employee or tax rule" className={`${INPUT_CLASS} pl-9`} />
                </div>
                <div className="overflow-hidden rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-200/30">
                  {filteredTaxRules.length === 0 ? (
                    <EmptyState title={taxRules.length ? "No matching tax deductions" : "No tax deductions configured"} description={taxRules.length ? "Try another search." : "Edit a salary structure and explicitly mark a deduction as tax."} icon={BadgeDollarSign} />
                  ) : (
                    <Table className="min-w-[750px]">
                      <TableHeader className="bg-slate-50/80">
                        <TableRow>
                          <TableHead className="pl-5">Employee</TableHead>
                          <TableHead>Tax deduction</TableHead>
                          <TableHead>Calculation</TableHead>
                          <TableHead>Effective date</TableHead>
                          <TableHead>Status</TableHead>
                          <TableHead className="pr-5 text-right">Action</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {filteredTaxRules.map(({ structure, deduction }) => (
                          <TableRow key={`${structure.id}-${deduction.id ?? deduction.name}`}>
                            <TableCell className="pl-5">
                              <p className="font-semibold text-slate-800">{structure.employeeName}</p>
                              <p className="text-xs text-slate-500">ID {structure.employeeId}</p>
                            </TableCell>
                            <TableCell className="font-medium text-slate-700">{deduction.name}</TableCell>
                            <TableCell className="text-slate-600">
                              {deduction.type === "PERCENTAGE"
                                ? `${deduction.percentage ?? 0}% of basic salary`
                                : formatMoney(deduction.amount, structure.currency)}
                            </TableCell>
                            <TableCell className="text-slate-600">{structure.effectiveDate}</TableCell>
                            <TableCell><StatusBadge status={structure.active ? "ACTIVE" : "INACTIVE"} /></TableCell>
                            <TableCell className="pr-5 text-right">
                              <Button variant="outline" size="sm" onClick={() => openEditSalaryStructure(structure)} className="rounded-lg">
                                <Pencil className="mr-1.5 size-3.5" />Edit rule
                              </Button>
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                </div>
              </div>
            )}

            {activeTab === "contractors" && (
              <div className="space-y-5">
                <SectionHeading
                  eyebrow="External workforce"
                  title="Contractor Payments"
                  description="Track contractor payments and explicitly simulate invoice synchronization in the local sandbox."
                  actions={
                    <Button onClick={openNewContractorPayment} className="rounded-xl bg-indigo-600 text-white hover:bg-indigo-700">
                      <Plus className="mr-2 size-4" />New payment
                    </Button>
                  }
                />
                <div className="flex items-start gap-3 rounded-2xl border border-violet-200 bg-violet-50 p-4 text-sm leading-6 text-violet-900">
                  <Info className="mt-0.5 size-4 shrink-0 text-violet-600" />
                  <p>Olgax Invoice API details are not configured. “Simulate sync” uses a local sandbox adapter only; it does not contact Olgax Invoice or submit a real invoice/payment.</p>
                </div>
                <div className="flex flex-col gap-3 sm:flex-row">
                  <div className="relative flex-1 sm:max-w-sm">
                    <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-slate-400" />
                    <Input value={contractorSearch} onChange={(event) => setContractorSearch(event.target.value)} placeholder="Search contractor or invoice ref" className={`${INPUT_CLASS} pl-9`} />
                  </div>
                  <select value={contractorStatusFilter} onChange={(event) => setContractorStatusFilter(event.target.value as "ALL" | ContractorPaymentStatus)} className="h-10 rounded-xl border border-slate-200 bg-white px-3 text-sm text-slate-700">
                    <option value="ALL">All payment statuses</option>
                    <option value="PENDING">Pending</option>
                    <option value="PAID">Paid</option>
                    <option value="FAILED">Failed</option>
                  </select>
                </div>
                <div className="overflow-hidden rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-200/30">
                  {filteredContractorPayments.length === 0 ? (
                    <EmptyState title={contractorPayments.length ? "No matching payments" : "No contractor payments"} description={contractorPayments.length ? "Change your search or payment status filter." : "Create a payment record to start tracking contractor invoices."} icon={Banknote} />
                  ) : (
                    <Table className="min-w-[900px]">
                      <TableHeader className="bg-slate-50/80">
                        <TableRow>
                          <TableHead className="pl-5">Contractor</TableHead>
                          <TableHead>Invoice reference</TableHead>
                          <TableHead>External invoice reference</TableHead>
                          <TableHead className="text-right">Payment amount</TableHead>
                          <TableHead>Payment date</TableHead>
                          <TableHead>Payment status</TableHead>
                          <TableHead>Invoice sync</TableHead>
                          <TableHead className="pr-5 text-right">Actions</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {filteredContractorPayments.map((payment) => (
                          <TableRow key={payment.id}>
                            <TableCell className="pl-5">
                              <p className="font-semibold text-slate-800">{payment.contractorName}</p>
                              <p className="text-xs text-slate-500">{payment.contractorReference || `Payment #${payment.id}`}</p>
                            </TableCell>
                            <TableCell className="text-slate-600">{payment.invoiceReference || "—"}</TableCell>
                            <TableCell className="text-slate-600">{payment.externalInvoiceReference || "—"}</TableCell>
                            <TableCell className="text-right font-semibold tabular-nums">{formatMoney(payment.amount, payment.currency)}</TableCell>
                            <TableCell className="text-slate-600">{payment.paymentDate}</TableCell>
                            <TableCell><StatusBadge status={payment.paymentStatus} /></TableCell>
                            <TableCell><StatusBadge status={payment.invoiceSyncStatus} /></TableCell>
                            <TableCell className="pr-5 text-right">
                              <div className="inline-flex gap-1">
                                <Button variant="ghost" size="sm" onClick={() => setSelectedContractorPayment(payment)} className="rounded-lg">
                                  View
                                </Button>
                                {payment.invoiceSyncStatus === "NOT_SYNCED" && (
                                  <Button variant="outline" size="sm" disabled={syncingPaymentId === payment.id} onClick={() => void synchronizeContractorPayment(payment)} className="rounded-lg">
                                    {syncingPaymentId === payment.id ? <LoaderCircle className="mr-1.5 size-3.5 animate-spin" /> : <RefreshCw className="mr-1.5 size-3.5" />}
                                    Simulate sync
                                  </Button>
                                )}
                                {payment.invoiceSyncStatus === "NOT_SYNCED" && <Button variant="outline" size="sm" onClick={() => openEditContractorPayment(payment)} className="rounded-lg">
                                  <Pencil className="mr-1.5 size-3.5" />Edit
                                </Button>}
                                {payment.invoiceSyncStatus === "NOT_SYNCED" && <Button variant="ghost" size="icon-sm" disabled={mutating} aria-label={`Delete payment ${payment.id}`} onClick={() => void deleteContractorPayment(payment)} className="text-slate-500 hover:text-rose-600">
                                  <Trash2 className="size-4" />
                                </Button>}
                              </div>
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                </div>
              </div>
            )}
          </>
        )}
      </div>

      <Dialog open={runDialogOpen} onOpenChange={setRunDialogOpen}>
        <DialogContent className="max-h-[90vh] overflow-y-auto rounded-2xl bg-white sm:max-w-lg">
          <DialogHeader>
            <DialogTitle className="text-xl font-bold text-slate-900">Run monthly payroll</DialogTitle>
            <DialogDescription>Generate a draft payroll run using the active salary structures for this period.</DialogDescription>
          </DialogHeader>
          <form onSubmit={(event) => void submitPayrollRun(event)} className="space-y-4">
            <Field label="Payroll period" error={runErrors.period} hint="Use YYYY-MM. A period can only be processed once.">
              <Input value={runForm.period} onChange={(event) => setRunForm({ ...runForm, period: event.target.value })} placeholder="2026-12" className={INPUT_CLASS} />
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Start date" error={runErrors.startDate}>
                <Input type="date" value={runForm.startDate} onChange={(event) => setRunForm({ ...runForm, startDate: event.target.value })} className={INPUT_CLASS} />
              </Field>
              <Field label="End date" error={runErrors.endDate}>
                <Input type="date" value={runForm.endDate} onChange={(event) => setRunForm({ ...runForm, endDate: event.target.value })} className={INPUT_CLASS} />
              </Field>
            </div>
            <Field label="Payment date">
              <Input type="date" value={runForm.paymentDate} onChange={(event) => setRunForm({ ...runForm, paymentDate: event.target.value })} className={INPUT_CLASS} />
            </Field>
            <Field label="Notes">
              <Input value={runForm.notes} onChange={(event) => setRunForm({ ...runForm, notes: event.target.value })} maxLength={1000} placeholder="Optional run notes" className={INPUT_CLASS} />
            </Field>
            <div className="flex flex-col-reverse gap-2 border-t border-slate-100 pt-4 sm:flex-row sm:justify-end">
              <Button type="button" variant="outline" onClick={() => setRunDialogOpen(false)} className="rounded-xl">Cancel</Button>
              <Button type="submit" disabled={mutating || currentRunExists} className="rounded-xl bg-indigo-600 text-white hover:bg-indigo-700">
                {mutating && <LoaderCircle className="mr-2 size-4 animate-spin" />}Generate draft
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={salaryDialogOpen} onOpenChange={setSalaryDialogOpen}>
        <DialogContent className="max-h-[92vh] overflow-y-auto rounded-2xl bg-white sm:max-w-5xl">
          <DialogHeader>
            <DialogTitle className="text-xl font-bold text-slate-900">{editingStructureId == null ? "Create salary structure" : "Edit salary structure"}</DialogTitle>
            <DialogDescription>Amounts use the selected currency. Percent deductions are calculated against basic salary.</DialogDescription>
          </DialogHeader>
          <form onSubmit={(event) => void submitSalaryStructure(event)} className="space-y-5">
            <div className="grid gap-5 lg:grid-cols-[1.4fr_0.8fr]">
              <div className="space-y-5">
                <section className="grid gap-4 rounded-2xl border border-slate-200 bg-slate-50/60 p-4 sm:grid-cols-2">
                  <Field label="Employee" error={salaryErrors.employeeId}>
                    <select value={salaryForm.employeeId} onChange={(event) => setSalaryForm({ ...salaryForm, employeeId: event.target.value })} className="h-10 w-full rounded-xl border border-slate-200 bg-white px-3 text-sm">
                      <option value="">Select an employee</option>
                      {employees.filter((employee) => employee.active).map((employee) => (
                        <option key={employee.id} value={employee.id}>{employeeName(employee)} · #{employee.id}</option>
                      ))}
                    </select>
                  </Field>
                  <Field label="Effective date" error={salaryErrors.effectiveDate}>
                    <Input type="date" value={salaryForm.effectiveDate} onChange={(event) => setSalaryForm({ ...salaryForm, effectiveDate: event.target.value })} className={INPUT_CLASS} />
                  </Field>
                  <Field label="Currency" error={salaryErrors.currency} hint="Three-letter currency code.">
                    <Input value={salaryForm.currency} onChange={(event) => setSalaryForm({ ...salaryForm, currency: event.target.value.toUpperCase().slice(0, 3) })} maxLength={3} className={INPUT_CLASS} />
                  </Field>
                  <label className="flex items-center gap-2 self-end pb-2 text-sm text-slate-700">
                    <input type="checkbox" checked={salaryForm.active} onChange={(event) => setSalaryForm({ ...salaryForm, active: event.target.checked })} className="size-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500" />
                    Active salary structure
                  </label>
                </section>

                <section className="space-y-4 rounded-2xl border border-slate-200 p-4">
                  <div>
                    <h3 className="text-sm font-bold text-slate-900">Earnings and allowances</h3>
                    <p className="mt-1 text-xs text-slate-500">Gross pay equals basic salary plus all allowances.</p>
                  </div>
                  <div className="grid gap-4 sm:grid-cols-2">
                    {([
                      ["basicSalary", "Basic salary", true],
                      ["housingAllowance", "Housing allowance", false],
                      ["transportAllowance", "Transport allowance", false],
                      ["otherAllowances", "Other allowances", false],
                    ] as const).map(([field, label, required]) => (
                      <Field key={field} label={`${label}${required ? " *" : ""}`} error={salaryErrors[field]}>
                        <Input
                          type="number"
                          min={required ? "0.01" : "0"}
                          step="0.01"
                          value={salaryForm[field]}
                          onChange={(event) => {
                            setSalaryForm({ ...salaryForm, [field]: event.target.value });
                            setSalaryErrors((errors) => ({ ...errors, [field]: "" }));
                          }}
                          className={INPUT_CLASS}
                        />
                      </Field>
                    ))}
                  </div>
                </section>

                <section className="space-y-4 rounded-2xl border border-slate-200 p-4">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <h3 className="text-sm font-bold text-slate-900">Deductions and tax</h3>
                      <p className="mt-1 text-xs text-slate-500">Mark a deduction as tax explicitly; deduction names are not used to classify tax.</p>
                    </div>
                    <Button type="button" variant="outline" size="sm" onClick={addSalaryDeduction} className="rounded-lg">
                      <Plus className="mr-1.5 size-3.5" />Add deduction
                    </Button>
                  </div>
                  {!salaryForm.deductions.length ? (
                    <p className="rounded-xl bg-slate-50 px-4 py-3 text-sm text-slate-500">No deductions configured for this structure.</p>
                  ) : (
                    <div className="space-y-3">
                      {salaryForm.deductions.map((deduction, index) => (
                        <div key={`${editingStructureId ?? "new"}-${index}`} className="grid gap-2 rounded-xl border border-slate-200 bg-slate-50/60 p-3 sm:grid-cols-[1.2fr_0.8fr_1fr_auto_auto]">
                          <Field label="Name" error={salaryErrors[`deduction-${index}-name`]}>
                            <Input value={deduction.name} onChange={(event) => updateSalaryDeduction(index, { name: event.target.value })} placeholder="e.g. Income Tax" className={INPUT_CLASS} />
                          </Field>
                          <Field label="Type">
                            <select value={deduction.type} onChange={(event) => updateSalaryDeduction(index, { type: event.target.value as DeductionType })} className="h-10 w-full rounded-xl border border-slate-200 bg-white px-3 text-sm">
                              <option value="FIXED">Fixed amount</option>
                              <option value="PERCENTAGE">Percentage</option>
                            </select>
                          </Field>
                          <label className="mt-6 flex items-center gap-2 text-sm text-slate-700">
                            <input
                              type="checkbox"
                              checked={deduction.tax}
                              onChange={(event) => updateSalaryDeduction(index, { tax: event.target.checked })}
                              className="size-4 rounded border-slate-300"
                            />
                            Tax
                          </label>
                          <Field label={deduction.type === "FIXED" ? "Amount" : "Percent of basic"} error={salaryErrors[`deduction-${index}-value`]}>
                            <Input
                              type="number"
                              min="0"
                              max={deduction.type === "PERCENTAGE" ? "100" : undefined}
                              step="0.01"
                              value={deduction.type === "FIXED" ? deduction.amount : deduction.percentage}
                              onChange={(event) => updateSalaryDeduction(index, deduction.type === "FIXED" ? { amount: event.target.value } : { percentage: event.target.value })}
                              className={INPUT_CLASS}
                            />
                          </Field>
                          <Button type="button" variant="ghost" size="icon" aria-label={`Remove deduction ${index + 1}`} onClick={() => setSalaryForm((form) => ({ ...form, deductions: form.deductions.filter((_, current) => current !== index) }))} className="mt-5 text-slate-500 hover:text-rose-600">
                            <Trash2 className="size-4" />
                          </Button>
                          <Field label="Description" >
                            <Input value={deduction.description} onChange={(event) => updateSalaryDeduction(index, { description: event.target.value })} maxLength={250} placeholder="Optional description" className={INPUT_CLASS} />
                          </Field>
                        </div>
                      ))}
                    </div>
                  )}
                </section>
              </div>

              <aside className="h-fit rounded-2xl bg-slate-950 p-5 text-white shadow-lg shadow-slate-300/30 lg:sticky lg:top-2">
                <div className="flex items-center justify-between border-b border-white/10 pb-4">
                  <div><p className="text-[11px] font-bold uppercase tracking-[0.16em] text-indigo-300">Live estimate</p><h3 className="mt-1 font-semibold">Calculation preview</h3></div>
                  <CircleDollarSign className="size-5 text-indigo-300" />
                </div>
                <div className="mt-4 space-y-3 text-sm">
                  <div className="flex justify-between gap-3 text-slate-300"><span>Basic salary</span><span>{formatMoney(preview.basic, salaryForm.currency)}</span></div>
                  <div className="flex justify-between gap-3 text-slate-300"><span>Allowances</span><span>{formatMoney(preview.allowances, salaryForm.currency)}</span></div>
                  <div className="flex justify-between gap-3 border-y border-white/10 py-3 font-semibold"><span>Gross pay</span><span>{formatMoney(preview.gross, salaryForm.currency)}</span></div>
                  <div className="flex justify-between gap-3 text-slate-300"><span>Tax deductions</span><span className="text-rose-300">−{formatMoney(preview.tax, salaryForm.currency)}</span></div>
                  <div className="flex justify-between gap-3 text-slate-300"><span>Other deductions</span><span className="text-rose-300">−{formatMoney(preview.deductions, salaryForm.currency)}</span></div>
                  <div className="mt-4 rounded-xl border border-indigo-400/20 bg-indigo-500/10 p-4">
                    <p className="text-xs text-indigo-200">Estimated net salary</p>
                    <p className="mt-1 text-2xl font-bold">{formatMoney(preview.net, salaryForm.currency)}</p>
                  </div>
                  <p className="text-[11px] leading-5 text-slate-400">Estimate only; the backend calculation is authoritative. Percentage deductions are based on basic salary.</p>
                </div>
              </aside>
            </div>
            <div className="flex flex-col-reverse gap-2 border-t border-slate-100 pt-4 sm:flex-row sm:justify-end">
              <Button type="button" variant="outline" onClick={() => setSalaryDialogOpen(false)} className="rounded-xl">Cancel</Button>
              <Button type="submit" disabled={mutating || !employees.length} className="rounded-xl bg-indigo-600 text-white hover:bg-indigo-700">
                {mutating && <LoaderCircle className="mr-2 size-4 animate-spin" />}{editingStructureId == null ? "Create structure" : "Save changes"}
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(historyPayslips)} onOpenChange={(open) => { if (!open) setHistoryPayslips(null); }}>
        <DialogContent className="max-h-[90vh] overflow-y-auto rounded-2xl bg-white sm:max-w-4xl">
          <DialogHeader>
            <DialogTitle className="text-xl font-bold text-slate-900">Payslips · {historyPayslips?.run.period}</DialogTitle>
            <DialogDescription>Individual payslips generated for this payroll cycle.</DialogDescription>
          </DialogHeader>
          {!historyPayslips?.payslips.length ? (
            <EmptyState title="No payslips found" description="This payroll run does not have any saved payslip records." />
          ) : (
            <Table className="min-w-[740px]">
              <TableHeader className="bg-slate-50">
                <TableRow><TableHead>Employee</TableHead><TableHead className="text-right">Gross pay</TableHead><TableHead className="text-right">Net pay</TableHead><TableHead>Status</TableHead><TableHead className="text-right">Actions</TableHead></TableRow>
              </TableHeader>
              <TableBody>
                {historyPayslips.payslips.map((slip) => (
                  <TableRow key={slip.id}>
                    <TableCell><p className="font-medium text-slate-800">{slip.employeeName}</p><p className="text-xs text-slate-500">ID {slip.employeeId}</p></TableCell>
                    <TableCell className="text-right">{formatMoney(slip.grossPay, slip.currency)}</TableCell>
                    <TableCell className="text-right font-semibold text-emerald-700">{formatMoney(slip.netPay, slip.currency)}</TableCell>
                    <TableCell><StatusBadge status={slip.status} /></TableCell>
                    <TableCell className="text-right">
                      <Button variant="outline" size="sm" onClick={() => void openPayslip(slip)} disabled={payslipLoading} className="mr-1 rounded-lg">Details</Button>
                      <Button variant="ghost" size="icon-sm" aria-label={`Download payslip for ${slip.employeeName}`} onClick={() => void downloadPayslip(slip)} disabled={downloadingPayslipId === slip.id}>
                        {downloadingPayslipId === slip.id ? <LoaderCircle className="size-4 animate-spin" /> : <Download className="size-4" />}
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(selectedPayslip)} onOpenChange={(open) => { if (!open) setSelectedPayslip(null); }}>
        <DialogContent className="max-h-[90vh] overflow-y-auto rounded-2xl bg-white sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle className="text-xl font-bold text-slate-900">Payslip details</DialogTitle>
            <DialogDescription>{selectedPayslip?.period} · {selectedPayslip?.employeeName} · Employee #{selectedPayslip?.employeeId}</DialogDescription>
          </DialogHeader>
          {selectedPayslip && (
            <div className="space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-slate-50 p-4">
                <div><p className="font-semibold text-slate-900">{selectedPayslip.employeeName}</p><p className="mt-1 text-xs text-slate-500">{selectedPayslip.employeeEmail}</p></div>
                <StatusBadge status={selectedPayslip.status} />
              </div>
              <div className="divide-y divide-slate-100 rounded-xl border border-slate-200 px-4">
                {[
                  ["Basic salary", selectedPayslip.basicSalary],
                  ["Housing allowance", selectedPayslip.housingAllowance],
                  ["Transport allowance", selectedPayslip.transportAllowance],
                  ["Other allowances", selectedPayslip.otherAllowances],
                  ["Gross pay", selectedPayslip.grossPay],
                  ["Tax", selectedPayslip.taxAmount],
                  ["Other deductions", selectedPayslip.deductionsAmount],
                  ["Unpaid-leave deduction", selectedPayslip.unpaidLeaveDeductionStatus === "APPLIED"
                    ? formatMoney(selectedPayslip.unpaidLeaveDeductionAmount ?? 0, selectedPayslip.currency)
                    : "Pending API and policy confirmation"],
                  ["Total deductions", selectedPayslip.totalDeductions],
                  ["Net salary", selectedPayslip.netPay],
                ].map(([label, amount]) => (
                  <div key={label} className={`flex justify-between gap-3 py-3 text-sm ${label === "Net salary" ? "font-bold text-emerald-700" : "text-slate-600"}`}>
                    <span>{label}</span><span>{label === "Unpaid-leave deduction" ? amount : formatMoney(Number(amount), selectedPayslip.currency)}</span>
                  </div>
                ))}
              </div>
              <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
                <Button variant="outline" onClick={() => setSelectedPayslip(null)} className="rounded-xl">Close</Button>
                <Button onClick={() => void downloadPayslip(selectedPayslip)} disabled={downloadingPayslipId === selectedPayslip.id} className="rounded-xl bg-indigo-600 text-white hover:bg-indigo-700">
                  {downloadingPayslipId === selectedPayslip.id ? <LoaderCircle className="mr-2 size-4 animate-spin" /> : <Download className="mr-2 size-4" />}
                  Download PDF
                </Button>
              </div>
            </div>
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={selectedContractorPayment != null} onOpenChange={(open) => { if (!open) setSelectedContractorPayment(null); }}>
        <DialogContent className="max-h-[90vh] overflow-y-auto rounded-2xl bg-white sm:max-w-xl">
          {selectedContractorPayment && (
            <>
              <DialogHeader>
                <DialogTitle className="text-xl font-bold text-slate-900">Contractor payment #{selectedContractorPayment.id}</DialogTitle>
                <DialogDescription>Payment status and Olgax Invoice synchronization details.</DialogDescription>
              </DialogHeader>
              <dl className="grid gap-4 sm:grid-cols-2">
                <div><dt className="text-xs font-medium text-slate-500">Contractor</dt><dd className="mt-1 text-sm font-semibold text-slate-800">{selectedContractorPayment.contractorName}</dd></div>
                <div><dt className="text-xs font-medium text-slate-500">Contractor reference</dt><dd className="mt-1 text-sm text-slate-800">{selectedContractorPayment.contractorReference || "—"}</dd></div>
                <div><dt className="text-xs font-medium text-slate-500">Invoice reference</dt><dd className="mt-1 text-sm text-slate-800">{selectedContractorPayment.invoiceReference || "—"}</dd></div>
                <div><dt className="text-xs font-medium text-slate-500">External invoice reference</dt><dd className="mt-1 text-sm text-slate-800">{selectedContractorPayment.externalInvoiceReference || "None returned"}</dd></div>
                <div><dt className="text-xs font-medium text-slate-500">Amount</dt><dd className="mt-1 text-sm font-semibold text-slate-800">{formatMoney(selectedContractorPayment.amount, selectedContractorPayment.currency)}</dd></div>
                <div><dt className="text-xs font-medium text-slate-500">Payment status</dt><dd className="mt-1"><StatusBadge status={selectedContractorPayment.paymentStatus} /></dd></div>
                <div><dt className="text-xs font-medium text-slate-500">Synchronization status</dt><dd className="mt-1"><StatusBadge status={selectedContractorPayment.invoiceSyncStatus} />{selectedContractorPayment.invoiceSyncMode && <span className="ml-2 text-xs text-slate-500">{selectedContractorPayment.invoiceSyncMode}</span>}</dd></div>
                <div><dt className="text-xs font-medium text-slate-500">Last synchronization attempt</dt><dd className="mt-1 text-sm text-slate-800">{selectedContractorPayment.lastSynchronizedAt ? new Date(selectedContractorPayment.lastSynchronizedAt).toLocaleString() : "Not attempted"}</dd></div>
                <div><dt className="text-xs font-medium text-slate-500">Created</dt><dd className="mt-1 text-sm text-slate-800">{selectedContractorPayment.createdAt ? new Date(selectedContractorPayment.createdAt).toLocaleString() : "—"}</dd></div>
                <div className="sm:col-span-2"><dt className="text-xs font-medium text-slate-500">Description</dt><dd className="mt-1 whitespace-pre-wrap text-sm text-slate-800">{selectedContractorPayment.description || "—"}</dd></div>
                {selectedContractorPayment.lastSyncError && <div className="sm:col-span-2"><dt className="text-xs font-medium text-rose-600">Synchronization error</dt><dd className="mt-1 text-sm text-rose-700">{selectedContractorPayment.lastSyncError}</dd></div>}
              </dl>
              {selectedContractorPayment.invoiceSyncStatus === "NOT_SYNCED" && (
                <div className="flex justify-end border-t border-slate-100 pt-4">
                  <Button onClick={() => void synchronizeContractorPayment(selectedContractorPayment)} disabled={syncingPaymentId === selectedContractorPayment.id} className="rounded-xl bg-indigo-600 text-white hover:bg-indigo-700">
                    {syncingPaymentId === selectedContractorPayment.id ? <LoaderCircle className="mr-2 size-4 animate-spin" /> : <RefreshCw className="mr-2 size-4" />}
                    Simulate sandbox sync
                  </Button>
                </div>
              )}
            </>
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={contractorDialogOpen} onOpenChange={setContractorDialogOpen}>
        <DialogContent className="max-h-[90vh] overflow-y-auto rounded-2xl bg-white sm:max-w-xl">
          <DialogHeader>
            <DialogTitle className="text-xl font-bold text-slate-900">{editingContractorId == null ? "Create contractor payment" : "Edit contractor payment"}</DialogTitle>
            <DialogDescription>Record payment and invoice tracking details. Payment status is maintained separately from invoice synchronization.</DialogDescription>
          </DialogHeader>
          <form onSubmit={(event) => void submitContractorPayment(event)} className="space-y-4">
            <Field label="Contractor name *" error={contractorErrors.contractorName}>
              <Input value={contractorForm.contractorName} onChange={(event) => setContractorForm({ ...contractorForm, contractorName: event.target.value })} maxLength={150} className={INPUT_CLASS} />
            </Field>
            <Field label="Contractor ID/reference" error={contractorErrors.contractorReference}>
              <Input value={contractorForm.contractorReference} onChange={(event) => setContractorForm({ ...contractorForm, contractorReference: event.target.value })} maxLength={100} className={INPUT_CLASS} />
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Invoice reference" error={contractorErrors.invoiceReference}>
                <Input value={contractorForm.invoiceReference} onChange={(event) => setContractorForm({ ...contractorForm, invoiceReference: event.target.value })} maxLength={100} placeholder="Invoice number" className={INPUT_CLASS} />
              </Field>
              <Field label="Payment amount *" error={contractorErrors.amount}>
                <Input type="number" min="0" step="0.01" value={contractorForm.amount} onChange={(event) => setContractorForm({ ...contractorForm, amount: event.target.value })} className={INPUT_CLASS} />
              </Field>
              <Field label="Payment date *" error={contractorErrors.paymentDate}>
                <Input type="date" value={contractorForm.paymentDate} onChange={(event) => setContractorForm({ ...contractorForm, paymentDate: event.target.value })} className={INPUT_CLASS} />
              </Field>
              <Field label="Currency *" error={contractorErrors.currency}>
                <Input value={contractorForm.currency} onChange={(event) => setContractorForm({ ...contractorForm, currency: event.target.value.toUpperCase().slice(0, 3) })} maxLength={3} className={INPUT_CLASS} />
              </Field>
              <Field label="Payment status">
                <select value={contractorForm.paymentStatus} onChange={(event) => setContractorForm({ ...contractorForm, paymentStatus: event.target.value as ContractorPaymentStatus })} className="h-10 w-full rounded-xl border border-slate-200 bg-white px-3 text-sm">
                  <option value="PENDING">Pending</option><option value="PAID">Paid</option><option value="FAILED">Failed</option>
                </select>
              </Field>
            </div>
            <Field label="Description" error={contractorErrors.description}>
              <Input value={contractorForm.description} onChange={(event) => setContractorForm({ ...contractorForm, description: event.target.value })} maxLength={1000} placeholder="Optional payment notes" className={INPUT_CLASS} />
            </Field>
            <div className="flex flex-col-reverse gap-2 border-t border-slate-100 pt-4 sm:flex-row sm:justify-end">
              <Button type="button" variant="outline" onClick={() => setContractorDialogOpen(false)} className="rounded-xl">Cancel</Button>
              <Button type="submit" disabled={mutating} className="rounded-xl bg-indigo-600 text-white hover:bg-indigo-700">
                {mutating && <LoaderCircle className="mr-2 size-4 animate-spin" />}{editingContractorId == null ? "Create payment" : "Save payment"}
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
