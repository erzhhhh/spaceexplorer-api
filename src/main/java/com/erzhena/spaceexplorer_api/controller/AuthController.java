package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.dto.CreateRegisterRequest;
import com.erzhena.spaceexplorer_api.dto.UserResponse;
import com.erzhena.spaceexplorer_api.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody CreateRegisterRequest createRegisterRequest) {
        return userService.register(createRegisterRequest);
    }
}
