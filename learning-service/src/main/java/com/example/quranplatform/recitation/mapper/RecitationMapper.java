package com.example.quranplatform.recitation.mapper;

import com.example.quranplatform.recitation.dto.StatusHistoryDto;
import com.example.quranplatform.recitation.dto.TajweedRuleDto;
import com.example.quranplatform.recitation.entity.CorrectionStatusHistory;
import com.example.quranplatform.recitation.entity.TajweedRule;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface RecitationMapper {
    TajweedRuleDto toRuleDto(TajweedRule rule);

    StatusHistoryDto toHistoryDto(CorrectionStatusHistory history);
}
