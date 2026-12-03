package com.digitalbank.account.service;

import com.digitalbank.account.dto.AccountCreateRequestDto;
import com.digitalbank.account.dto.AccountPageResponseDto;
import com.digitalbank.account.dto.AccountResponseDto;
import com.digitalbank.account.dto.AccountUpdateRequestDto;

import java.math.BigDecimal;

public interface AccountService
{
    AccountResponseDto createAccount(AccountCreateRequestDto requestDto);

    AccountResponseDto getAccountById(Long accountId);

    AccountPageResponseDto getAllAccounts(int page, int size);

    void updateAccount(Long accountId, AccountUpdateRequestDto requestDto);

    void closeAccount(Long accountId);

    int debitAccount(Long accountId, BigDecimal amount);

    int creditAccount(Long accountId, BigDecimal amount);

    void transferAmount(Long fromAccountId, Long toAccountId, BigDecimal amount);
}
