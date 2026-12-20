package com.example.quranplatform.resource.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.resource.dto.CompleteUploadRequest;
import com.example.quranplatform.resource.dto.DownloadDto;
import com.example.quranplatform.resource.dto.ResourceDto;
import com.example.quranplatform.resource.dto.UploadIntentDto;
import com.example.quranplatform.resource.dto.UploadIntentRequest;
import com.example.quranplatform.resource.entity.Resource;

import java.util.List;
import java.util.UUID;

public interface ResourceService {
    UploadIntentDto createUploadIntent(CurrentUser actor, UploadIntentRequest req);
    ResourceDto completeUpload(CurrentUser actor, UUID resourceId, CompleteUploadRequest req);
    ResourceDto get(CurrentUser actor, UUID resourceId);
    Resource requireReadable(CurrentUser actor, UUID resourceId);
    DownloadDto download(CurrentUser actor, UUID resourceId);
    Resource requireAvailableOwned(CurrentUser actor, UUID resourceId);
    List<ResourceDto> listReadableForGroup(CurrentUser actor, UUID groupId);
}
