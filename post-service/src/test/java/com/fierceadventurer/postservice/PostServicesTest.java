package com.fierceadventurer.postservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fierceadventurer.postservice.client.AnalyticsClient;
import com.fierceadventurer.postservice.client.SocialAccountClient;
import com.fierceadventurer.postservice.dto.CreatePostVariantRequestDto;
import com.fierceadventurer.postservice.dto.PostRequestDto;
import com.fierceadventurer.postservice.dto.PostResponseDto;
import com.fierceadventurer.postservice.entity.Post;
import com.fierceadventurer.postservice.enums.PostStatus;
import com.fierceadventurer.postservice.events.AiGenerationCompletedEvent;
import com.fierceadventurer.postservice.listener.AiGenerationListener;
import com.fierceadventurer.postservice.mapper.PostRequestMapper;
import com.fierceadventurer.postservice.mapper.PostResponseMapper;
import com.fierceadventurer.postservice.mapper.PostVariantMapper;
import com.fierceadventurer.postservice.repository.MediaAssetRepository;
import com.fierceadventurer.postservice.repository.PostRepository;
import com.fierceadventurer.postservice.repository.PostVariantRepository;
import com.fierceadventurer.postservice.service.Impl.PostServiceImpl;
import com.fierceadventurer.postservice.service.Impl.PostVariantServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostServicesTest {
    @Mock PostRepository postRepository;
    @Mock PostRequestMapper postRequestMapper;
    @Mock PostResponseMapper postResponseMapper;
    @Mock PostVariantRepository postVariantRepository;
    @Mock PostVariantMapper postVariantMapper;
    @Mock MediaAssetRepository mediaAssetRepository;
    @Mock KafkaTemplate<String, com.fierceadventurer.postservice.events.VariantReadyForSchedulingEvent> kafkaTemplate;
    @Mock SocialAccountClient socialAccountClient;
    @Mock AnalyticsClient analyticsClient;

    @InjectMocks PostServiceImpl postService;
    @InjectMocks PostVariantServiceImpl postVariantService;

    @Test
    void createPostSetsOwnerAndDraftDefaults() {
        UUID userId = UUID.randomUUID();
        Post post = new Post();
        when(postRequestMapper.toEntity(any(PostRequestDto.class))).thenReturn(post);
        when(postRepository.save(post)).thenReturn(post);
        PostResponseDto expected = new PostResponseDto();
        when(postResponseMapper.toDto(post)).thenReturn(expected);

        assertEquals(expected, postService.createPost(new PostRequestDto(), userId));

        assertEquals(userId, post.getUserId());
        assertEquals(PostStatus.DRAFT, post.getStatus());
        org.junit.jupiter.api.Assertions.assertNotNull(post.getDatePosted());
        verify(postRepository).save(post);
    }

    @Test
    void postVariantCreationRejectsPostOwnedByAnotherUser() {
        UUID userId = UUID.randomUUID();
        UUID postId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        CreatePostVariantRequestDto request = new CreatePostVariantRequestDto();
        request.setSocialAccountId(accountId);
        Post post = new Post();
        post.setUserId(UUID.randomUUID());
        when(postRepository.findById(postId)).thenReturn(Optional.of(post));

        assertThrows(AccessDeniedException.class,
                () -> postVariantService.createNewVariant(postId, userId, request));

        verify(socialAccountClient).validateAccountOwnerShip(accountId, userId);
        verify(postVariantRepository, never()).save(any());
    }

    @Test
    void mediaAssetLookupRejectsMissingAsset() {
        // The media service is constructed separately because its mapper is a generated singleton.
        com.fierceadventurer.postservice.service.Impl.MediaAssetServiceImpl mediaService =
                new com.fierceadventurer.postservice.service.Impl.MediaAssetServiceImpl(postRepository, mediaAssetRepository);
        UUID assetId = UUID.randomUUID();
        when(mediaAssetRepository.findById(assetId)).thenReturn(Optional.empty());

        assertThrows(org.apache.kafka.common.errors.ResourceNotFoundException.class,
                () -> mediaService.getMediaAssetById(UUID.randomUUID(), assetId));
    }

    @Test
    void aiGenerationEventCreatesDraftPost() throws Exception {
        PostRepository repository = mock(PostRepository.class);
        AiGenerationListener listener = new AiGenerationListener(repository, new ObjectMapper());
        AiGenerationCompletedEvent event = new AiGenerationCompletedEvent();
        event.setPrompt("A prompt");
        event.setGeneratedContent("Generated content");
        event.setPlatform("LINKEDIN");
        event.setTimestamp("2026-12-13T10:00:00");

        listener.handleAiGeneration(new ObjectMapper().writeValueAsString(event));

        ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
        verify(repository).save(postCaptor.capture());
        assertEquals("A prompt", postCaptor.getValue().getTitle().replace("AI Draft", ""));
        assertEquals("Generated content", postCaptor.getValue().getContent());
        assertEquals(PostStatus.DRAFT, postCaptor.getValue().getStatus());
    }
}
