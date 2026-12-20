package com.example.quranplatform.group;

import com.example.quranplatform.group.entity.Group;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.group.mapper.GroupMapper;
import com.example.quranplatform.identity.dto.UserDto;
import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.entity.UserStatus;
import com.example.quranplatform.identity.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MapperUnitTest {

    @Test
    void mapstructMappersConvertEnumsAndValueObjects() {
        UUID id = UUID.randomUUID();

        AppUser user = new AppUser();
        user.setId(id);
        user.setEmail("student@example.test");
        user.setFullName("Student");
        user.setStatus(UserStatus.ACTIVE);
        UserDto userDto = Mappers.getMapper(UserMapper.class).toDto(user);
        assertThat(userDto.id()).isEqualTo(id);
        assertThat(userDto.status()).isEqualTo("ACTIVE");

        Group group = new Group();
        group.setId(id);
        group.setName("Group A");
        group.setTimezone("Asia/Riyadh");
        group.setStatus(GroupStatus.ACTIVE);
        var groupInfo = Mappers.getMapper(GroupMapper.class).toInfo(group);
        assertThat(groupInfo.name()).isEqualTo("Group A");
        assertThat(groupInfo.status()).isEqualTo(GroupStatus.ACTIVE);
    }
}
