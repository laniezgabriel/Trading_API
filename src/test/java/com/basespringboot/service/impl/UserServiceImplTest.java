package com.basespringboot.service.impl;

import com.basespringboot.dto.RegisterDto;
import com.basespringboot.dto.UserDto;
import com.basespringboot.entity.AppUser;
import com.basespringboot.exception.BusinessRuleException;
import com.basespringboot.exception.ResourceNotFoundException;
import com.basespringboot.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private AppUserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @InjectMocks
    private UserServiceImpl service;

    @Test
    void register_storesHashedPasswordWithUserRole() {
        when(userRepository.existsByUsername("noaim")).thenReturn(false);
        when(passwordEncoder.encode("motdepasse1")).thenReturn("HASH");
        when(userRepository.save(any(AppUser.class))).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        UserDto created = service.register(new RegisterDto("noaim", "motdepasse1"));

        ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("HASH");
        assertThat(created.getId()).isEqualTo(1L);
        assertThat(created.getUsername()).isEqualTo("noaim");
        assertThat(created.getRole()).isEqualTo("USER");
    }

    @Test
    void register_duplicateUsername_throwsBusinessRule() {
        when(userRepository.existsByUsername("noaim")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterDto("noaim", "motdepasse1")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already taken");
        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void getByUsername_returnsUserWithoutPassword() {
        AppUser user = AppUser.builder().id(2L).username("gabriel").passwordHash("HASH").role("USER").build();
        when(userRepository.findByUsername("gabriel")).thenReturn(Optional.of(user));

        UserDto dto = service.getByUsername("gabriel");

        assertThat(dto.getUsername()).isEqualTo("gabriel");
        assertThat(dto.toString()).doesNotContain("HASH");
    }

    @Test
    void getByUsername_unknown_throwsNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByUsername("ghost"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
