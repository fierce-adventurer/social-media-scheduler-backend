package com.fierceadventurer.aiservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fierceadventurer.aiservice.client.AnalyticsClient;
import com.fierceadventurer.aiservice.client.MediaServiceClient;
import com.fierceadventurer.aiservice.dto.GenerateRequestDto;
import com.fierceadventurer.aiservice.service.AiGenerationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiGenerationServiceTest {
    @Mock ChatClient chatClient;
    @Mock MediaServiceClient mediaServiceClient;
    @Mock AnalyticsClient analyticsClient;
    @Mock KafkaTemplate<String, String> kafkaTemplate;
    @Mock ObjectMapper objectMapper;

    @InjectMocks AiGenerationServiceImpl service;

    @Test
    void generationProviderFailureReturnsFallbackWithoutPublishingEvent() {
        GenerateRequestDto request = new GenerateRequestDto();
        request.setPrompt("Write a post about testing");
        request.setSocialAccountId(UUID.randomUUID());
        when(analyticsClient.getRelevantContext(request.getSocialAccountId(), request.getPrompt()))
                .thenReturn(java.util.List.of());
        when(chatClient.prompt()).thenThrow(new IllegalStateException("provider unavailable"));

        var result = service.generateContent(request);

        assertTrue(result.getContent().contains("Error generating content"));
        verifyNoInteractions(mediaServiceClient, kafkaTemplate);
    }
}
