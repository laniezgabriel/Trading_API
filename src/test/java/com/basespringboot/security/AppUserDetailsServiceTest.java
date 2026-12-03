package com.basespringboot.security;

import com.basespringboot.entity.AppUser;
import com.basespringboot.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppUserDetailsServiceTest {

    @Mock
    private AppUserRepository userRepository;
    @InjectMocks
    private AppUserDetailsService service;

    @Test
    void loadUserByUsername_exposesHashAndRolePrefix() {
        AppUser user = AppUser.builder().id(1L).username("noaim").passwordHash("HASH").role("USER").build();
        when(userRepository.findByUsername("noaim")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("noaim");

        assertThat(details.getUsername()).isEqualTo("noaim");
        assertThat(details.getPassword()).isEqualTo("HASH");
        assertThat(details.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_USER");
    }

    @Test
    void loadUserByUsername_unknown_throwsUsernameNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
