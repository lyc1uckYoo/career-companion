package com.careercompanion.recruitment.storage.web;

import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PublicEndpoint;
import com.careercompanion.framework.auth.RequirePermission;
import com.careercompanion.recruitment.storage.application.LocalImageStorageService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@RestController
@Profile("identity")
@RequestMapping("/api")
public class ImageFileController {

    private final LocalImageStorageService storage;

    public ImageFileController(LocalImageStorageService storage) {
        this.storage = storage;
    }

    @PostMapping(
            path = {"/files/images", "/common/upload"},
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @RequirePermission(Permission.IDENTITY_SELF_READ)
    public ImageUploadView upload(@RequestParam("file") MultipartFile file) {
        var stored = storage.store(file);
        return new ImageUploadView(
                "/api/public/files/" + stored.storageName(),
                stored.size()
        );
    }

    @GetMapping("/public/files/{storageName:.+}")
    @PublicEndpoint
    public ResponseEntity<byte[]> read(
            @PathVariable String storageName
    ) {
        var file = storage.load(storageName);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365))
                        .cachePublic()
                        .immutable())
                .body(file.bytes());
    }

    public record ImageUploadView(String url, long size) {
    }
}
