package com.structify.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

/**
 * Handles file uploads (profile photos, portfolio images, contractor license docs).
 * Uses Supabase Storage when credentials are configured, otherwise stores files safely
 * under local ./uploads directory so localhost works with zero external setup.
 */
@Service
public class FileStorageService {

    private static final Logger logger = LoggerFactory.getLogger(FileStorageService.class);
    private static final long MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final Set<String> DOC_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "pdf");

    @Value("${structify.upload.dir:./uploads}")
    private String uploadDir;

    @Value("${supabase.url:}")
    private String supabaseUrl;

    @Value("${supabase.service-key:}")
    private String supabaseServiceKey;

    @Value("${supabase.storage.bucket:structify-uploads}")
    private String supabaseBucket;

    private final RestTemplate restTemplate = new RestTemplate();

    public String storeImage(MultipartFile file, String folder) {
        return store(file, folder, IMAGE_EXTENSIONS, "image");
    }

    public String storeDocument(MultipartFile file, String folder) {
        return store(file, folder, DOC_EXTENSIONS, "document");
    }

    private String store(MultipartFile file, String folder, Set<String> allowedExtensions, String label) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Uploaded " + label + " exceeds the 5 MB limit.");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
        String ext = extractExtension(originalName);
        if (!allowedExtensions.contains(ext)) {
            throw new IllegalArgumentException("Unsupported " + label + " format. Allowed: " + String.join(", ", allowedExtensions));
        }

        String safeFolder = folder.replaceAll("[^a-zA-Z0-9_-]", "");
        if (safeFolder.isEmpty()) {
            safeFolder = "misc";
        }
        String fileName = UUID.randomUUID() + "." + ext;
        String objectPath = safeFolder + "/" + fileName;

        // 1. Try Supabase Storage in production if configured
        if (isSupabaseStorageConfigured()) {
            try {
                String uploadUrl = supabaseUrl.replaceAll("/+$", "") + "/storage/v1/object/" + supabaseBucket + "/" + objectPath;
                HttpHeaders headers = new HttpHeaders();
                headers.setBearerAuth(supabaseServiceKey);
                headers.set("apikey", supabaseServiceKey);
                String contentType = file.getContentType() != null ? file.getContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;
                headers.setContentType(MediaType.parseMediaType(contentType));
                headers.set("x-upsert", "true");

                HttpEntity<byte[]> entity = new HttpEntity<>(file.getBytes(), headers);
                ResponseEntity<String> response = restTemplate.exchange(uploadUrl, HttpMethod.POST, entity, String.class);
                if (response.getStatusCode().is2xxSuccessful()) {
                    return supabaseUrl.replaceAll("/+$", "") + "/storage/v1/object/public/" + supabaseBucket + "/" + objectPath;
                }
            } catch (Exception e) {
                logger.warn("Supabase Storage upload failed, falling back to local storage: {}", e.getMessage());
            }
        }

        // 2. Local filesystem storage (default for localhost)
        try {
            Path targetDir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(safeFolder);
            Files.createDirectories(targetDir);
            Path targetFile = targetDir.resolve(fileName).normalize();
            if (!targetFile.startsWith(targetDir)) {
                throw new SecurityException("Invalid file upload path.");
            }
            Files.copy(file.getInputStream(), targetFile, StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + objectPath;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save uploaded " + label + ".", e);
        }
    }

    private boolean isSupabaseStorageConfigured() {
        return supabaseUrl != null && !supabaseUrl.isBlank()
                && !supabaseUrl.contains("your-project.supabase.co")
                && supabaseServiceKey != null && !supabaseServiceKey.isBlank();
    }

    private String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase().trim();
    }
}
