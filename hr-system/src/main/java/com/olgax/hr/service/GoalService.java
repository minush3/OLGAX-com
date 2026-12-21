package com.olgax.hr.service;

import com.olgax.hr.model.Employee;
import com.olgax.hr.model.Goal;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.GoalRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GoalService {

    private final GoalRepository goalRepository;
    private final EmployeeRepository employeeRepository;

    public GoalService(GoalRepository goalRepository, EmployeeRepository employeeRepository) {
        this.goalRepository = goalRepository;
        this.employeeRepository = employeeRepository;
    }

    public List<Goal> getGoalsByEmployee(Long employeeId) {
        return goalRepository.findByEmployeeId(employeeId);
    }

    public Goal createGoal(Long employeeId, Goal goalRequest) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found with id: " + employeeId));

        goalRequest.setEmployee(employee);
        if (goalRequest.getProgress() < 0) goalRequest.setProgress(0);
        if (goalRequest.getProgress() > 100) goalRequest.setProgress(100);
        if (goalRequest.getProgress() == 100) {
            goalRequest.setStatus("COMPLETED");
        } else if (goalRequest.getStatus() == null || goalRequest.getStatus().isBlank()) {
            goalRequest.setStatus("IN_PROGRESS");
        }

        return goalRepository.save(goalRequest);
    }

    public Goal updateProgress(Long goalId, int progress) {
        Goal goal = goalRepository.findById(goalId)
                .orElseThrow(() -> new RuntimeException("Goal not found with id: " + goalId));

        int clamped = Math.max(0, Math.min(100, progress));
        goal.setProgress(clamped);
        goal.setStatus(clamped == 100 ? "COMPLETED" : "IN_PROGRESS");

        return goalRepository.save(goal);
    }

    public void deleteGoal(Long goalId) {
        goalRepository.deleteById(goalId);
    }
}
