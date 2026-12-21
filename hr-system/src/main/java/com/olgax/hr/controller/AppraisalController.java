package com.olgax.hr.controller;

import com.olgax.hr.model.Appraisal;
import com.olgax.hr.service.AppraisalService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
public class AppraisalController {

    private final AppraisalService appraisalService;

    public AppraisalController(AppraisalService appraisalService) {
        this.appraisalService = appraisalService;
    }

    @GetMapping("/employees/{employeeId}/appraisals")
    public ResponseEntity<List<Appraisal>> getEmployeeAppraisals(@PathVariable Long employeeId) {
        return ResponseEntity.ok(appraisalService.getAppraisalsByEmployee(employeeId));
    }

    @PostMapping("/employees/{employeeId}/appraisals")
    public ResponseEntity<Appraisal> createAppraisal(
            @PathVariable Long employeeId,
            @RequestBody Map<String, Object> body
    ) {
        Long cycleId = Long.valueOf(body.get("reviewCycleId").toString());
        String selfReview = body.getOrDefault("selfReview", "").toString();
        Appraisal created = appraisalService.createAppraisal(employeeId, cycleId, selfReview);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/appraisals/{appraisalId}/self-review")
    public ResponseEntity<Appraisal> submitSelfReview(
            @PathVariable Long appraisalId,
            @RequestBody Map<String, String> body
    ) {
        String selfReview = body.getOrDefault("selfReview", "");
        return ResponseEntity.ok(appraisalService.submitSelfReview(appraisalId, selfReview));
    }

    @PatchMapping("/appraisals/{appraisalId}/finalize")
    public ResponseEntity<Appraisal> finalizeAppraisal(
            @PathVariable Long appraisalId,
            @RequestBody Map<String, Object> body
    ) {
        String managerReview = body.getOrDefault("managerReview", "").toString();
        Integer rating = body.get("rating") != null ? Integer.valueOf(body.get("rating").toString()) : null;
        return ResponseEntity.ok(appraisalService.finalizeAppraisal(appraisalId, managerReview, rating));
    }
}
