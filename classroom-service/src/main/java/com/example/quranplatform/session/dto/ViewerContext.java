package com.example.quranplatform.session.dto;

import java.util.List;
import java.util.UUID;

public record ViewerContext(UUID userId, String fullName, List<String> rolesInGroup, boolean platformAdmin,
                            boolean activeStudent, boolean canTeach, boolean canCoordinate) {}
