package com.deepshield.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.deepshield.entity.User;
import com.deepshield.exception.Exceptions.DuplicateVideoException;
import com.deepshield.mapper.VideoMapper;
import com.deepshield.repository.VideoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class VideoServiceTest {
    @Mock
    private VideoRepository videoRepository;
    @Mock
    private StorageService storageService;
    @Mock
    private VideoMapper videoMapper;
    @Mock
    private AuditService auditService;
    @InjectMocks
    private VideoService videoService;

    @Test
    void uploadRejectsDuplicateHash() {
        MockMultipartFile file = new MockMultipartFile("videoFile", "sample.mp4", "video/mp4", new byte[] {1});
        when(storageService.hash(file)).thenReturn("same-hash");
        when(videoRepository.existsByFileHash("same-hash")).thenReturn(true);

        assertThrows(DuplicateVideoException.class,
                () -> videoService.upload(file, new User(), "127.0.0.1", "JUnit"));
    }
}
