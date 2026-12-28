package com.digitalbank.account;

import com.digitalbank.account.repository.AccountJdbcRepository;
import com.digitalbank.account.service.AccountService;
import com.digitalbank.account.support.AccountTestDataFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
public class AccountTransferIntegrationTest
{
    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountJdbcRepository accountJdbcRepository;

    @Autowired
    private AccountTestDataFactory accountTestDataFactory;

    @Test
    void testContextLoads()
    {

    }

// Integration Test 1: Add the rollback integration test
    /* The test says the destination account is BLOCKED, but nothing in the code sets that status.
    insertTestAccount creates an account with the default status,
    so the credit would succeed and no exception would be thrown.
    The fix is to block the destination after you create it. */

    @Test
    void testTransferAmountRollsBackWhenCreditFails()
    {
        //Arrange: Make two transactions in the database.
        //Source account has 5000.00 in it.
//        Long fromAccountId = accountJdbcRepository.insertTestAccount("TEST00000003", 102L, "SAVINGS",
//                new BigDecimal("5000.00"), "ACTIVE");

        Long fromAccountId = accountTestDataFactory.insertTestAccount("TEST00000003", 102L, "SAVINGS",
                new BigDecimal("5000.00"), "ACTIVE");
        //Make the second account. This is where the money should go.
        //Destination account has 3000.00 in it.
        //Block the second account.
        //A blocked account cannot receive money, so the add-in will fail.
//        Long toAccountId = accountJdbcRepository.insertTestAccount("TEST00000004", 103L, "SAVINGS",
//                new BigDecimal("3000.00"),"BLOCKED");
        Long toAccountId = accountTestDataFactory.insertTestAccount("TEST00000004", 103L, "SAVINGS",
                new BigDecimal("3000.00"),"BLOCKED");

        //Act: Try to send 1000.00 from the source account to the destination account.
        //We expect an error, because the second step(credit money) fails because the destination account is blocked.
        /*The first step (amount debited) already happened by the source account
        * The database should undo that step, because of the rollback*/
        //Basically, the credit operation should fail because the account is BLOCKED and
        // the debited amount should roll back to the source account.
        assertThrows(IllegalArgumentException.class,
                ()-> accountService.transferAmount(fromAccountId, toAccountId, new BigDecimal("1000.00")));

        //Assert: Check the balances again.
        //Both accounts should have the same money as before the transfer.

        //Read the money in the first account
        BigDecimal sourceBalance = accountJdbcRepository.finalBalanceById(fromAccountId);

        //Read the money in the second account.
        BigDecimal destinationBalance = accountJdbcRepository.finalBalanceById(toAccountId);

        //The first account should still have 5000.00.
        //If it has less, the take-out was not rolled back.
        //We use compareTo because it compares the number only, not the decimal places.
        assertEquals(0, new BigDecimal("5000.00").compareTo(sourceBalance));

        //The second account should still have 3000.00
        assertEquals(0, new BigDecimal("3000.00").compareTo(destinationBalance));

        /*compareTo() instead of equals: BigDecimal.equals also checks the number of decimal places.
        The database might return 5000.0000, and that would fail equals even though the value is the same.*/

    }
}
