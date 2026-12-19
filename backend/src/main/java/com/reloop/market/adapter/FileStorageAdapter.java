package com.reloop.market.adapter;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageAdapter {
    StoredFile storeImage(MultipartFile file);
    Resource loadAsResource(String filename);
    void deleteIfExists(String fileUrl);

    record StoredFile(
        String storedFilename,
        String fileUrl,
        String originalFilename,
        String contentType,
        long size
    ) {}
}
