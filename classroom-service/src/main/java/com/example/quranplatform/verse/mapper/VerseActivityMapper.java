package com.example.quranplatform.verse.mapper;

import com.example.quranplatform.verse.dto.VerseActivityHistoryDto;
import com.example.quranplatform.verse.entity.VerseActivityStatusHistory;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface VerseActivityMapper {
    VerseActivityHistoryDto toHistoryDto(VerseActivityStatusHistory history);
}
