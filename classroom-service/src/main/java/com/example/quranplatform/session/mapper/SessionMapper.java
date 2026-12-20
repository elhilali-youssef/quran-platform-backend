package com.example.quranplatform.session.mapper;

import com.example.quranplatform.session.dto.SessionDto;
import com.example.quranplatform.session.entity.Session;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SessionMapper {
    SessionDto toDto(Session session);
}
