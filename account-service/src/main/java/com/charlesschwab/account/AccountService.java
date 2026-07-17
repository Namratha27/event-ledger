package com.charlesschwab.account;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final TransactionRepository transactions;

    public AccountService(TransactionRepository transactions) {
        this.transactions = transactions;
    }

    @Transactional
    public TransactionResponse apply(String accountId, TransactionRequest request) {
        TransactionEntity transaction = transactions.findById(request.getEventId()).orElseGet(() -> transactions.save(
                new TransactionEntity(request.getEventId(), accountId, request.getType(), request.getAmount(),
                        request.getCurrency(), request.getEventTimestamp())));
        return new TransactionResponse(transaction);
    }

    @Transactional(readOnly = true)
    public AccountDetails details(String accountId) {
        List<TransactionEntity> history = transactions.findByAccountIdOrderByEventTimestampAsc(accountId);
        return new AccountDetails(accountId, balance(history), history.stream().map(TransactionResponse::new).collect(Collectors.toList()));
    }

    @Transactional(readOnly = true)
    public BalanceResponse balance(String accountId) {
        List<TransactionEntity> history = transactions.findByAccountIdOrderByEventTimestampAsc(accountId);
        return new BalanceResponse(accountId, balance(history), history.isEmpty() ? "USD" : history.get(0).getCurrency());
    }

    private BigDecimal balance(List<TransactionEntity> history) {
        return history.stream().map(tx -> tx.getType() == TransactionType.CREDIT ? tx.getAmount() : tx.getAmount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
