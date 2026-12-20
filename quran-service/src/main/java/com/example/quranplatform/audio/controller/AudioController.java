package com.example.quranplatform.audio.controller;

import com.example.quranplatform.audio.dto.PlaybackPlan;
import com.example.quranplatform.audio.dto.ReciterDto;
import com.example.quranplatform.audio.service.AudioService;
import com.example.quranplatform.common.security.CurrentUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/quran")
@RequiredArgsConstructor
@Tag(name = "Quran audio playback")
public class AudioController {
    private final AudioService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/reciters")
    public List<ReciterDto> reciters(@RequestParam(required = false) UUID editionId) {
        return service.listReciters(currentUserService.requireCurrentUser(), editionId);
    }

    @GetMapping("/audio/resolve")
    public PlaybackPlan resolve(@RequestParam UUID editionId, @RequestParam UUID reciterId,
                                             @RequestParam int surah, @RequestParam int fromAyah, @RequestParam int toAyah) {
        return service.resolvePlayback(currentUserService.requireCurrentUser(), editionId, reciterId, surah, fromAyah, toAyah);
    }
}
