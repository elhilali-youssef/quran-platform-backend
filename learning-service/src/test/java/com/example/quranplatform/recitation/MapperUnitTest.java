package com.example.quranplatform.recitation;

import com.example.quranplatform.recitation.entity.CorrectionStatusHistory;
import com.example.quranplatform.recitation.entity.TajweedRule;
import com.example.quranplatform.recitation.mapper.RecitationMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MapperUnitTest {

    @Test
    void recitationMapperConvertsRuleAndStatusHistory() {
        UUID id = UUID.randomUUID();
        TajweedRule rule = new TajweedRule();
        rule.setId(id);
        rule.setCode("MADD");
        rule.setActive(true);
        rule.setSortOrder(5);
        var ruleDto = Mappers.getMapper(RecitationMapper.class).toRuleDto(rule);
        assertThat(ruleDto.code()).isEqualTo("MADD");
        assertThat(ruleDto.sortOrder()).isEqualTo(5);

        CorrectionStatusHistory history = new CorrectionStatusHistory();
        history.setId(id);
        history.setFromStatus("DRAFT");
        history.setToStatus("OPEN");
        var historyDto = Mappers.getMapper(RecitationMapper.class).toHistoryDto(history);
        assertThat(historyDto.id()).isEqualTo(id);
        assertThat(historyDto.toStatus()).isEqualTo("OPEN");
    }
}
