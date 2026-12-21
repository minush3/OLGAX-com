package com.olgax.hr.controller;

import com.olgax.hr.model.OnboardingTask;
import com.olgax.hr.service.OnboardingWorkflowService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
public class OnboardingController {

    @Autowired
    private OnboardingWorkflowService workflowService;

    @GetMapping("/employees/{employeeId}/onboarding-tasks")
    public List<OnboardingTask> getTasks(@PathVariable Long employeeId) {
        return workflowService.getTasksForEmployee(employeeId);
    }

    @PostMapping("/employees/{employeeId}/onboarding-tasks")
    public ResponseEntity<OnboardingTask> addTask(
            @PathVariable Long employeeId,
            @RequestBody OnboardingTask task) {
        return ResponseEntity.ok(workflowService.addTask(employeeId, task));
    }

    @PostMapping("/employees/{employeeId}/onboarding-tasks/default-checklist")
    public ResponseEntity<List<OnboardingTask>> initializeChecklist(@PathVariable Long employeeId) {
        return ResponseEntity.ok(workflowService.initializeDefaultChecklist(employeeId));
    }

    @PatchMapping("/onboarding-tasks/{taskId}/status")
    public ResponseEntity<OnboardingTask> updateStatus(
            @PathVariable Long taskId,
            @RequestBody Map<String, String> payload) {
        String status = payload.getOrDefault("status", "COMPLETED");
        return ResponseEntity.ok(workflowService.updateTaskStatus(taskId, status));
    }

    @DeleteMapping("/onboarding-tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long taskId) {
        workflowService.deleteTask(taskId);
        return ResponseEntity.noContent().build();
    }
}
