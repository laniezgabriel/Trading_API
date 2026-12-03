package com.basespringboot.service.impl;

import com.basespringboot.dto.TradeDto;
import com.basespringboot.entity.Trade;
import com.basespringboot.entity.TradeDirection;
import com.basespringboot.entity.TradingAccount;
import com.basespringboot.exception.BusinessRuleException;
import com.basespringboot.exception.ResourceNotFoundException;
import com.basespringboot.repository.TradeRepository;
import com.basespringboot.repository.TradingAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeServiceImplTest {

    private static final LocalDateTime DAY = LocalDateTime.of(2026, 12, 3, 14, 30);
    private static final LocalDateTime DAY_START = DAY.toLocalDate().atStartOfDay();
    private static final LocalDateTime DAY_END = DAY_START.plusDays(1);

    @Mock
    private TradeRepository tradeRepository;
    @Mock
    private TradingAccountRepository accountRepository;
    @InjectMocks
    private TradeServiceImpl service;

    // 10 000 capital: daily limit -400, maximum limit -1 200.
    private TradingAccount account;

    @BeforeEach
    void setUp() {
        account = TradingAccount.builder().id(1L).name("FundingPips 10k")
                .initialCapital(new BigDecimal("10000.00")).build();
    }

    private TradeDto dto(String profitLoss, LocalDateTime openedAt) {
        return TradeDto.builder().instrument("XAUUSD").direction(TradeDirection.BUY)
                .profitLoss(new BigDecimal(profitLoss)).openedAt(openedAt).accountId(1L).build();
    }

    private Trade existingTrade(long id, String profitLoss, LocalDateTime openedAt) {
        return Trade.builder().id(id).instrument("XAUUSD").direction(TradeDirection.BUY)
                .profitLoss(new BigDecimal(profitLoss)).openedAt(openedAt).account(account).build();
    }

    private void sums(String day, String total) {
        when(tradeRepository.sumProfitLossByAccountBetween(1L, DAY_START, DAY_END))
                .thenReturn(day == null ? null : new BigDecimal(day));
        when(tradeRepository.sumProfitLossByAccount(1L))
                .thenReturn(total == null ? null : new BigDecimal(total));
    }

    // ---- create ----

    @Test
    void create_savesTradeOnAccountWithoutTrades() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums(null, null);
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> {
            Trade t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });

        TradeDto created = service.create(dto("-50.00", DAY));

        assertThat(created.getId()).isEqualTo(10L);
        assertThat(created.getAccountId()).isEqualTo(1L);
        assertThat(created.getProfitLoss()).isEqualByComparingTo("-50.00");
    }

    @Test
    void create_acceptedJustBelowDailyLimit() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums("-399.99", "-399.99");
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(dto("-10.00", DAY))).isNotNull();
    }

    @Test
    void create_refusedWhenDailyLimitExactlyReached() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums("-400.00", "-400.00");

        assertThatThrownBy(() -> service.create(dto("10.00", DAY)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("4%");
        verify(tradeRepository, never()).save(any());
    }

    @Test
    void create_refusedWhenMaximumLossReached() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums("0.00", "-1200.00");

        assertThatThrownBy(() -> service.create(dto("10.00", DAY)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("12%");
        verify(tradeRepository, never()).save(any());
    }

    @Test
    void create_dailyLimitOfOtherDayDoesNotBlock() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums(null, "-700.00"); // yesterday lost 700, today nothing yet
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(dto("-20.00", DAY))).isNotNull();
    }

    @Test
    void create_unknownAccount_throwsNotFound() {
        when(accountRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(dto("-20.00", DAY)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(tradeRepository, never()).save(any());
    }

    // ---- update ----

    @Test
    void update_ownLossIsNotCountedAgainstItself() {
        // The only trade of the day lost 400: the day looks blocked, but without
        // this trade the account was free, so correcting it must stay possible.
        Trade trade = existingTrade(5L, "-400.00", DAY);
        when(tradeRepository.findById(5L)).thenReturn(Optional.of(trade));
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums("-400.00", "-400.00");
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeDto updated = service.update(5L, dto("-350.00", DAY));

        assertThat(updated.getProfitLoss()).isEqualByComparingTo("-350.00");
    }

    @Test
    void update_cannotMoveTradeIntoBlockedDay() {
        // Today is blocked by another trade (-400); an old trade of yesterday is moved to today.
        Trade old = existingTrade(6L, "-30.00", DAY.minusDays(1));
        when(tradeRepository.findById(6L)).thenReturn(Optional.of(old));
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums("-400.00", "-430.00");

        assertThatThrownBy(() -> service.update(6L, dto("-30.00", DAY)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("4%");
        verify(tradeRepository, never()).save(any());
        assertThat(old.getOpenedAt()).isEqualTo(DAY.minusDays(1)); // entity untouched
    }

    @Test
    void update_keepsOpenedAtWhenNotProvided() {
        Trade trade = existingTrade(7L, "-20.00", DAY);
        when(tradeRepository.findById(7L)).thenReturn(Optional.of(trade));
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account));
        sums("-20.00", "-20.00");
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeDto updated = service.update(7L, dto("-25.00", null));

        assertThat(updated.getOpenedAt()).isEqualTo(DAY);
    }

    @Test
    void update_unknownTrade_throwsNotFound() {
        when(tradeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, dto("-20.00", DAY)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- read / delete ----

    @Test
    void getById_unknownTrade_throwsNotFound() {
        when(tradeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getByAccountId_unknownAccount_throwsNotFound() {
        when(accountRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByAccountId(1L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void delete_removesExistingTrade() {
        Trade trade = existingTrade(8L, "-20.00", DAY);
        when(tradeRepository.findById(8L)).thenReturn(Optional.of(trade));

        service.delete(8L);

        verify(tradeRepository).delete(trade);
    }

    @Test
    void delete_unknownTrade_throwsNotFound() {
        when(tradeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L)).isInstanceOf(ResourceNotFoundException.class);
        verify(tradeRepository, never()).delete(any());
    }
}
