package com.olgax.hr.controller;

import com.olgax.hr.model.Employee;
import com.olgax.hr.model.EmploymentHistory;
import com.olgax.hr.repository.EmployeeRepository;
import com.olgax.hr.repository.EmploymentHistoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
public class EmploymentHistoryController {

    @Autowired
    private EmploymentHistoryRepository historyRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    // Get employment history for a specific employee
    @GetMapping("/employees/{employeeId}/history")
    public List<EmploymentHistory> getHistoryByEmployee(@PathVariable Long employeeId) {
        return historyRepository.findByEmployeeId(employeeId);
    }

    // Add an employment history record for an employee
    @PostMapping("/employees/{employeeId}/history")
    public ResponseEntity<EmploymentHistory> addEmploymentHistory(
            @PathVariable Long employeeId,
            @RequestBody EmploymentHistory historyDetails) {
        
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found with id: " + employeeId));

        historyDetails.setEmployee(employee);
        EmploymentHistory savedHistory = historyRepository.save(historyDetails);
        return ResponseEntity.ok(savedHistory);
    }

    // Delete a history record
    @DeleteMapping("/history/{id}")
    public ResponseEntity<Void> deleteHistory(@PathVariable Long id) {
        EmploymentHistory history = historyRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("History record not found with id: " + id));
        historyRepository.delete(history);
        return ResponseEntity.noContent().build();
    }
}


