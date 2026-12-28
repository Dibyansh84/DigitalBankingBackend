package com.digitalbank.transaction.repository;

import com.digitalbank.transaction.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TransactionJpaRepository extends JpaRepository<Transaction, Long>
{
    //existsByTransactionReference() checks whether a transaction reference already exists.
    boolean existsByTransactionReference(String transactionReference);

    Optional<Transaction> findByTransactionReference(String transactionReference);

    //When a request arrives, we'll check whether its idempotency key already exists.
    /* If idempotency key exists, return the existing transaction
    * If it doesn't, create a new transaction and proceed with the transfer*/
    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);
}
