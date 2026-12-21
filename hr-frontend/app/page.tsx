"use client";

import { useEffect, useState } from "react";
import {
  Table, TableBody, TableCell, TableHead, TableHeader, TableRow,
} from "@/components/ui/table";
import {
  Dialog, DialogContent, DialogHeader, DialogTitle, DialogTrigger,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Pencil, Trash2, Search, Eye, Plus } from "lucide-react";

interface EmploymentHistory {
  id: number;
  jobTitle: string;
  departmentName: string;
  startDate: string;
  endDate: string;
  notes: string;
}

interface EmployeeDocument {
  id: number;
  fileName: string;
  fileType: string;
  documentCategory: string;
  uploadedAt: string;
}

interface OnboardingTask {
  id: number;
  title: string;
  description: string;
  status: string; // PENDING, IN_PROGRESS, COMPLETED
  dueDate: string;
  completedAt: string | null;
}

interface Employee {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
}

export default function Home() {
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [loading, setLoading] = useState(true);
  const [searchQuery, setSearchQuery] = useState("");
  
  // Modal & Form State
  const [isOpen, setIsOpen] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [formData, setFormData] = useState({ firstName: "", lastName: "", email: "" });

  // Profile View & History State
  const [viewEmployee, setViewEmployee] = useState<Employee | null>(null);
  const [isViewOpen, setIsViewOpen] = useState(false);
  const [employmentHistory, setEmploymentHistory] = useState<EmploymentHistory[]>([]);
  
  // New History Form State
  const [historyForm, setHistoryForm] = useState({ jobTitle: "", departmentName: "", startDate: "", endDate: "", notes: "" });
  const [isAddingHistory, setIsAddingHistory] = useState(false);

  // Document Management State
  const [documents, setDocuments] = useState<EmployeeDocument[]>([]);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [docCategory, setDocCategory] = useState("CONTRACT");
  const [uploadingDoc, setUploadingDoc] = useState(false);

  // Onboarding Workflow State
  const [onboardingTasks, setOnboardingTasks] = useState<OnboardingTask[]>([]);
  const [newTaskTitle, setNewTaskTitle] = useState("");
  const [newTaskDueDate, setNewTaskDueDate] = useState("");
  const [isAddingTask, setIsAddingTask] = useState(false);

  const fetchEmployees = async () => {
    try {
      const res = await fetch("http://127.0.0.1:8080/api/v1/employees");
      if (res.ok) {
        const data = await res.json();
        setEmployees(data);
      }
    } catch (error) {
      console.error("Failed to fetch employees:", error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchEmployees();
  }, []);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const url = editingId 
        ? `http://127.0.0.1:8080/api/v1/employees/${editingId}`
        : "http://127.0.0.1:8080/api/v1/employees";
      
      const method = editingId ? "PUT" : "POST";

      const res = await fetch(url, {
        method: method,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(formData),
      });
      
      if (res.ok) {
        setIsOpen(false); 
        setEditingId(null);
        setFormData({ firstName: "", lastName: "", email: "" }); 
        fetchEmployees(); 
      }
    } catch (error) {
      console.error("Failed to save employee:", error);
    }
  };

  const handleEditClick = (employee: Employee) => {
    setEditingId(employee.id);
    setFormData({ firstName: employee.firstName, lastName: employee.lastName, email: employee.email });
    setIsOpen(true);
  };

  const handleViewClick = async (employee: Employee) => {
    setViewEmployee(employee);
    setIsViewOpen(true);
    setIsAddingHistory(false);
    setIsAddingTask(false);
    setSelectedFile(null);

    // Fetch employment history for this employee
    try {
      const res = await fetch(`http://127.0.0.1:8080/api/v1/employees/${employee.id}/history`);
      if (res.ok) {
        const data = await res.json();
        setEmploymentHistory(data);
      }
    } catch (error) {
      console.error("Failed to fetch employment history:", error);
    }

    // Fetch documents for this employee
    try {
      const docRes = await fetch(`http://127.0.0.1:8080/api/v1/employees/${employee.id}/documents`);
      if (docRes.ok) {
        const docData = await docRes.json();
        setDocuments(docData);
      }
    } catch (error) {
      console.error("Failed to fetch employee documents:", error);
    }

    // Fetch onboarding tasks for this employee
    try {
      const taskRes = await fetch(`http://127.0.0.1:8080/api/v1/employees/${employee.id}/onboarding-tasks`);
      if (taskRes.ok) {
        const taskData = await taskRes.json();
        setOnboardingTasks(taskData);
      }
    } catch (error) {
      console.error("Failed to fetch onboarding tasks:", error);
    }
  };

  const handleAddHistory = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!viewEmployee) return;

    try {
      const res = await fetch(`http://127.0.0.1:8080/api/v1/employees/${viewEmployee.id}/history`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(historyForm),
      });
      if (res.ok) {
        setHistoryForm({ jobTitle: "", departmentName: "", startDate: "", endDate: "", notes: "" });
        setIsAddingHistory(false);
        // Refresh history
        const histRes = await fetch(`http://127.0.0.1:8080/api/v1/employees/${viewEmployee.id}/history`);
        if (histRes.ok) setEmploymentHistory(await histRes.json());
      }
    } catch (error) {
      console.error("Failed to add history:", error);
    }
  };

  const handleUploadDocument = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!viewEmployee || !selectedFile) return;

    setUploadingDoc(true);
    try {
      const formDataObj = new FormData();
      formDataObj.append("file", selectedFile);
      formDataObj.append("category", docCategory);

      const res = await fetch(
        `http://127.0.0.1:8080/api/v1/employees/${viewEmployee.id}/documents`,
        { method: "POST", body: formDataObj }
      );

      if (res.ok) {
        setSelectedFile(null);
        const docRes = await fetch(
          `http://127.0.0.1:8080/api/v1/employees/${viewEmployee.id}/documents`
        );
        if (docRes.ok) {
          setDocuments(await docRes.json());
        }
      }
    } catch (error) {
      console.error("Failed to upload document:", error);
    } finally {
      setUploadingDoc(false);
    }
  };

  const handleDeleteDocument = async (docId: number) => {
    if (!viewEmployee) return;
    try {
      const res = await fetch(`http://127.0.0.1:8080/api/v1/documents/${docId}`, {
        method: "DELETE",
      });
      if (res.ok) {
        setDocuments((prev) => prev.filter((doc) => doc.id !== docId));
      }
    } catch (error) {
      console.error("Failed to delete document:", error);
    }
  };

  const refreshOnboardingTasks = async (employeeId: number) => {
    const res = await fetch(`http://127.0.0.1:8080/api/v1/employees/${employeeId}/onboarding-tasks`);
    if (res.ok) {
      setOnboardingTasks(await res.json());
    }
  };

  const handleInitDefaultChecklist = async () => {
    if (!viewEmployee) return;
    try {
      const res = await fetch(
        `http://127.0.0.1:8080/api/v1/employees/${viewEmployee.id}/onboarding-tasks/default-checklist`,
        { method: "POST" }
      );
      if (res.ok) {
        setOnboardingTasks(await res.json());
      }
    } catch (error) {
      console.error("Failed to initialize default checklist:", error);
    }
  };

  const handleAddOnboardingTask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!viewEmployee || !newTaskTitle.trim()) return;
    try {
      const res = await fetch(`http://127.0.0.1:8080/api/v1/employees/${viewEmployee.id}/onboarding-tasks`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          title: newTaskTitle.trim(),
          status: "PENDING",
          dueDate: newTaskDueDate || null,
        }),
      });
      if (res.ok) {
        setNewTaskTitle("");
        setNewTaskDueDate("");
        setIsAddingTask(false);
        await refreshOnboardingTasks(viewEmployee.id);
      }
    } catch (error) {
      console.error("Failed to add onboarding task:", error);
    }
  };

  const handleToggleTaskStatus = async (task: OnboardingTask) => {
    if (!viewEmployee) return;
    const nextStatus = task.status === "COMPLETED" ? "PENDING" : "COMPLETED";
    try {
      const res = await fetch(`http://127.0.0.1:8080/api/v1/onboarding-tasks/${task.id}/status`, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ status: nextStatus }),
      });
      if (res.ok) {
        await refreshOnboardingTasks(viewEmployee.id);
      }
    } catch (error) {
      console.error("Failed to update task status:", error);
    }
  };

  const handleDeleteTask = async (taskId: number) => {
    if (!viewEmployee) return;
    try {
      const res = await fetch(`http://127.0.0.1:8080/api/v1/onboarding-tasks/${taskId}`, {
        method: "DELETE",
      });
      if (res.ok) {
        setOnboardingTasks((prev) => prev.filter((t) => t.id !== taskId));
      }
    } catch (error) {
      console.error("Failed to delete onboarding task:", error);
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm("Are you sure you want to delete this employee?")) return;
    try {
      const res = await fetch(`http://127.0.0.1:8080/api/v1/employees/${id}`, {
        method: "DELETE",
      });
      if (res.ok) {
        fetchEmployees();
      }
    } catch (error) {
      console.error("Failed to delete employee:", error);
    }
  };

  const filteredEmployees = employees.filter((emp) => 
    emp.firstName.toLowerCase().includes(searchQuery.toLowerCase()) ||
    emp.lastName.toLowerCase().includes(searchQuery.toLowerCase()) ||
    emp.email.toLowerCase().includes(searchQuery.toLowerCase())
  );

  return (
    <div className="p-8">
      {/* Page Header */}
      <div className="flex justify-between items-center mb-8">
        <div>
          <h1 className="text-3xl font-bold text-slate-900">Employees</h1>
          <p className="mt-2 text-slate-600">Manage your team members and their records.</p>
        </div>
        
        {/* Add Employee Modal */}
        <Dialog open={isOpen} onOpenChange={(open) => {
          setIsOpen(open);
          if (!open) {
            setEditingId(null);
            setFormData({ firstName: "", lastName: "", email: "" });
          }
        }}>
          <DialogTrigger className="bg-indigo-600 text-white px-4 py-2 rounded-md font-medium hover:bg-indigo-700 transition-colors shadow-sm">
            + Add Employee
          </DialogTrigger>
          <DialogContent className="sm:max-w-[425px] bg-white">
            <DialogHeader>
              <DialogTitle>{editingId ? "Edit Employee" : "Add New Employee"}</DialogTitle>
            </DialogHeader>
            <form onSubmit={handleSubmit} className="space-y-4 mt-4">
              <div className="space-y-2">
                <label className="text-sm font-medium">First Name</label>
                <Input 
                  required 
                  value={formData.firstName}
                  onChange={(e) => setFormData({...formData, firstName: e.target.value})}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">Last Name</label>
                <Input 
                  required 
                  value={formData.lastName}
                  onChange={(e) => setFormData({...formData, lastName: e.target.value})}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">Email</label>
                <Input 
                  type="email" 
                  required 
                  value={formData.email}
                  onChange={(e) => setFormData({...formData, email: e.target.value})}
                />
              </div>
              <button type="submit" className="w-full bg-indigo-600 text-white px-4 py-2 rounded-md font-medium hover:bg-indigo-700 mt-4">
                {editingId ? "Update Employee" : "Save Employee"}
              </button>
            </form>
          </DialogContent>
        </Dialog>
      </div>

      {/* Search Bar Filter */}
      <div className="flex items-center mb-6 relative max-w-sm">
        <Search className="w-4 h-4 absolute left-3 text-slate-400" />
        <Input 
          placeholder="Search employees by name or email..." 
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          className="pl-9 bg-white"
        />
      </div>

      {/* Data Table */}
      <div className="border rounded-md bg-white shadow-sm">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead className="w-[100px]">ID</TableHead>
              <TableHead>First Name</TableHead>
              <TableHead>Last Name</TableHead>
              <TableHead>Email</TableHead>
              <TableHead className="text-right">Actions</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow><TableCell colSpan={5} className="text-center py-8 text-slate-500">Loading employees...</TableCell></TableRow>
            ) : filteredEmployees.length === 0 ? (
              <TableRow><TableCell colSpan={5} className="text-center py-8 text-slate-500">No matching employees found.</TableCell></TableRow>
            ) : (
              filteredEmployees.map((emp) => (
                <TableRow key={emp.id}>
                  <TableCell className="font-medium">{emp.id}</TableCell>
                  <TableCell>{emp.firstName}</TableCell>
                  <TableCell>{emp.lastName}</TableCell>
                  <TableCell>{emp.email}</TableCell>
                  <TableCell className="text-right space-x-1">
                    <button 
                      onClick={() => handleViewClick(emp)}
                      className="p-1 hover:bg-slate-100 rounded text-slate-600 hover:text-blue-600 transition-colors"
                      title="View Profile"
                    >
                      <Eye className="w-4 h-4 inline" />
                    </button>
                    <button 
                      onClick={() => handleEditClick(emp)}
                      className="p-1 hover:bg-slate-100 rounded text-slate-600 hover:text-indigo-600 transition-colors"
                      title="Edit"
                    >
                      <Pencil className="w-4 h-4 inline" />
                    </button>
                    <button 
                      onClick={() => handleDelete(emp.id)}
                      className="p-1 hover:bg-red-50 rounded text-slate-600 hover:text-red-600 transition-colors"
                      title="Delete"
                    >
                      <Trash2 className="w-4 h-4 inline" />
                    </button>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </div>

      {/* View Employee Profile & Employment History Modal */}
      <Dialog open={isViewOpen} onOpenChange={setIsViewOpen}>
        <DialogContent className="sm:max-w-[600px] bg-white max-h-[85vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>Employee Profile & History</DialogTitle>
          </DialogHeader>
          {viewEmployee && (
            <div className="space-y-6 mt-4">
              <div className="p-4 bg-slate-50 rounded-lg border space-y-3">
                <div>
                  <span className="text-xs font-semibold text-slate-400 uppercase">Employee ID</span>
                  <p className="text-lg font-medium text-slate-900">#{viewEmployee.id}</p>
                </div>
                <div>
                  <span className="text-xs font-semibold text-slate-400 uppercase">Full Name</span>
                  <p className="text-base font-medium text-slate-900">{viewEmployee.firstName} {viewEmployee.lastName}</p>
                </div>
                <div>
                  <span className="text-xs font-semibold text-slate-400 uppercase">Email Address</span>
                  <p className="text-base text-slate-700">{viewEmployee.email}</p>
                </div>
              </div>

              {/* Employment History Section */}
              <div className="space-y-3">
                <div className="flex justify-between items-center">
                  <h3 className="text-md font-semibold text-slate-900">Employment History Timeline</h3>
                  <button 
                    onClick={() => setIsAddingHistory(!isAddingHistory)}
                    className="text-xs bg-indigo-50 text-indigo-600 hover:bg-indigo-100 px-3 py-1.5 rounded font-medium transition-colors"
                  >
                    {isAddingHistory ? "Cancel" : "+ Add History"}
                  </button>
                </div>

                {/* Add History Form */}
                {isAddingHistory && (
                  <form onSubmit={handleAddHistory} className="p-4 bg-indigo-50/50 rounded-lg border border-indigo-100 space-y-3">
                    <div>
                      <label className="text-xs font-medium">Job Title</label>
                      <Input required value={historyForm.jobTitle} onChange={(e) => setHistoryForm({...historyForm, jobTitle: e.target.value})} placeholder="e.g., Senior Developer" />
                    </div>
                    <div>
                      <label className="text-xs font-medium">Department</label>
                      <Input value={historyForm.departmentName} onChange={(e) => setHistoryForm({...historyForm, departmentName: e.target.value})} placeholder="e.g., Engineering" />
                    </div>
                    <div className="grid grid-cols-2 gap-2">
                      <div>
                        <label className="text-xs font-medium">Start Date</label>
                        <Input type="date" value={historyForm.startDate} onChange={(e) => setHistoryForm({...historyForm, startDate: e.target.value})} />
                      </div>
                      <div>
                        <label className="text-xs font-medium">End Date</label>
                        <Input type="date" value={historyForm.endDate} onChange={(e) => setHistoryForm({...historyForm, endDate: e.target.value})} />
                      </div>
                    </div>
                    <div>
                      <label className="text-xs font-medium">Notes</label>
                      <Input value={historyForm.notes} onChange={(e) => setHistoryForm({...historyForm, notes: e.target.value})} placeholder="Promotion, transfer details..." />
                    </div>
                    <button type="submit" className="w-full bg-indigo-600 text-white py-1.5 rounded text-sm font-medium hover:bg-indigo-700">
                      Save History Record
                    </button>
                  </form>
                )}

                {/* History List */}
                {employmentHistory.length === 0 ? (
                  <p className="text-sm text-slate-500 italic py-2">No employment history records added yet.</p>
                ) : (
                  <div className="space-y-2">
                    {employmentHistory.map((hist) => (
                      <div key={hist.id} className="p-3 bg-white rounded-lg border border-slate-200 shadow-sm space-y-1">
                        <div className="flex justify-between items-center">
                          <p className="font-medium text-slate-900 text-sm">{hist.jobTitle}</p>
                          <span className="text-xs text-slate-500">{hist.startDate || "N/A"} → {hist.endDate || "Present"}</span>
                        </div>
                        <p className="text-xs text-indigo-600 font-medium">{hist.departmentName || "General"}</p>
                        {hist.notes && <p className="text-xs text-slate-600 mt-1">{hist.notes}</p>}
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* Employee Documents Section */}
              <div className="space-y-3 border-t pt-4">
                <h3 className="text-md font-semibold text-slate-900">Employee Documents</h3>

                <form onSubmit={handleUploadDocument} className="space-y-2 p-3 bg-slate-50 rounded-lg border">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    <select
                      value={docCategory}
                      onChange={(e) => setDocCategory(e.target.value)}
                      className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm"
                    >
                      <option value="CONTRACT">Contract</option>
                      <option value="RESUME">Resume</option>
                      <option value="ID_PROOF">ID Proof</option>
                      <option value="GENERAL">General</option>
                    </select>
                    <Input
                      type="file"
                      required
                      onChange={(e) => setSelectedFile(e.target.files?.[0] || null)}
                      className="bg-white text-xs"
                    />
                  </div>
                  <button
                    type="submit"
                    disabled={uploadingDoc}
                    className="w-full bg-indigo-600 text-white py-1.5 rounded text-sm font-medium hover:bg-indigo-700 disabled:opacity-50"
                  >
                    {uploadingDoc ? "Uploading..." : "Upload Document"}
                  </button>
                </form>

                {documents.length === 0 ? (
                  <p className="text-sm text-slate-500 italic">No documents uploaded yet.</p>
                ) : (
                  <div className="space-y-2">
                    {documents.map((doc) => (
                      <div
                        key={doc.id}
                        className="flex items-center justify-between p-2.5 bg-white rounded-lg border text-sm"
                      >
                        <div>
                          <p className="font-medium text-slate-900">{doc.fileName}</p>
                          <p className="text-xs text-slate-500">{doc.documentCategory}</p>
                        </div>
                        <div className="flex items-center gap-3">
                          <a
                            href={`http://127.0.0.1:8080/api/v1/documents/${doc.id}/download`}
                            className="text-xs font-medium text-indigo-600 hover:underline"
                          >
                            Download
                          </a>
                          <button
                            type="button"
                            onClick={() => handleDeleteDocument(doc.id)}
                            className="text-xs font-medium text-red-600 hover:underline"
                          >
                            Delete
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* Onboarding Workflow Section */}
              <div className="space-y-3 border-t pt-4">
                <div className="flex justify-between items-center">
                  <h3 className="text-md font-semibold text-slate-900">Onboarding Checklist</h3>
                  <div className="flex items-center gap-2">
                    {onboardingTasks.length === 0 && (
                      <button
                        type="button"
                        onClick={handleInitDefaultChecklist}
                        className="text-xs bg-emerald-50 text-emerald-700 hover:bg-emerald-100 px-3 py-1.5 rounded font-medium transition-colors"
                      >
                        Load Default Tasks
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => setIsAddingTask(!isAddingTask)}
                      className="text-xs bg-indigo-50 text-indigo-600 hover:bg-indigo-100 px-3 py-1.5 rounded font-medium transition-colors"
                    >
                      {isAddingTask ? "Cancel" : "+ Add Task"}
                    </button>
                  </div>
                </div>

                {/* Progress Summary */}
                {onboardingTasks.length > 0 && (() => {
                  const completedCount = onboardingTasks.filter((t) => t.status === "COMPLETED").length;
                  const percentage = Math.round((completedCount / onboardingTasks.length) * 100);
                  return (
                    <div className="space-y-1.5 bg-slate-50 p-3 rounded-lg border">
                      <div className="flex justify-between text-xs font-medium text-slate-700">
                        <span>Progress ({completedCount} of {onboardingTasks.length} completed)</span>
                        <span>{percentage}%</span>
                      </div>
                      <div className="w-full bg-slate-200 rounded-full h-2 overflow-hidden">
                        <div
                          className="bg-indigo-600 h-2 transition-all duration-300"
                          style={{ width: `${percentage}%` }}
                        />
                      </div>
                    </div>
                  );
                })()}

                {/* Add Custom Task Form */}
                {isAddingTask && (
                  <form onSubmit={handleAddOnboardingTask} className="p-3 bg-indigo-50/50 rounded-lg border border-indigo-100 space-y-2">
                    <div>
                      <label className="text-xs font-medium">Task Title</label>
                      <Input
                        required
                        value={newTaskTitle}
                        onChange={(e) => setNewTaskTitle(e.target.value)}
                        placeholder="e.g., Complete IT security training"
                      />
                    </div>
                    <div>
                      <label className="text-xs font-medium">Due Date (Optional)</label>
                      <Input
                        type="date"
                        value={newTaskDueDate}
                        onChange={(e) => setNewTaskDueDate(e.target.value)}
                      />
                    </div>
                    <button
                      type="submit"
                      className="w-full bg-indigo-600 text-white py-1.5 rounded text-sm font-medium hover:bg-indigo-700"
                    >
                      Save Onboarding Task
                    </button>
                  </form>
                )}

                {/* Onboarding Task List */}
                {onboardingTasks.length === 0 ? (
                  <p className="text-sm text-slate-500 italic">No onboarding tasks assigned yet.</p>
                ) : (
                  <div className="space-y-2">
                    {onboardingTasks.map((task) => {
                      const isDone = task.status === "COMPLETED";
                      return (
                        <div
                          key={task.id}
                          className="flex items-center justify-between p-2.5 bg-white rounded-lg border text-sm"
                        >
                          <label className="flex items-start gap-2.5 cursor-pointer flex-1">
                            <input
                              type="checkbox"
                              checked={isDone}
                              onChange={() => handleToggleTaskStatus(task)}
                              className="mt-1 h-4 w-4 rounded border-slate-300 text-indigo-600"
                            />
                            <div>
                              <p className={`font-medium ${isDone ? "line-through text-slate-400" : "text-slate-900"}`}>
                                {task.title}
                              </p>
                              <p className="text-xs text-slate-500">
                                Status: {task.status}
                                {task.dueDate ? ` • Due: ${task.dueDate}` : ""}
                              </p>
                            </div>
                          </label>
                          <button
                            type="button"
                            onClick={() => handleDeleteTask(task.id)}
                            className="text-xs font-medium text-red-600 hover:underline ml-2"
                          >
                            Delete
                          </button>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>

              <button 
                onClick={() => setIsViewOpen(false)}
                className="w-full bg-slate-900 text-white px-4 py-2 rounded-md font-medium hover:bg-slate-800 transition-colors"
              >
                Close Profile
              </button>
            </div>
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}
