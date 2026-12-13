package com.fierceadventurer.socialaccountservice;

import com.fierceadventurer.socialaccountservice.config.RateLimitProperties;
import com.fierceadventurer.socialaccountservice.entities.AuthToken;
import com.fierceadventurer.socialaccountservice.entities.RateLimitQuota;
import com.fierceadventurer.socialaccountservice.entities.SocialAccount;
import com.fierceadventurer.socialaccountservice.enums.Provider;
import com.fierceadventurer.socialaccountservice.exception.ResourceNotFoundException;
import com.fierceadventurer.socialaccountservice.mapper.SocialAccountMapper;
import com.fierceadventurer.socialaccountservice.repository.RateLimitQuotaRepository;
import com.fierceadventurer.socialaccountservice.repository.SocialAccountRepository;
import com.fierceadventurer.socialaccountservice.service.Impl.AccountQueryServiceImpl;
import com.fierceadventurer.socialaccountservice.service.Impl.RateLimitServiceImpl;
import com.fierceadventurer.socialaccountservice.service.Impl.SocialAccountServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SocialAccountServicesTest {
    @Mock SocialAccountRepository socialAccountRepository;
    @Mock RateLimitQuotaRepository quotaRepository;
    @Mock SocialAccountMapper socialAccountMapper;
    @Mock RateLimitProperties rateLimitProperties;

    @InjectMocks AccountQueryServiceImpl accountQueryService;
    @InjectMocks RateLimitServiceImpl rateLimitService;
    @InjectMocks SocialAccountServiceImpl socialAccountService;

    @Test
    void rateLimitServiceIncrementsAvailableQuota() {
        UUID accountId = UUID.randomUUID();
        SocialAccount account = new SocialAccount();
        account.setProvider(Provider.LINKEDIN);
        RateLimitQuota quota = new RateLimitQuota();
        quota.setSocialAccount(account);
        quota.setUsedRequests(2);
        quota.setRequestLimit(5);
        quota.setWindowEnd(LocalDateTime.now().plusMinutes(10));
        when(quotaRepository.findBySocialAccount_AccountId(accountId)).thenReturn(Optional.of(quota));

        rateLimitService.checkAndDecrementQuota(accountId);

        assertEquals(3, quota.getUsedRequests());
        verify(quotaRepository).save(quota);
    }

    @Test
    void rateLimitServiceRejectsExhaustedQuota() {
        UUID accountId = UUID.randomUUID();
        RateLimitQuota quota = new RateLimitQuota();
        quota.setUsedRequests(5);
        quota.setRequestLimit(5);
        quota.setWindowEnd(LocalDateTime.now().plusMinutes(10));
        when(quotaRepository.findBySocialAccount_AccountId(accountId)).thenReturn(Optional.of(quota));

        assertThrows(ResourceNotFoundException.class, () -> rateLimitService.checkAndDecrementQuota(accountId));
        verify(quotaRepository, never()).save(any());
    }

    @Test
    void accountQueryServiceReportsMissingAccount() {
        UUID accountId = UUID.randomUUID();
        when(socialAccountRepository.findById(accountId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> accountQueryService.getAccountById(accountId));
    }

    @Test
    void activeTokenIsReturnedWithoutRefreshing() {
        UUID accountId = UUID.randomUUID();
        SocialAccount account = new SocialAccount();
        AuthToken token = new AuthToken();
        token.setAccessToken("active-token");
        token.setExpiry(LocalDateTime.now().plusMinutes(30));
        token.setSocialAccount(account);
        account.setAuthTokens(new ArrayList<>(java.util.List.of(token)));
        when(socialAccountRepository.findById(accountId)).thenReturn(Optional.of(account));

        assertEquals("active-token", socialAccountService.getActiveAccessToken(accountId));
        verifyNoInteractions(quotaRepository);
    }

    @Test
    void ownershipCheckRejectsAnotherUsersAccount() {
        UUID accountId = UUID.randomUUID();
        SocialAccount account = new SocialAccount();
        account.setUserId(UUID.randomUUID());
        when(socialAccountRepository.findById(accountId)).thenReturn(Optional.of(account));

        assertThrows(AccessDeniedException.class,
                () -> socialAccountService.validateAccountOwnership(accountId, UUID.randomUUID()));
    }
}
