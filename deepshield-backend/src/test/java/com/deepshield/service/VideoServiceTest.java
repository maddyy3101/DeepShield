package com.deepshield.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import com.deepshield.entity.Video.MediaType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.multipart.MultipartFile;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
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

    @ParameterizedTest
    @ValueSource(strings = {"jpg", "png", "mp4"})
    void uploadStoresMediaType(String extension) throws Exception {
        boolean image = !extension.equals("mp4");
        var bytes = new ByteArrayOutputStream();
        if (image) {
            ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), extension, bytes);
        } else {
            bytes.write(1);
        }
        var file = new MockMultipartFile("file", "sample." + extension, null, bytes.toByteArray());
        when(storageService.hash(file)).thenReturn("hash");
        when(videoRepository.save(any(Video.class))).thenAnswer(invocation -> {
            Video video = invocation.getArgument(0);
            assertEquals(image ? MediaType.IMAGE : MediaType.VIDEO, video.getMediaType());
            return video;
        });

        videoService.upload(file, new User(), "127.0.0.1", "JUnit");
    }

    @ParameterizedTest
    @ValueSource(strings = {"fake.jpg", "sample.gif", "notes.txt"})
    void rejectsUnsupportedContent(String filename) {
        var file = new MockMultipartFile("file", filename, null, new byte[] {1});
        assertThrows(IllegalArgumentException.class,
                () -> videoService.upload(file, new User(), "127.0.0.1", "JUnit"));
    }

    @Test
    void rejectsPhotoOverLimit() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("sample.png");
        when(file.getSize()).thenReturn(50L * 1024 * 1024 + 1);
        var error = assertThrows(IllegalArgumentException.class,
                () -> videoService.upload(file, new User(), "127.0.0.1", "JUnit"));
        assertEquals("Image exceeds 50 MB", error.getMessage());
    }
}
