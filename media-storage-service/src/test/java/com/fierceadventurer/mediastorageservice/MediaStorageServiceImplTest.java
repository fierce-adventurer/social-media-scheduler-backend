package com.fierceadventurer.mediastorageservice;

import com.fierceadventurer.mediastorageservice.repository.MediaFileRepository;
import com.fierceadventurer.mediastorageservice.service.MediaStorageServiceImpl;
import io.minio.MinioClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MediaStorageServiceImplTest {
    @Mock MediaFileRepository mediaFileRepository;
    @Mock MinioClient minioClient;

    @InjectMocks MediaStorageServiceImpl service;

    @Test
    void uploadRejectsEmptyFileBeforeCallingStorage() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);

        assertThrows(IllegalArgumentException.class, () -> service.uploadFile(file, UUID.randomUUID()));

        verifyNoInteractions(mediaFileRepository, minioClient);
    }

    @Test
    void getFileReportsUnknownId() {
        UUID fileId = UUID.randomUUID();
        when(mediaFileRepository.findById(fileId)).thenReturn(java.util.Optional.empty());

        RuntimeException error = assertThrows(RuntimeException.class, () -> service.getFile(fileId));

        assertTrue(error.getMessage().contains(fileId.toString()));
        verifyNoInteractions(minioClient);
    }
}
