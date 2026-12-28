package com.digitalbank.account.repository;

import com.digitalbank.account.dto.AccountResponseDto;
import com.digitalbank.account.exception.AccountNotFoundException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class AccountJdbcRepository {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public AccountJdbcRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public AccountResponseDto findById(Long accountId) {
        String sql = """
                SELECT id, account_number, customer_id, account_type,
                balance, account_status, created_at
                FROM public.accounts
                WHERE id = :accountId
                """;
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountId", accountId);
        try {
            return jdbcTemplate.queryForObject(sql, params, new BeanPropertyRowMapper<>(AccountResponseDto.class));
        } catch (EmptyResultDataAccessException e) {
            throw new AccountNotFoundException("Account not found with ID: " + accountId);
        }
    }

    // Fetch paginated accounts
    public List<AccountResponseDto> findAll(int limit, int offset) {
        String sql = """
                SELECT id, account_number, customer_id, account_type, balance,\s
                account_status, created_at
                FROM public.accounts
                ORDER BY id DESC
                LIMIT :limit OFFSET :offset
                """;
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("limit", limit);
        params.addValue("offset", offset);

        return jdbcTemplate.query(sql, params, new BeanPropertyRowMapper<>(AccountResponseDto.class));
    }

    //Count total counts
    public long countAll() {
        String sql = """
                SELECT COUNT(*)
                FROM public.accounts
                """;
        Long count = jdbcTemplate.getJdbcTemplate().queryForObject(sql, Long.class);
        return count != null ? count : 0L;
    }

    //We'll write an UPDATE query using NamedParameterJdbcTemplate.
    public int updateAccount(Long accountId, String accountType, String accountStatus) {
        String sql = """
                UPDATE public.accounts
                SET
                	account_type = :accountType,
                	account_status = :accountStatus
                WHERE id = :accountId
                """;
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountId", accountId);
        params.addValue("accountType", accountType);
        params.addValue("accountStatus", accountStatus);

        return jdbcTemplate.update(sql, params);
    }

    /*Note: Important banking design decision: In real banking systems, accounts generally should not be physically deleted because financial records and audit history must be preserved.
 Instead, accounts are closed.
 We'll implement a soft-delete/account closure approach by changing the account status to CLOSED. */

    public int closeAccount(Long accountId)
    {
        String sql = """
                UPDATE public.accounts
                SET account_status = 'CLOSED'
                WHERE id = :accountId
                AND account_status <> 'CLOSED'
                """;
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountId", accountId);

        return jdbcTemplate.update(sql, params);
    }

    public BigDecimal findBalanceById(Long accountId)
    {
        //We'll use BigDecimal rather than double because financial calculations require precise decimal arithmetic.
        String sql = """
                SELECT balance FROM public.accounts
                WHERE id = :accountId
                """;
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountId", accountId);

        return jdbcTemplate.queryForObject(sql, params, BigDecimal.class);
    }

    public int debitAccount(Long accountId, BigDecimal amount)
    {
        //The SQL takes money out of one account
        //It only works if all three checks below are true.
        String sql = """
                UPDATE accounts
                SET balance = balance - :amount
                WHERE id = :accountId
                AND account_status = 'ACTIVE'
                AND balance >= :amount
                """;
        //We put the values into a small box.
        //The box fails in the :accountId and :amount spots in the SQL.
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountId", accountId);
        params.addValue("amount", amount);

        //Run the SQL.
        //The return value is how many rows changed.
        //1 means the money was taken.
        //0 means it was not taken. The account was missing, not active.
        //or did not have money.
        return jdbcTemplate.update(sql, params);
    }


    public int creditAccount(Long accountId, BigDecimal amount)
    {
        //This SQL adds money to one account.
        //It only works if the account is active.
        String sql = """
                UPDATE accounts
                SET balance = balance + :amount
                WHERE id = :accountId
                AND account_status = 'ACTIVE'
                """;

        //We put the values into a small box.
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountId", accountId);
        params.addValue("amount", amount);

        //Run the SQL
        //The return value is how many rows changed.
        //1 means the money was added.
        //0 means it was not added. The account was missing or not active.
        return jdbcTemplate.update(sql, params);
    }

    //Add a method to retrieve account balance.
    public BigDecimal finalBalanceById(Long accountId)
    {
        String sql = """
                SELECT balance
                FROM accounts
                WHERE id = :accountId
                """;

        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("accountId", accountId);
        return jdbcTemplate.queryForObject(sql, params, BigDecimal.class);
    }

    //Helper method
    //Implement insertTestAccount()
//    public Long insertTestAccount(String accountNumber, Long customerId, String accountType, BigDecimal balance, String accountStatus)
//    {
//        String sql = """
//                INSERT INTO accounts (account_number, customer_id, account_type, balance, account_status)
//                VALUES(:accountNumber, :customerId, :accountType, :balance, :accountStatus)
//                RETURNING id
//                """;
//        MapSqlParameterSource params = new MapSqlParameterSource();
//        params.addValue("accountNumber", accountNumber);
//        params.addValue("customerId", customerId);
//        params.addValue("balance", balance);
//        params.addValue("accountType", accountType);
//        params.addValue("accountStatus", accountStatus);
//
//        return jdbcTemplate.queryForObject(sql, params, Long.class);

        //This uses PostgreSQL's RETURNING id to retrieve the generated account ID.
//    }
}
