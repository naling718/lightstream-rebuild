package com.naling.lightstream.service;


import com.naling.lightstream.model.FileMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Service
public class FileShareService {
    private final FileStorageService fileStorageService;
    private final ClaimCodeService claimCodeService;
    private final ObjectMapper objectMapper;
    private final long ttlMinutes;

    public FileShareService(FileStorageService fileStorageService, ClaimCodeService claimCodeService, ObjectMapper objectMapper,
                            @Value("${lightstream.file.ttl-minutes}") long ttlMinutes){
        this.fileStorageService = fileStorageService;
        this.claimCodeService = claimCodeService;
        this.objectMapper = objectMapper;
        this.ttlMinutes = ttlMinutes;
    }

    public String share(Long userId, MultipartFile file){
        String objKey = fileStorageService.upload(file);
        // some clients send a file without a name or type, ContentDisposition...filename(null) would fail when the file is claimed
        String fileName = StringUtils.hasText(file.getOriginalFilename()) ? file.getOriginalFilename() : "file";
        String contentType = StringUtils.hasText(file.getContentType()) ? file.getContentType() : "application/octet-stream";// it represents unknown
        String code = null;
        try {
            FileMetadata metadata = new FileMetadata(objKey, fileName, contentType, file.getSize());
            String json = objectMapper.writeValueAsString(metadata);
            code = claimCodeService.reserve(json, Duration.ofMinutes(ttlMinutes));
            return code;
        } catch (RuntimeException e){
            // Delete the code in redis and the file in rustfs
            if (code != null){
                claimCodeService.consume(code);
            }
            fileStorageService.delete(objKey);
            throw e;
        }

    }

    public FileMetadata claim(String code){
        String json = claimCodeService.consume(code);
        if (json == null) {
            return null;
        }
        return objectMapper.readValue(json, FileMetadata.class);
    }
}
