package com.example.quranplatform.audio;

import com.example.quranplatform.audio.entity.Reciter;
import com.example.quranplatform.audio.mapper.AudioMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MapperUnitTest {

    @Test
    void audioMapperConvertsReciter() {
        UUID id = UUID.randomUUID();
        Reciter reciter = new Reciter();
        reciter.setId(id);
        reciter.setCode("reciter-1");
        reciter.setNameAr("قارئ");
        reciter.setNameEn("Reciter");
        reciter.setActive(true);
        var dto = Mappers.getMapper(AudioMapper.class).toReciterDto(reciter);
        assertThat(dto.code()).isEqualTo("reciter-1");
        assertThat(dto.active()).isTrue();
    }
}
