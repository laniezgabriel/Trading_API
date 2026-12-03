package com.basespringboot.service.impl;

import com.basespringboot.dto.RegisterDto;
import com.basespringboot.dto.UserDto;
import com.basespringboot.entity.AppUser;
import com.basespringboot.exception.BusinessRuleException;
import com.basespringboot.exception.ResourceNotFoundException;
import com.basespringboot.repository.AppUserRepository;
import com.basespringboot.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {

    static final String DEFAULT_ROLE = "USER";

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UserDto register(RegisterDto dto) {
        if (userRepository.existsByUsername(dto.getUsername())) {
            throw new BusinessRuleException("Username '" + dto.getUsername() + "' is already taken");
        }
        AppUser user = AppUser.builder()
                .username(dto.getUsername())
                .passwordHash(passwordEncoder.encode(dto.getPassword()))
                .role(DEFAULT_ROLE)
                .build();
        return toDto(userRepository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDto getByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(this::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("User '" + username + "' not found"));
    }

    private UserDto toDto(AppUser user) {
        return UserDto.builder().id(user.getId()).username(user.getUsername()).role(user.getRole()).build();
    }
}
