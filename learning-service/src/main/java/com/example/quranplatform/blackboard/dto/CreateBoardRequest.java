package com.example.quranplatform.blackboard.dto;

import com.example.quranplatform.blackboard.entity.BlackboardVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBoardRequest(@NotBlank @Size(max = 250) String title, BlackboardVisibility visibility) {}
