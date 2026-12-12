package com.gobito.order.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gobito.order.entity.IdempotencyRecord;

public interface IdempotencyRecordRepository
        extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByIdempotencyKeyAndCustomerId(
            String idempotencyKey,
            Long customerId
    );
}