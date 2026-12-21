package com.olgax.hr.service;

import com.olgax.hr.model.Employee;
import com.olgax.hr.model.OnboardingTask;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.OnboardingTaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OnboardingWorkflowService {

    @Autowired
    private OnboardingTaskRepository taskRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    public List<OnboardingTask> getTasksForEmployee(Long employeeId) {
        return taskRepository.findByEmployeeId(employeeId);
    }

    public OnboardingTask addTask(Long employeeId, OnboardingTask taskRequest) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found with id: " + employeeId));

        taskRequest.setEmployee(employee);
        if (taskRequest.getStatus() == null || taskRequest.getStatus().isBlank()) {
            taskRequest.setStatus("PENDING");
        }
        if ("COMPLETED".equalsIgnoreCase(taskRequest.getStatus()) && taskRequest.getCompletedAt() == null) {
            taskRequest.setCompletedAt(LocalDateTime.now());
        }
        return taskRepository.save(taskRequest);
    }

    public List<OnboardingTask> initializeDefaultChecklist(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found with id: " + employeeId));

        List<OnboardingTask> existing = taskRepository.findByEmployeeId(employeeId);
        if (!existing.isEmpty()) {
            return existing;
        }

        LocalDate today = LocalDate.now();
        List<OnboardingTask> defaults = List.of(
                buildTask(employee, "Complete HR & Personal Details", "Verify contact info, emergency contacts, and tax/bank details", today.plusDays(3)),
                buildTask(employee, "Sign Employment Contract & NDA", "Review and sign offer letter, contract, and confidentiality agreement", today.plusDays(5)),
                buildTask(employee, "Provision Workstation & Accounts", "Set up laptop, email, GitHub/workspace access, and security policies", today.plusDays(7)),
                buildTask(employee, "Team & Role Orientation", "Meet manager/team, review role expectations, and set initial goals", today.plusDays(14))
        );

        return taskRepository.saveAll(defaults);
    }

    public OnboardingTask updateTaskStatus(Long taskId, String status) {
        OnboardingTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Onboarding task not found with id: " + taskId));

        String normalizedStatus = status.toUpperCase();
        task.setStatus(normalizedStatus);

        if ("COMPLETED".equals(normalizedStatus)) {
            task.setCompletedAt(LocalDateTime.now());
        } else {
            task.setCompletedAt(null);
        }

        return taskRepository.save(task);
    }

    public void deleteTask(Long taskId) {
        OnboardingTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Onboarding task not found with id: " + taskId));
        taskRepository.delete(task);
    }

    private OnboardingTask buildTask(Employee employee, String title, String description, LocalDate dueDate) {
        OnboardingTask task = new OnboardingTask();
        task.setEmployee(employee);
        task.setTitle(title);
        task.setDescription(description);
        task.setStatus("PENDING");
        task.setDueDate(dueDate);
        return task;
    }
}
