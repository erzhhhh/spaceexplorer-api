package com.erzhena.spaceexplorer_api.dto;

import com.erzhena.spaceexplorer_api.exception.InvalidCursorException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

public record ArticleCursor(Instant publishedAt, long id) {

    public String encode() {
        String raw = publishedAt.toString() + "_" + id;

        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static ArticleCursor decode(String value) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
            int sep = raw.indexOf('_');
            return new ArticleCursor(
                    Instant.parse(raw.substring(0, sep)),
                    Long.parseLong(raw.substring(sep + 1)));
        } catch (RuntimeException e) {
            throw new InvalidCursorException(value);
        }
    }
}