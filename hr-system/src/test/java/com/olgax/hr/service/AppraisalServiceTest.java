package com.olgax.hr.service;

import com.olgax.hr.model.Appraisal;
import com.olgax.hr.model.Employee;
import com.olgax.hr.model.ReviewCycle;
import com.olgax.hr.repository.AppraisalRepository;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.ReviewCycleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppraisalServiceTest {

    @Mock
    private AppraisalRepository appraisalRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private ReviewCycleRepository reviewCycleRepository;

    @InjectMocks
    private AppraisalService appraisalService;

    @Test
    void createAppraisal_setsPendingStatus() {
        Employee emp = new Employee();
        emp.setId(1L);
        ReviewCycle cycle = new ReviewCycle();
        cycle.setId(10L);

        when(employeeRepository.findById(1L)).thenReturn(Optional.of(emp));
        when(reviewCycleRepository.findById(10L)).thenReturn(Optional.of(cycle));
        when(appraisalRepository.save(any(Appraisal.class))).thenAnswer(inv -> inv.getArgument(0));

        Appraisal result = appraisalService.createAppraisal(1L, 10L, "Great year");

        assertEquals("SELF_REVIEW_PENDING", result.getStatus());
        assertEquals("Great year", result.getSelfReview());
        assertEquals(emp, result.getEmployee());
        assertEquals(cycle, result.getReviewCycle());
    }

    @Test
    void submitSelfReview_movesToManagerReviewPending() {
        Appraisal existing = new Appraisal();
        existing.setId(5L);
        existing.setStatus("SELF_REVIEW_PENDING");

        when(appraisalRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(appraisalRepository.save(any(Appraisal.class))).thenAnswer(inv -> inv.getArgument(0));

        Appraisal result = appraisalService.submitSelfReview(5L, "Updated self-review");

        assertEquals("MANAGER_REVIEW_PENDING", result.getStatus());
        assertEquals("Updated self-review", result.getSelfReview());
    }

    @Test
    void finalizeAppraisal_clampsRatingAndSetsFinalized() {
        Appraisal existing = new Appraisal();
        existing.setId(7L);
        existing.setStatus("MANAGER_REVIEW_PENDING");

        when(appraisalRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(appraisalRepository.save(any(Appraisal.class))).thenAnswer(inv -> inv.getArgument(0));

        Appraisal high = appraisalService.finalizeAppraisal(7L, "Exceeded expectations", 9);
        assertEquals("FINALIZED", high.getStatus());
        assertEquals(5, high.getRating());

        Appraisal low = appraisalService.finalizeAppraisal(7L, "Needs improvement", 0);
        assertEquals(1, low.getRating());
    }
}
