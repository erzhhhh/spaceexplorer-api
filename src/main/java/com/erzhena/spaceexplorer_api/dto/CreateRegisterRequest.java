package com.erzhena.spaceexplorer_api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRegisterRequest(
        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        // bcrypt обрезает пароль на 72 байтах — это 72 латинских или 36 кириллических символа
        @NotBlank
        @Size(min = 8, max = 36)
        String password
) {

    // CreateRegisterRequest — это record, и Java генерирует для него toString() со всеми полями. Если кто-то напишет
    // log.info("Register: {}", request), пароль попадёт в логи открытым текстом
    @Override
    public String toString() {
        return "CreateRegisterRequest[email=%s, password=***]".formatted(email);
    }
}
