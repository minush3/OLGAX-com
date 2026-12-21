package com.olgax.hr.service;

import com.olgax.hr.model.Appraisal;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.ReviewCycle;
import com.olgax.hr.repository.AppraisalRepository;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.ReviewCycleRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class AppraisalService {

    private final AppraisalRepository appraisalRepository;
    private final EmployeeRepository employeeRepository;
    private final ReviewCycleRepository reviewCycleRepository;

    public AppraisalService(
            AppraisalRepository appraisalRepository,
            EmployeeRepository employeeRepository,
            ReviewCycleRepository reviewCycleRepository
    ) {
        this.appraisalRepository = appraisalRepository;
        this.employeeRepository = employeeRepository;
        this.reviewCycleRepository = reviewCycleRepository;
    }

    public List<Appraisal> getAppraisalsByEmployee(Long employeeId) {
        return appraisalRepository.findByEmployeeId(employeeId);
    }

    public Appraisal createAppraisal(Long employeeId, Long reviewCycleId, String selfReview) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found with id: " + employeeId));

        ReviewCycle cycle = reviewCycleRepository.findById(reviewCycleId)
                .orElseThrow(() -> new RuntimeException("Review cycle not found with id: " + reviewCycleId));

        Appraisal appraisal = new Appraisal();
        appraisal.setEmployee(employee);
        appraisal.setReviewCycle(cycle);
        appraisal.setSelfReview(selfReview != null ? selfReview : "");
        appraisal.setStatus("SELF_REVIEW_PENDING");
        appraisal.setUpdatedAt(LocalDate.now());

        return appraisalRepository.save(appraisal);
    }

    public Appraisal submitSelfReview(Long appraisalId, String selfReview) {
        Appraisal appraisal = appraisalRepository.findById(appraisalId)
                .orElseThrow(() -> new RuntimeException("Appraisal not found with id: " + appraisalId));

        appraisal.setSelfReview(selfReview != null ? selfReview : "");
        appraisal.setStatus("MANAGER_REVIEW_PENDING");
        appraisal.setUpdatedAt(LocalDate.now());

        return appraisalRepository.save(appraisal);
    }

    public Appraisal finalizeAppraisal(Long appraisalId, String managerReview, Integer rating) {
        Appraisal appraisal = appraisalRepository.findById(appraisalId)
                .orElseThrow(() -> new RuntimeException("Appraisal not found with id: " + appraisalId));

        appraisal.setManagerReview(managerReview != null ? managerReview : "");
        if (rating != null) {
            int clamped = Math.max(1, Math.min(5, rating));
            appraisal.setRating(clamped);
        }
        appraisal.setStatus("FINALIZED");
        appraisal.setUpdatedAt(LocalDate.now());

        return appraisalRepository.save(appraisal);
    }
}
