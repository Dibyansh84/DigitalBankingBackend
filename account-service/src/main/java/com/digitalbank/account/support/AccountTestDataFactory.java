package com.digitalbank.account.support;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class AccountTestDataFactory
{
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public AccountTestDataFactory(NamedParameterJdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Long insertTestAccount(String accountNumber, Long customerId, String accountType, BigDecimal balance,
                                  String accountStatus)
    {
        String sql = """
                INSERT INTO accounts (account_number, customer_id, account_type, balance, account_status)
                VALUES(:accountNumber, :customerId, :accountType, :balance, :accountStatus)
                RETURNING id
                """;
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountNumber", accountNumber);
        params.addValue("customerId", customerId);
        params.addValue("balance", balance);
        params.addValue("accountType", accountType);
        params.addValue("accountStatus", accountStatus);

        return jdbcTemplate.queryForObject(sql, params, Long.class);

        //This uses PostgreSQL's RETURNING id to retrieve the generated account ID.
    }
}
