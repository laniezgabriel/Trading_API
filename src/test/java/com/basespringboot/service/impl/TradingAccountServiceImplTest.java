package com.basespringboot.service.impl;

import com.basespringboot.dto.AccountDto;
import com.basespringboot.entity.TradingAccount;
import com.basespringboot.exception.ResourceNotFoundException;
import com.basespringboot.repository.TradeRepository;
import com.basespringboot.repository.TradingAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradingAccountServiceImplTest {

    @Mock
    private TradingAccountRepository accountRepository;
    @Mock
    private TradeRepository tradeRepository;
    @InjectMocks
    private TradingAccountServiceImpl service;

    private TradingAccount account(long id) {
        return TradingAccount.builder().id(id).name("FundingPips 10k")
                .initialCapital(new BigDecimal("10000.00")).build();
    }

    @Test
    void create_returnsInitialCapitalAsBalance() {
        when(accountRepository.save(any(TradingAccount.class))).thenAnswer(inv -> {
            TradingAccount a = inv.getArgument(0);
            a.setId(1L);
            return a;
        });
        when(tradeRepository.sumProfitLossByAccount(1L)).thenReturn(null);

        AccountDto created = service.create(AccountDto.builder()
                .name("FundingPips 10k").initialCapital(new BigDecimal("10000.00")).build());

        assertThat(created.getId()).isEqualTo(1L);
        assertThat(created.getBalance()).isEqualByComparingTo("10000.00");
    }

    @Test
    void getById_balanceIsCapitalPlusTrades() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account(1L)));
        when(tradeRepository.sumProfitLossByAccount(1L)).thenReturn(new BigDecimal("-250.50"));

        assertThat(service.getById(1L).getBalance()).isEqualByComparingTo("9749.50");
    }

    @Test
    void getById_unknownAccount_throwsNotFound() {
        when(accountRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(9L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void update_changesNameAndCapital() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account(1L)));
        when(accountRepository.save(any(TradingAccount.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tradeRepository.sumProfitLossByAccount(1L)).thenReturn(new BigDecimal("100.00"));

        AccountDto updated = service.update(1L, AccountDto.builder()
                .name("FundingPips 100k").initialCapital(new BigDecimal("100000.00")).build());

        assertThat(updated.getName()).isEqualTo("FundingPips 100k");
        assertThat(updated.getBalance()).isEqualByComparingTo("100100.00");
    }

    @Test
    void delete_unknownAccount_throwsNotFound() {
        when(accountRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(ResourceNotFoundException.class);
        verify(accountRepository, never()).delete(any());
    }
}
