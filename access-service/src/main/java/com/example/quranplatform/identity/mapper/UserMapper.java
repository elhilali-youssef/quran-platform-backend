package com.example.quranplatform.identity.mapper;

import com.example.quranplatform.identity.dto.UserDto;
import com.example.quranplatform.identity.entity.AppUser;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {
    UserDto toDto(AppUser user);
}
