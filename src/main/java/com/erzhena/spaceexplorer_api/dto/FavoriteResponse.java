package com.erzhena.spaceexplorer_api.dto;

import com.erzhena.spaceexplorer_api.entity.Favorite;

import java.time.Instant;

public record FavoriteResponse(
        Long id,
        String note,
        Instant createdAt,
        ArticleResponse article
) {

    public static FavoriteResponse from(Favorite favorite) {
        return new FavoriteResponse(
                favorite.getId(),
                favorite.getNote(),
                favorite.getCreatedAt(),
                ArticleResponse.from(favorite.getArticle())
        );
    }
}
