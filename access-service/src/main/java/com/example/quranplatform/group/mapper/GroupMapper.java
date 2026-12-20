package com.example.quranplatform.group.mapper;

import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.group.entity.Group;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface GroupMapper {
    GroupInfo toInfo(Group group);
}
