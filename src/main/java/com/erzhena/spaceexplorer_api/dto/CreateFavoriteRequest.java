package com.erzhena.spaceexplorer_api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// При добавлении в избранное можно сразу передать заметку
// Позже заметку можно добавить, изменить или стереть
public record CreateFavoriteRequest(
        @NotNull Long articleId,
        @Size(max = 500) String note
) {
}
