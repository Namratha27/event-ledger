package com.charlesschwab.account;

import java.math.BigDecimal;
import java.util.List;

public class AccountDetails {
    private final String accountId;
    private final BigDecimal balance;
    private final List<TransactionResponse> recentTransactions;

    public AccountDetails(String accountId, BigDecimal balance, List<TransactionResponse> recentTransactions) {
        this.accountId = accountId;
        this.balance = balance;
        this.recentTransactions = recentTransactions;
    }

    public String getAccountId() { return accountId; }
    public BigDecimal getBalance() { return balance; }
    public List<TransactionResponse> getRecentTransactions() { return recentTransactions; }
}
