package com.digitalbank.transaction.service;

import com.digitalbank.transaction.dto.AccountTransferRequestDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "account-service")
public interface AccountClient
{
    @PostMapping("/api/accounts/transferAmount")
    String transferAmount(@RequestBody AccountTransferRequestDto requestDto);
}
