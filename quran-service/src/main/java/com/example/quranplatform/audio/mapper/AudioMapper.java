package com.example.quranplatform.audio.mapper;

import com.example.quranplatform.audio.dto.AttributionDto;
import com.example.quranplatform.audio.dto.ReciterDto;
import com.example.quranplatform.audio.entity.AudioSourceAttribution;
import com.example.quranplatform.audio.entity.Reciter;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AudioMapper {
    ReciterDto toReciterDto(Reciter reciter);

    AttributionDto toAttributionDto(AudioSourceAttribution attribution);
}
