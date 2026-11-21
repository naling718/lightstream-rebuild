package com.naling.lightstream.service;

import com.naling.lightstream.model.FileMetadata;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class FileShareServiceTest {
    private FileShareService fileShareService;
    private ObjectMapper objectMapper = JsonMapper.builder().build(); // No Spring injection here, so it needs to new itself

    @Mock
    private  FileStorageService fileStorageService;

    @Mock
    private ClaimCodeService claimCodeService;

    @BeforeEach
    void setup(){
        fileShareService = new FileShareService(fileStorageService, claimCodeService, objectMapper, 15);
    }

    @Test
    void shareUploadsAndReservesCode(){
        // Arrange
        MultipartFile file = new MockMultipartFile("file", "hell0.txt", "text/plain", "hello".getBytes());
        when(fileStorageService.upload(file)).thenReturn("obj-1");
        when(claimCodeService.reserve(anyString(), eq(Duration.ofMinutes(15)))).thenReturn("AB3K");

        // Act
        String code = fileShareService.share(1L, file);

        // Assert file storage
        verify(fileStorageService, times(1)).upload(eq(file));
        // Assert code claim service
        // - code
        assertEquals("AB3K", code);
        // - file
        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(claimCodeService).reserve(json.capture(), eq(Duration.ofMinutes(15)));
        assertEquals(new FileMetadata("obj-1", "hello.txt", "text/plain", "hello".length()),
                objectMapper.readValue(json.getValue(), FileMetadata.class));
    }

    void shareDeletesUploadWhenReserveFails(){
        // Arrange
        MultipartFile file = new MockMultipartFile("file", "hello.txt", "text/plain", "hello".getBytes());
        when(fileStorageService.upload(file)).thenReturn("obj-1");
        when(claimCodeService.reserve(anyString(), eq(Duration.ofMinutes(15)))).thenThrow(new IllegalStateException());

        // Act and assert
        assertThrows(IllegalStateException.class, () -> fileShareService.share(1L, file));
        verify(fileStorageService).delete("obj-1");
    }

    @Test
    void shareFallsBackWhenNameAndTypeMissing(){
        // Arrange
        MultipartFile file = new MockMultipartFile("file", null, null, "hello".getBytes());
        when(fileStorageService.upload(file)).thenReturn("obj-1");
        when(claimCodeService.reserve(anyString(), eq(Duration.ofMinutes(15)))).thenReturn("AB3K");
        // Act
        String code = fileShareService.share(1L, file);
        // Assert
        // - code
        assertEquals("AB3K", code);
        // - falls back name and type
        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(claimCodeService).reserve(json.capture(), eq(Duration.ofMinutes(15)));
        FileMetadata metadata = objectMapper.readValue(json.getValue(), FileMetadata.class);
        assertEquals("file", metadata.fileName());
        assertEquals("application/octet-stream", metadata.contentType());
    }

    @Test
    void claimReturnMetadata(){
        // Arrange
        String json = "{\"objKey\":\"obj-1\",\"fileName\":\"hello.txt\",\"contentType\":\"text/plain\",\"size\":5}";
        when(claimCodeService.consume("AB3K")).thenReturn(json);
        // Act
        FileMetadata resFile = fileShareService.claim("AB3K");
        // Assert
        assertEquals(new FileMetadata("obj-1", "hello.txt", "text/plain", 5),
                resFile);
    }

    @Test
    void claimUnknownCodeReturnsNull(){
        // Arrange
        when(claimCodeService.consume("AB3K")).thenReturn(null);
        // Act
        FileMetadata resFile = fileShareService.claim("AB3K");
        // Assert
        assertNull(resFile);
    }








}
