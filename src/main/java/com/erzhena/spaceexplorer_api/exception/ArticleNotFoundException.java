package com.erzhena.spaceexplorer_api.exception;

public class ArticleNotFoundException extends RuntimeException {

    public ArticleNotFoundException(Long id) {
        super("Article %d not found".formatted(id));
    }
}
