package com.digitalbank.transaction.serviceImpl;

import com.digitalbank.transaction.dto.AccountTransferRequestDto;
import com.digitalbank.transaction.dto.TransactionCreateRequestDto;
import com.digitalbank.transaction.dto.TransactionResponseDto;
import com.digitalbank.transaction.entity.Transaction;
import com.digitalbank.transaction.exception.DuplicateIdempotencyKeyException;
import com.digitalbank.transaction.repository.TransactionJpaRepository;
import com.digitalbank.transaction.service.AccountClient;
import com.digitalbank.transaction.service.TransactionService;
import com.digitalbank.transaction.utility.TransactionReferenceGenerator;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class TransactionServiceImpl implements TransactionService
{
    // This talks to the database
    private final TransactionJpaRepository transactionJpaRepository;

    //This makes new transaction codes
    private final TransactionReferenceGenerator transactionReferenceGenerator;

    //Injecting AccountClient(Our Feign Client) in Transaction Service Impl class.
    private final AccountClient accountClient;

    private final TransactionStatusUpdater transactionStatusUpdater;

    //Constructors
    public TransactionServiceImpl(TransactionJpaRepository transactionJpaRepository,
                                  TransactionReferenceGenerator transactionReferenceGenerator,
                                  AccountClient accountClient, TransactionStatusUpdater transactionStatusUpdater)
    {
        this.transactionJpaRepository = transactionJpaRepository;
        this.transactionReferenceGenerator = transactionReferenceGenerator;
        this.accountClient = accountClient;
        this.transactionStatusUpdater = transactionStatusUpdater;
    }


    // Maximum number of attempts to generate a unique reference before giving up
    //or How many times we try to find a free code.
    private static final int MAX_RETRY_ATTEMPTS = 5;

    @Autowired
    private EntityManager entityManager;


    @Override
    public TransactionResponseDto createTransaction(TransactionCreateRequestDto requestDto)
    {
        /* There is an important business rule: A user must not transfer money from account to the same account. */
        /*Same source and destination account must be rejected.
        No transaction reference should be generated.*/
        if(requestDto.getFromAccountId().equals(requestDto.getToAccountId()))
        {
            throw new IllegalArgumentException("Source and destination accounts cannot be the same");
        }

        //Before generating a new transaction reference, add this check:
        //Check whether this request was already processed
        Optional<Transaction> existingTransaction
                = transactionJpaRepository.findByIdempotencyKey(requestDto.getIdempotencyKey());

        if(existingTransaction.isPresent())
        {
            return mapEntityToResponseDto(existingTransaction.get());
        }

        //Get a code that is not used in the database.
        String transactionReference = generateUniqueReference();

        //Copy the data from the request into a new transaction.
        Transaction transaction = new Transaction();

        //Get the transaction from the request dto and set it in the entity.
        //DTO to entity.
        transaction.setTransactionReference(transactionReference);
        transaction.setIdempotencyKey(requestDto.getIdempotencyKey());
        transaction.setFromAccountId(requestDto.getFromAccountId());
        transaction.setToAccountId(requestDto.getToAccountId());
        transaction.setAmount(requestDto.getAmount());
        transaction.setTransactionType("TRANSFER"); // This method only makes transfers
        transaction.setTransactionStatus("PENDING");  //It waits until it is processed
        transaction.setDescription(requestDto.getDescription());

        //Save it to the DB.
        //This also gives us the id and the time it was created.
        Transaction savedTransaction = transactionJpaRepository.saveAndFlush(transaction);

        System.out.println("STEP 1A: Transaction saved. ID = " + savedTransaction.getId());

        //Refresh entity to fetch DB generated values.
        // entityManager.refresh(savedTransaction);

        System.out.println("STEP 1B: Skipping refresh");

        System.out.println("STEP 1B: Entity refresh completed");

        //Change it into the answer we send back.
        //Return the response dto
        return mapEntityToResponseDto(savedTransaction);
    }

    /**
     * Finds a code that is not in the DB yet.
     * If the code is already used, it tries again with a new one.
     **/

    private String generateUniqueReference()
    {
        for(int attempt = 1; attempt<=MAX_RETRY_ATTEMPTS; attempt++)
        {
            //Make a new code
            String reference = transactionReferenceGenerator.generateTransactionReference();

            //Check if the DB already has this code
            //If the DB doesn't contain the code, then return the code.
            if(!transactionJpaRepository.existsByTransactionReference(reference))
            {
                return reference;//The code is free so we use it.
            }
            //The code was used, so we try again.
        }
        //We tried many times and every code was used, so we stop with an error.
        throw new IllegalStateException("Unable to generate a unique transaction reference after "+MAX_RETRY_ATTEMPTS+" attempts");
    }

    //Convert entity to response dto.
    //Changes a saved transaction into the answer we send back.
    //We only copy the parts that the user is allowed to see.

    private TransactionResponseDto mapEntityToResponseDto(Transaction transaction)
    {
        TransactionResponseDto responseDto = new TransactionResponseDto();
        responseDto.setId(transaction.getId());
        responseDto.setTransactionReference(transaction.getTransactionReference());
        responseDto.setFromAccountId(transaction.getFromAccountId());
        responseDto.setToAccountId(transaction.getToAccountId());
        responseDto.setAmount(transaction.getAmount());
        responseDto.setTransactionType(transaction.getTransactionType());
        responseDto.setTransactionStatus(transaction.getTransactionStatus());
        responseDto.setDescription(transaction.getDescription());
        responseDto.setCreatedAt(transaction.getCreatedAt());

        return responseDto;
    }
/*------------------------*/

    /*Implement transferFunds() in TransactionServiceImpl
We'll do this carefully because this is the core microservice orchestration.*/
    @Override
    public TransactionResponseDto transferFunds(TransactionCreateRequestDto requestDto)
    {

        //Step 1: Check whether this idempotency key already exists.
        Optional<Transaction> existingTransaction =
                transactionJpaRepository.findByIdempotencyKey(requestDto.getIdempotencyKey());

        if(existingTransaction.isPresent())
        {
            Transaction transaction = existingTransaction.get();

            // Step 2: Ensure the existing Idempotency Key belongs to the same request.
            if(!transaction.getFromAccountId().equals(requestDto.getFromAccountId())
            || !transaction.getToAccountId().equals(requestDto.getToAccountId()) || transaction.getAmount().compareTo(requestDto.getAmount())!=0)
            {
                throw new IllegalArgumentException("Idempotency Key already exists with different transaction details");
            }

            //Step 3: If the transaction was already successful, return its result(response dto) without transferring again.
            if("SUCCESS".equals(transaction.getTransactionStatus()))
            {
                return mapEntityToResponseDto(transaction);
            }

            //If the transaction is PENDING, return the existing transaction.
            //The controller will respond with HTTP 202 ACCEPTED.
            //Do not call Account Service again.
            if("PENDING".equals(transaction.getTransactionStatus()))
            {
                return mapEntityToResponseDto(transaction);
            }

            //Step 4: Do not retry FAILED transactions automatically.
            throw new IllegalStateException("Transaction already exists with status: "+ transaction.getTransactionStatus());
        }

        // Create a new transaction with 'PENDING' status` only when the Idempotency Key is new
//        TransactionResponseDto transactionResponse = createTransaction(requestDto);

        Transaction transaction;
        try
        {
            //Step 5: Try to create a new transaction record.
             transaction = createTransactionForTransfer(requestDto);
        }
        catch (DuplicateIdempotencyKeyException exception)
        {
            //Step 6: Another concurrent request may have created the transaction after our initial check.
            Transaction existing = transactionJpaRepository.findByIdempotencyKey(requestDto.getIdempotencyKey())
                    .orElseThrow(()-> exception);

            //Step 7: Verify that the duplicate request has identical details.
            if (!existing.getFromAccountId().equals(requestDto.getFromAccountId())
                    || !existing.getToAccountId().equals(requestDto.getToAccountId())
                    || existing.getAmount().compareTo(requestDto.getAmount()) != 0) {

                throw new IllegalArgumentException(
                        "Idempotency key already exists with different transaction details");
            }

            //Step 8: Return SUCCESS or reject other statuses.
            //Crucially, this branch never calls Account Service.
            if("SUCCESS".equals(existing.getTransactionStatus()))
            {
                return mapEntityToResponseDto(existing);
            }

            // The concurrent request may still be processing.
            //Return its existing transaction without another transfer.
            if("PENDING".equals(existing.getTransactionStatus()))
            {
                return mapEntityToResponseDto(existing);
            }

            //Do not automatically retry FAILED transactions.
            throw new IllegalStateException("Transaction already exists with status: "+ existing.getTransactionStatus());
        }

        //Step 9: Prepare the Account Service transfer request
        AccountTransferRequestDto transferRequest = new AccountTransferRequestDto();
        transferRequest.setFromAccountId(requestDto.getFromAccountId());
        transferRequest.setToAccountId(requestDto.getToAccountId());
        transferRequest.setAmount(requestDto.getAmount());
        try
        {
            //Step 10: Call Account Service through Feign and execute the actual debit-credit transfer.
            accountClient.transferAmount(transferRequest);

            //Step 11: Update transaction status to SUCCESS
            transaction.setTransactionStatus("SUCCESS");

            Transaction updatedTransaction = transactionJpaRepository.save(transaction);

            //Step 12: Return the final transaction response.
            return mapEntityToResponseDto(updatedTransaction);
        }
        catch (Exception e) {
            System.err.println("TRANSFER EXCEPTION OCCURRED");
            // Print the actual exception
            e.printStackTrace();

            //---------//
            //Step 13: Mark the transaction as FAILED if transfer processing fails.
            transactionStatusUpdater.updateTransactionStatus(transaction.getTransactionReference(), "FAILED");

            throw new IllegalStateException("Fund transfer failed: " + e.getMessage());
        }
    }


    private Transaction createTransactionForTransfer(TransactionCreateRequestDto requestDto) {
        //First, check if a transaction already exists for this idempotency key.
        //If it does, this request was already done before, so we stop here
        // and throw DuplicateIdempotencyKeyException.
        if (transactionJpaRepository.findByIdempotencyKey(requestDto.getIdempotencyKey()).isPresent())
        {
            throw new DuplicateIdempotencyKeyException("Transaction already exists for this idempotency key");
        }

        //No duplicate found, so we make a new transaction object.
        Transaction transaction = new Transaction();

        //Fill in the details of the transfer.
        transaction.setTransactionReference(transactionReferenceGenerator.generateTransactionReference());
        transaction.setFromAccountId(requestDto.getFromAccountId());
        transaction.setToAccountId(requestDto.getToAccountId());
        transaction.setAmount(requestDto.getAmount());
        transaction.setTransactionType("TRANSFER");
        transaction.setTransactionStatus("PENDING");
        transaction.setDescription(requestDto.getDescription());
        transaction.setIdempotencyKey(requestDto.getIdempotencyKey());

        try
        {
            //Save the transaction to the database right away.
            //The database has the rule that no two rows can have the same key.
            //This rule protects us if two requests arrive at the same time.
            //saveAndFlush writes the record to the database immediately.
            return transactionJpaRepository.saveAndFlush(transaction);
        }
        catch (DataIntegrityViolationException exception)
        {
            //The save failed. This can happen if another request saved the same key just after our first check.
            /*Both requests might pass the first check at once, since neither sees the key yet.
            The database's unique constraint then lets only one insert succeed,
             and the other fails with a DataIntegrityViolationException.
             The catch block checks again. If the key now exists, it throws the same duplicate error.*/
            if(transactionJpaRepository.findByIdempotencyKey(requestDto.getIdempotencyKey()).isPresent())
            {
                throw new DuplicateIdempotencyKeyException("Transaction already exists for this idempotency key");
            }

            //The save failed for some other reason, so we pass the error up.
            //If the failure is not related to the idempotency key, the original exception is rethrown unchanged.
            throw exception;
        }
        //In one line: This code makes sure the same idempotency key cannot create two transfers,
        // whether the request is repeated or arrives at the same moment.
    }
}
