package com.erzhena.spaceexplorer_api.exception;

public class FavoriteAlreadyExistsException extends RuntimeException {

    public FavoriteAlreadyExistsException(Long articleId) {
        super("Article %d is already in favorites".formatted(articleId));
    }
}
