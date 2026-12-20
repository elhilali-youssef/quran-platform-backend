package com.example.quranplatform.quran.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.quran.dto.DatasetDto;
import com.example.quranplatform.quran.dto.ImportCommand;
import com.example.quranplatform.quran.dto.ImportResult;
import com.example.quranplatform.quran.service.QuranImportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/quran")
@RequiredArgsConstructor
@Tag(name = "Admin - Quran datasets")
public class AdminQuranController {
    private final QuranImportService importService;
    private final CurrentUserService currentUserService;

    @PostMapping(value = "/imports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportResult> importDataset(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "kfgqpc-warsh-json") String provider,
            @RequestParam String editionCode,
            @RequestParam String editionName,
            @RequestParam(defaultValue = "WARSH") String riwayahCode,
            @RequestParam String versionLabel,
            @RequestParam String sourceName,
            @RequestParam(required = false) String sourceVersion,
            @RequestParam(required = false) String sourceUrl,
            @RequestParam String licenseName,
            @RequestParam(required = false) String licenseUrl,
            @RequestParam String attribution,
            @RequestParam(required = false) String declaredTotalAyahs) throws IOException {
        var actor = currentUserService.requirePlatformAdmin();
        var result = importService.importDataset(actor, file.getBytes(), new ImportCommand(provider, editionCode,
                editionName, riwayahCode, versionLabel, sourceName, sourceVersion, sourceUrl, licenseName, licenseUrl,
                attribution, declaredTotalAyahs));
        if (result.passed()) {
            return ResponseEntity.created(URI.create("/api/v1/admin/quran/datasets/" + result.dataset().id())).body(result);
        }
        return ResponseEntity.unprocessableEntity().body(result);
    }

    @GetMapping("/datasets")
    public List<DatasetDto> datasets() {
        return importService.listDatasets(currentUserService.requirePlatformAdmin());
    }

    @GetMapping("/datasets/{datasetId}")
    public DatasetDto dataset(@PathVariable UUID datasetId) {
        return importService.getDataset(currentUserService.requirePlatformAdmin(), datasetId);
    }

    @PostMapping("/datasets/{datasetId}/publish")
    public DatasetDto publish(@PathVariable UUID datasetId) {
        return importService.publish(currentUserService.requirePlatformAdmin(), datasetId);
    }
}
