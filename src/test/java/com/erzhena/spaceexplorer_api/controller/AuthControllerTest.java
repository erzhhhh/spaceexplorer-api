package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.dto.CreateRegisterRequest;
import com.erzhena.spaceexplorer_api.dto.UserResponse;
import com.erzhena.spaceexplorer_api.entity.Role;
import com.erzhena.spaceexplorer_api.exception.EmailAlreadyTakenException;
import com.erzhena.spaceexplorer_api.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    UserService service;

    private static final UserResponse USER = new UserResponse(
            7L,
            "anna@example.com",
            Role.USER,
            Instant.parse("2026-09-05T12:00:00Z")
    );

    @Test
    void registerReturnsUserAsJson() {
        when(service.register(new CreateRegisterRequest("anna@example.com", "qwerty123"))).thenReturn(USER);

        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "anna@example.com", "password": "qwerty123"}
                        """))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isStrictlyEqualTo("""
                            {
                              "id": 7,
                              "email": "anna@example.com",
                              "role": "USER",
                              "createdAt": "2026-09-05T12:00:00Z"
                            }
                        """);
    }

    @Test
    void registerReturns400WhenNonEmail() {
        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                            {
                                "email": "Merry Christmas",
                                "password": "qwerty123"
                            }
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(service);
    }

    @Test
    void registerReturns400WhenShortPassword() {
        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                            {
                                "email": "aNNa@example.com",
                                "password": "qwerty"
                            }
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(service);
    }

    @Test
    void registerReturns409WhenEmailAlreadyTaken() {
        when(service.register(any())).thenThrow(new EmailAlreadyTakenException("anna@example.com"));

        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                            {
                                "email": "anna@example.com",
                                "password": "qwerty123"
                            }
                        """))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.title").isEqualTo("Email is already taken");
    }
}