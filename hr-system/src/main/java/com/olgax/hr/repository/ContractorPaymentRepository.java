package com.olgax.hr.repository;

import com.olgax.hr.model.ContractorPayment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ContractorPaymentRepository extends JpaRepository<ContractorPayment, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from ContractorPayment payment where payment.id = :id")
    Optional<ContractorPayment> findByIdForSynchronization(@Param("id") Long id);
}
