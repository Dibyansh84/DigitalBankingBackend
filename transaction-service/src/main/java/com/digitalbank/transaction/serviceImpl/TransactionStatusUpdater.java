package com.digitalbank.transaction.serviceImpl;

import com.digitalbank.transaction.entity.Transaction;
import com.digitalbank.transaction.repository.TransactionJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionStatusUpdater
{
    private final TransactionJpaRepository transactionJpaRepository;

    public TransactionStatusUpdater(TransactionJpaRepository transactionJpaRepository)
    {
        this.transactionJpaRepository = transactionJpaRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateTransactionStatus(String transactionReference, String status)
    {
        /*REQUIRES_NEW allows the status update to run in its own transaction and commit independently,
         even if an outer transaction exists.*/
        //Fetch the transaction using its unique transaction reference.
        //If the transaction does not exist, throw an exception.
        Transaction transaction = transactionJpaRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new IllegalStateException("Transaction not found"));

        //Update the transaction with the new status value
        transaction.setTransactionStatus(status);

        //Save the updated transaction and immediately flush changes to the database.
        //This ensures pending SQL statements are executed within the current transaction.
        transactionJpaRepository.saveAndFlush(transaction);
    }

   /*
   Important concepts
- @Transactional(REQUIRES_NEW) – Creates a new transaction independently of any existing transaction.
An existing transaction, if present, is suspended temporarily.
- findByTransactionReference() – Fetches the transaction using its unique reference.
- orElseThrow() – Throws an exception if no matching transaction is found.
- saveAndFlush() – Saves the entity and flushes pending changes to the database immediately,
without committing the transaction itself.
   * */

}
