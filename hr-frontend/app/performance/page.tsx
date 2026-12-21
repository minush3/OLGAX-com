"use client";

import { useEffect, useState } from "react";

interface Employee {
  id: number;
  firstName: string;
  lastName: string;
}

interface ReviewCycle {
  id: number;
  name: string;
  startDate?: string;
  endDate?: string;
  status: string;
}

interface Goal {
  id: number;
  title: string;
  description?: string;
  progress: number;
  status: string;
  dueDate?: string;
}

interface Appraisal {
  id: number;
  reviewCycle: ReviewCycle;
  selfReview: string;
  managerReview?: string;
  rating?: number;
  status: string;
}

const API = "http://127.0.0.1:8080/api/v1";

export default function PerformancePage() {
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [selectedEmployeeId, setSelectedEmployeeId] = useState<number | "">("");
  const [cycles, setCycles] = useState<ReviewCycle[]>([]);
  const [goals, setGoals] = useState<Goal[]>([]);
  const [cycleName, setCycleName] = useState("");
  const [goalTitle, setGoalTitle] = useState("");
  const [appraisals, setAppraisals] = useState<Appraisal[]>([]);
  const [selectedCycleId, setSelectedCycleId] = useState<number | "">("");
  const [selfReviewText, setSelfReviewText] = useState("");
  const [managerReviews, setManagerReviews] = useState<Record<number, string>>({});
  const [ratings, setRatings] = useState<Record<number, number>>({});

  useEffect(() => {
    fetch(`${API}/employees`)
      .then((r) => (r.ok ? r.json() : []))
      .then((data: Employee[]) => {
        setEmployees(data);
        if (data.length > 0) setSelectedEmployeeId(data[0].id);
      })
      .catch(() => {});

    loadCycles();
  }, []);

  useEffect(() => {
    if (selectedEmployeeId !== "") {
      loadGoals(Number(selectedEmployeeId));
      loadAppraisals(Number(selectedEmployeeId));
    }
  }, [selectedEmployeeId]);

  const loadCycles = async () => {
    const res = await fetch(`${API}/review-cycles`);
    if (res.ok) setCycles(await res.json());
  };

  const loadGoals = async (empId: number) => {
    const res = await fetch(`${API}/employees/${empId}/goals`);
    if (res.ok) setGoals(await res.json());
  };

  const loadAppraisals = async (empId: number) => {
    const res = await fetch(`${API}/employees/${empId}/appraisals`);
    if (res.ok) setAppraisals(await res.json());
  };

  const handleAddCycle = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!cycleName.trim()) return;
    const res = await fetch(`${API}/review-cycles`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name: cycleName.trim(), status: "ACTIVE" }),
    });
    if (res.ok) {
      setCycleName("");
      await loadCycles();
    }
  };

  const handleAddGoal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!goalTitle.trim() || selectedEmployeeId === "") return;
    const res = await fetch(`${API}/employees/${selectedEmployeeId}/goals`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ title: goalTitle.trim(), progress: 0 }),
    });
    if (res.ok) {
      setGoalTitle("");
      await loadGoals(Number(selectedEmployeeId));
    }
  };

  const handleProgress = async (goalId: number, progress: number) => {
    const res = await fetch(`${API}/goals/${goalId}/progress`, {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ progress }),
    });
    if (res.ok && selectedEmployeeId !== "") {
      await loadGoals(Number(selectedEmployeeId));
    }
  };

  const handleAddAppraisal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (selectedEmployeeId === "" || selectedCycleId === "") return;
    const res = await fetch(`${API}/employees/${selectedEmployeeId}/appraisals`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        reviewCycleId: Number(selectedCycleId),
        selfReview: selfReviewText.trim(),
      }),
    });
    if (res.ok) {
      setSelfReviewText("");
      await loadAppraisals(Number(selectedEmployeeId));
    }
  };

  const handleFinalizeAppraisal = async (appraisalId: number) => {
    if (selectedEmployeeId === "") return;
    const managerReview = (managerReviews[appraisalId] || "").trim();
    const rating = ratings[appraisalId] ?? 5;

    const res = await fetch(`${API}/appraisals/${appraisalId}/finalize`, {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ managerReview, rating }),
    });

    if (res.ok) {
      await loadAppraisals(Number(selectedEmployeeId));
    }
  };

  return (
    <div className="p-6 space-y-8 max-w-5xl">
      <h1 className="text-2xl font-bold">Performance & Growth</h1>

      <section className="space-y-3 border rounded-lg p-4">
        <h2 className="text-lg font-semibold">Review Cycles</h2>
        <form onSubmit={handleAddCycle} className="flex gap-2">
          <input
            value={cycleName}
            onChange={(e) => setCycleName(e.target.value)}
            placeholder="e.g. 2026 Annual Review"
            className="border rounded px-3 py-1.5 text-sm flex-1"
          />
          <button className="bg-slate-900 text-white px-4 py-1.5 rounded text-sm">
            Add Cycle
          </button>
        </form>
        <ul className="space-y-1 text-sm">
          {cycles.map((c) => (
            <li key={c.id} className="flex justify-between border-b py-1">
              <span>{c.name}</span>
              <span className="text-slate-500">{c.status}</span>
            </li>
          ))}
        </ul>
      </section>

      <section className="space-y-3 border rounded-lg p-4">
        <div className="flex items-center justify-between gap-4">
          <h2 className="text-lg font-semibold">Employee Goals</h2>
          <select
            value={selectedEmployeeId}
            onChange={(e) => setSelectedEmployeeId(Number(e.target.value))}
            className="border rounded px-3 py-1.5 text-sm"
          >
            {employees.map((emp) => (
              <option key={emp.id} value={emp.id}>
                {emp.firstName} {emp.lastName}
              </option>
            ))}
          </select>
        </div>

        <form onSubmit={handleAddGoal} className="flex gap-2">
          <input
            value={goalTitle}
            onChange={(e) => setGoalTitle(e.target.value)}
            placeholder="New goal title"
            className="border rounded px-3 py-1.5 text-sm flex-1"
          />
          <button className="bg-slate-900 text-white px-4 py-1.5 rounded text-sm">
            Add Goal
          </button>
        </form>

        <div className="space-y-2">
          {goals.map((g) => (
            <div key={g.id} className="border rounded p-3 space-y-2">
              <div className="flex justify-between text-sm font-medium">
                <span>{g.title}</span>
                <span>
                  {g.progress}% ({g.status})
                </span>
              </div>
              <input
                type="range"
                min={0}
                max={100}
                value={g.progress}
                onChange={(e) => handleProgress(g.id, Number(e.target.value))}
                className="w-full"
              />
            </div>
          ))}
        </div>
      </section>

      <section className="space-y-3 border rounded-lg p-4">
        <h2 className="text-lg font-semibold">Appraisals</h2>
        <form onSubmit={handleAddAppraisal} className="space-y-2">
          <select
            value={selectedCycleId}
            onChange={(e) => setSelectedCycleId(Number(e.target.value))}
            className="border rounded px-3 py-1.5 text-sm w-full"
          >
            <option value="">Select a Review Cycle</option>
            {cycles.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
          <textarea
            value={selfReviewText}
            onChange={(e) => setSelfReviewText(e.target.value)}
            placeholder="Write self-review..."
            className="border rounded px-3 py-1.5 text-sm w-full"
            rows={2}
          />
          <button className="bg-slate-900 text-white px-4 py-1.5 rounded text-sm">
            Create Appraisal
          </button>
        </form>

        <div className="space-y-2">
          {appraisals.map((a) => (
            <div key={a.id} className="border rounded p-3 text-sm space-y-1">
              <div className="flex justify-between font-medium">
                <span>{a.reviewCycle?.name}</span>
                <span className="text-slate-500">{a.status}</span>
              </div>
              <p className="text-slate-600">
                Self-Review: {a.selfReview || "—"}
              </p>
              {a.managerReview && (
                <p className="text-slate-600">
                  Manager Review: {a.managerReview} (Rating: {a.rating}/5)
                </p>
              )}
              {a.status !== "FINALIZED" && (
                <div className="pt-2 space-y-2 border-t">
                  <input
                    value={managerReviews[a.id] ?? ""}
                    onChange={(e) =>
                      setManagerReviews((prev) => ({ ...prev, [a.id]: e.target.value }))
                    }
                    placeholder="Manager feedback..."
                    className="border rounded px-3 py-1.5 text-sm w-full"
                  />
                  <div className="flex items-center gap-2">
                    <select
                      value={ratings[a.id] ?? 5}
                      onChange={(e) =>
                        setRatings((prev) => ({ ...prev, [a.id]: Number(e.target.value) }))
                      }
                      className="border rounded px-2 py-1.5 text-sm"
                    >
                      <option value={5}>5 / 5</option>
                      <option value={4}>4 / 5</option>
                      <option value={3}>3 / 5</option>
                      <option value={2}>2 / 5</option>
                      <option value={1}>1 / 5</option>
                    </select>
                    <button
                      type="button"
                      onClick={() => handleFinalizeAppraisal(a.id)}
                      className="bg-indigo-600 text-white px-3 py-1.5 rounded text-sm"
                    >
                      Finalize Appraisal
                    </button>
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
