package com.fierceadventurer.schedulerservice;

import com.fierceadventurer.schedulerservice.client.SocialAccountClient;
import com.fierceadventurer.schedulerservice.dto.PublishResponseDto;
import com.fierceadventurer.schedulerservice.entities.PublishAttempt;
import com.fierceadventurer.schedulerservice.entities.ScheduledJob;
import com.fierceadventurer.schedulerservice.enums.AttemptStatus;
import com.fierceadventurer.schedulerservice.enums.JobStatus;
import com.fierceadventurer.schedulerservice.events.VariantReadyForSchedulingEvent;
import com.fierceadventurer.schedulerservice.mappers.SchedulerMapper;
import com.fierceadventurer.schedulerservice.repository.PublishAttemptRepository;
import com.fierceadventurer.schedulerservice.repository.ScheduledJobRepository;
import com.fierceadventurer.schedulerservice.service.KafkaConsumerService;
import com.fierceadventurer.schedulerservice.service.impl.JobExecutionServiceImpl;
import com.fierceadventurer.schedulerservice.service.impl.JobQueryServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SchedulerServicesTest {
    @Mock ScheduledJobRepository jobRepository;
    @Mock PublishAttemptRepository attemptRepository;
    @Mock SchedulerMapper schedulerMapper;
    @Mock SocialAccountClient socialAccountClient;

    @InjectMocks JobExecutionServiceImpl executionService;
    @InjectMocks JobQueryServiceImpl queryService;
    @InjectMocks KafkaConsumerService kafkaConsumerService;

    @Test
    void publishSuccessCompletesJobAndStoresSuccessfulAttempt() {
        ScheduledJob job = new ScheduledJob();
        UUID accountId = UUID.randomUUID();
        job.setSocialAccountId(accountId);
        job.setStatus(JobStatus.PROCESSING);
        job.setContent("A scheduled post");
        job.setMediaUrls(List.of("https://cdn.example.test/image.png"));
        when(attemptRepository.save(any(PublishAttempt.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(jobRepository.save(any(ScheduledJob.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PublishResponseDto response = new PublishResponseDto();
        response.setId("provider-123");
        when(socialAccountClient.publishPost(eq(accountId), any())).thenReturn(response);

        executionService.executePublishing(job);

        assertEquals(JobStatus.COMPLETED, job.getStatus());
        ArgumentCaptor<PublishAttempt> attemptCaptor = ArgumentCaptor.forClass(PublishAttempt.class);
        verify(attemptRepository, times(2)).save(attemptCaptor.capture());
        assertEquals(AttemptStatus.SUCCESS, attemptCaptor.getValue().getStatus());
        assertEquals("provider-123", attemptCaptor.getValue().getProviderResponse());
        verify(socialAccountClient).checkAndDecrementQuota(accountId);
    }

    @Test
    void publishFailureMarksJobFailedAndRetainsError() {
        ScheduledJob job = new ScheduledJob();
        job.setSocialAccountId(UUID.randomUUID());
        job.setStatus(JobStatus.PROCESSING);
        when(attemptRepository.save(any(PublishAttempt.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(jobRepository.save(any(ScheduledJob.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new IllegalStateException("quota unavailable"))
                .when(socialAccountClient).checkAndDecrementQuota(job.getSocialAccountId());

        executionService.executePublishing(job);

        assertEquals(JobStatus.FAILED, job.getStatus());
        assertEquals("quota unavailable", job.getLastError());
        verify(socialAccountClient, never()).publishPost(any(), any());
        ArgumentCaptor<PublishAttempt> attemptCaptor = ArgumentCaptor.forClass(PublishAttempt.class);
        verify(attemptRepository, times(2)).save(attemptCaptor.capture());
        assertEquals(AttemptStatus.FAILURE, attemptCaptor.getValue().getStatus());
    }

    @Test
    void queryServiceReturnsNotFoundForUnknownJob() {
        UUID jobId = UUID.randomUUID();
        when(jobRepository.findById(jobId)).thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(
                org.apache.kafka.common.errors.ResourceNotFoundException.class,
                () -> queryService.getJobById(jobId));
    }

    @Test
    void scheduledKafkaEventIsConvertedAndPersisted() {
        VariantReadyForSchedulingEvent event = mock(VariantReadyForSchedulingEvent.class);
        ScheduledJob job = new ScheduledJob();
        when(schedulerMapper.toEntity(event)).thenReturn(job);

        kafkaConsumerService.consumeSchedulingEvent(event);

        verify(jobRepository).save(job);
    }
}
