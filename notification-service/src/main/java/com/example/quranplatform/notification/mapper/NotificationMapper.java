package com.example.quranplatform.notification.mapper;

import com.example.quranplatform.notification.dto.DeliveryAttemptDto;
import com.example.quranplatform.notification.dto.NotificationDto;
import com.example.quranplatform.notification.entity.Notification;
import com.example.quranplatform.notification.entity.NotificationDeliveryAttempt;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

@Mapper(componentModel = "spring")
public abstract class NotificationMapper {
    @Autowired
    protected ObjectMapper objectMapper;

    @Mapping(target = "data", source = "dataJson", qualifiedByName = "parseData")
    @Mapping(target = "read", expression = "java(notification.getReadAt() != null)")
    public abstract NotificationDto toDto(Notification notification);

    public abstract DeliveryAttemptDto toAttemptDto(NotificationDeliveryAttempt attempt);

    @Named("parseData")
    protected Map<String, Object> parseData(String dataJson) {
        if (dataJson == null || dataJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(dataJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
