package com.linkgather.community.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record NotePublishRequest(@NotBlank @Size(max = 100) String title,
                                 @NotBlank @Size(max = 5000) String content,
                                 @Size(max = 6) List<String> images,
                                 Long shopId,
                                 Long activityId) {
}
