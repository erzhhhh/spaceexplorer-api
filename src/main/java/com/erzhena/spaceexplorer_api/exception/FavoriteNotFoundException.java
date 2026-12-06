package com.erzhena.spaceexplorer_api.exception;

public class FavoriteNotFoundException extends RuntimeException {

    public FavoriteNotFoundException(Long id) {
        super("Favorite %d not found".formatted(id));
    }
}
