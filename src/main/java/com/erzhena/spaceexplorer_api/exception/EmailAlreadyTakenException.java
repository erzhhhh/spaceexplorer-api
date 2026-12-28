package com.erzhena.spaceexplorer_api.exception;

public class EmailAlreadyTakenException extends RuntimeException {

    public EmailAlreadyTakenException(String email) {
        super("Email %s is already taken".formatted(email));
    }
}
