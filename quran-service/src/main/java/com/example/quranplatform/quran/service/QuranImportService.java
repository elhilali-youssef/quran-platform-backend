package com.example.quranplatform.quran.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.quran.dto.DatasetDto;
import com.example.quranplatform.quran.dto.ImportCommand;
import com.example.quranplatform.quran.dto.ImportResult;

import java.util.List;
import java.util.UUID;

public interface QuranImportService {
    ImportResult importDataset(CurrentUser actor, byte[] bytes, ImportCommand cmd);
    DatasetDto publish(CurrentUser actor, UUID datasetId);
    List<DatasetDto> listDatasets(CurrentUser actor);
    DatasetDto getDataset(CurrentUser actor, UUID datasetId);
}
