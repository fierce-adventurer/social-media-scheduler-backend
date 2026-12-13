package com.fierceadventurer.analyticsservice;

import com.fierceadventurer.analyticsservice.client.ExternalPlatformClient;
import com.fierceadventurer.analyticsservice.client.SocialAccountClient;
import com.fierceadventurer.analyticsservice.client.SocialMediaClientFactory;
import com.fierceadventurer.analyticsservice.dto.AccountCreatedEvent;
import com.fierceadventurer.analyticsservice.dto.HistoricalPost;
import com.fierceadventurer.analyticsservice.dto.TokenResponseDto;
import com.fierceadventurer.analyticsservice.entity.AnalysisJob;
import com.fierceadventurer.analyticsservice.entity.OptimalTimeSlot;
import com.fierceadventurer.analyticsservice.entity.UserPostEmbedding;
import com.fierceadventurer.analyticsservice.repository.AnalysisJobRepository;
import com.fierceadventurer.analyticsservice.repository.OptimalTimeSlotRepository;
import com.fierceadventurer.analyticsservice.repository.UserPostEmbeddingRepository;
import com.fierceadventurer.analyticsservice.service.AnalysisJobConsumer;
import com.fierceadventurer.analyticsservice.service.AnalysisJobRunner;
import com.fierceadventurer.analyticsservice.service.EmbeddingServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServicesTest {
    @Mock AnalysisJobRepository analysisJobRepository;
    @Mock OptimalTimeSlotRepository optimalTimeSlotRepository;
    @Mock UserPostEmbeddingRepository embeddingRepository;
    @Mock SocialAccountClient socialAccountClient;
    @Mock SocialMediaClientFactory clientFactory;
    @Mock ExternalPlatformClient externalPlatformClient;
    @Mock TransactionTemplate transactionTemplate;
    @Mock EmbeddingServiceImpl embeddingService;
    @Mock EmbeddingModel embeddingModel;
    @Mock com.fierceadventurer.analyticsservice.mapper.AnalyticsMapper analyticsMapper;

    @InjectMocks AnalysisJobConsumer jobConsumer;
    @InjectMocks AnalysisJobRunner jobRunner;
    @InjectMocks EmbeddingServiceImpl embeddingServiceImpl;

    @Test
    void accountCreatedEventCreatesOnlyMissingAnalysisJob() {
        UUID accountId = UUID.randomUUID();
        AccountCreatedEvent event = mock(AccountCreatedEvent.class);
        when(event.getSocialAccountId()).thenReturn(accountId);
        when(analysisJobRepository.findBySocialAccountId(accountId)).thenReturn(Optional.empty());
        AnalysisJob job = new AnalysisJob();
        when(analyticsMapper.toEntity(event)).thenReturn(job);

        jobConsumer.consumeAccountCreatedEvent(event);

        verify(analysisJobRepository).save(job);
    }

    @Test
    void accountCreatedEventSkipsExistingJob() {
        UUID accountId = UUID.randomUUID();
        AccountCreatedEvent event = mock(AccountCreatedEvent.class);
        when(event.getSocialAccountId()).thenReturn(accountId);
        when(analysisJobRepository.findBySocialAccountId(accountId)).thenReturn(Optional.of(new AnalysisJob()));

        jobConsumer.consumeAccountCreatedEvent(event);

        verify(analyticsMapper, never()).toEntity(any());
        verify(analysisJobRepository, never()).save(any());
    }

    @Test
    void runnerCalculatesNormalizedSlotsAndPersistsHistoricalPosts() throws Exception {
        UUID accountId = UUID.randomUUID();
        AnalysisJob job = new AnalysisJob();
        job.setSocialAccountId(accountId);
        job.setProvider(com.fierceadventurer.analyticsservice.enums.Provider.LINKEDIN);
        TokenResponseDto token = new TokenResponseDto();
        token.setAccessToken("access-token");
        when(socialAccountClient.getAccessToken(accountId)).thenReturn(token);
        when(clientFactory.getClient(job.getProvider())).thenReturn(externalPlatformClient);
        when(externalPlatformClient.getHistoricalData("access-token")).thenReturn(List.of(
                new HistoricalPost(LocalDateTime.of(2026, 12, 7, 9, 0), 5),
                new HistoricalPost(LocalDateTime.of(2026, 12, 7, 9, 30), 10),
                new HistoricalPost(LocalDateTime.of(2026, 12, 8, 11, 0), 5)));

        jobRunner.performAnalysis(job);

        verify(optimalTimeSlotRepository).deleteAllBySocialAccountId(accountId);
        @SuppressWarnings("unchecked")
        var slotsCaptor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(optimalTimeSlotRepository).saveAll(slotsCaptor.capture());
        List<OptimalTimeSlot> savedSlots = slotsCaptor.getValue();
        assertEquals(2, savedSlots.size());
        assertTrue(savedSlots.stream().anyMatch(slot -> slot.getEngagementScore() == 1.0));
        verify(embeddingService).ingestPosts(eq(accountId), anyList());
    }

    @Test
    void embeddingSearchEmbedsQueryAndReturnsMatchingContent() {
        UUID accountId = UUID.randomUUID();
        UserPostEmbedding result = UserPostEmbedding.builder().content("A successful post").build();
        when(embeddingModel.embed("topic")).thenReturn(List.of(0.2, 0.3));
        when(embeddingRepository.findMostSimilar(eq(accountId), any(double[].class))).thenReturn(List.of(result));

        assertEquals(List.of("A successful post"), embeddingServiceImpl.findSimilarContent(accountId, "topic"));
        verify(embeddingRepository).findMostSimilar(eq(accountId), argThat(vector ->
                vector.length == 2 && vector[0] == 0.2 && vector[1] == 0.3));
    }

    @Test
    void embeddingIngestionSkipsEmptyInput() {
        embeddingServiceImpl.ingestPosts(UUID.randomUUID(), List.of());
        verifyNoInteractions(embeddingRepository, embeddingModel);
    }

    @Test
    void embeddingIngestionPersistsNewPostVector() {
        UUID accountId = UUID.randomUUID();
        HistoricalPost post = new HistoricalPost(LocalDateTime.of(2026, 12, 7, 9, 0), 4);
        when(embeddingRepository.findBySocialAccountId(accountId)).thenReturn(List.of());
        when(embeddingModel.embed(anyString())).thenReturn(List.of(0.1, 0.5));

        embeddingServiceImpl.ingestPosts(accountId, List.of(post));

        @SuppressWarnings("unchecked")
        var entitiesCaptor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(embeddingRepository).saveAll(entitiesCaptor.capture());
        UserPostEmbedding saved = (UserPostEmbedding) entitiesCaptor.getValue().get(0);
        assertEquals(accountId, saved.getSocialAccountId());
        assertEquals(0.1, saved.getEmbedding()[0]);
        assertEquals(0.5, saved.getEmbedding()[1]);
        verify(embeddingModel).embed(contains("engagement score of 4"));
    }
}
