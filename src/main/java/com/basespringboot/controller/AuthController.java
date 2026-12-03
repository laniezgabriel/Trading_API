package com.basespringboot.controller;

import com.basespringboot.dto.RegisterDto;
import com.basespringboot.dto.UserDto;
import com.basespringboot.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto register(@Valid @RequestBody RegisterDto dto) {
        return userService.register(dto);
    }

    /** Who am I: also the way to check a username / password pair (401 when wrong). */
    @GetMapping("/me")
    public UserDto me(Authentication authentication) {
        return userService.getByUsername(authentication.getName());
    }
}
