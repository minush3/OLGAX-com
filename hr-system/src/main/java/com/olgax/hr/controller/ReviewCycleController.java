package com.olgax.hr.controller;

import com.olgax.hr.model.ReviewCycle;
import com.olgax.hr.repository.ReviewCycleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/review-cycles")
@CrossOrigin(origins = "*")
public class ReviewCycleController {

    private final ReviewCycleRepository reviewCycleRepository;

    public ReviewCycleController(ReviewCycleRepository reviewCycleRepository) {
        this.reviewCycleRepository = reviewCycleRepository;
    }

    @GetMapping
    public ResponseEntity<List<ReviewCycle>> getAllCycles() {
        return ResponseEntity.ok(reviewCycleRepository.findAll());
    }

    @PostMapping
    public ResponseEntity<ReviewCycle> createCycle(@RequestBody ReviewCycle cycle) {
        if (cycle.getStatus() == null || cycle.getStatus().isBlank()) {
            cycle.setStatus("DRAFT");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewCycleRepository.save(cycle));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ReviewCycle> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body
    ) {
        ReviewCycle cycle = reviewCycleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Review cycle not found with id: " + id));
        String status = body.get("status");
        if (status != null && !status.isBlank()) {
            cycle.setStatus(status);
        }
        return ResponseEntity.ok(reviewCycleRepository.save(cycle));
    }
}
