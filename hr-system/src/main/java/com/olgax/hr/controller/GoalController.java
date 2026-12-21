package com.olgax.hr.controller;

import com.olgax.hr.model.Goal;
import com.olgax.hr.service.GoalService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
public class GoalController {

    private final GoalService goalService;

    public GoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @GetMapping("/employees/{employeeId}/goals")
    public ResponseEntity<List<Goal>> getEmployeeGoals(@PathVariable Long employeeId) {
        return ResponseEntity.ok(goalService.getGoalsByEmployee(employeeId));
    }

    @PostMapping("/employees/{employeeId}/goals")
    public ResponseEntity<Goal> createGoal(
            @PathVariable Long employeeId,
            @RequestBody Goal goalRequest
    ) {
        Goal created = goalService.createGoal(employeeId, goalRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/goals/{goalId}/progress")
    public ResponseEntity<Goal> updateProgress(
            @PathVariable Long goalId,
            @RequestBody Map<String, Integer> body
    ) {
        int progress = body.getOrDefault("progress", 0);
        return ResponseEntity.ok(goalService.updateProgress(goalId, progress));
    }

    @DeleteMapping("/goals/{goalId}")
    public ResponseEntity<Void> deleteGoal(@PathVariable Long goalId) {
        goalService.deleteGoal(goalId);
        return ResponseEntity.noContent().build();
    }
}
