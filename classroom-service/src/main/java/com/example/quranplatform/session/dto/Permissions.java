package com.example.quranplatform.session.dto;

public record Permissions(boolean canEditSession, boolean canManageAttendance, boolean canFinalizeAttendance,
                          boolean canManageBlackboards, boolean canViewBlackboards, boolean canCreateCorrections,
                          boolean canViewCorrections, boolean canCreateAssignments, boolean canReviewAssignments,
                          boolean canReviewVerseActivity, boolean canSubmitVerseActivity, boolean canManageMemberships,
                          boolean canViewHistory) {}
