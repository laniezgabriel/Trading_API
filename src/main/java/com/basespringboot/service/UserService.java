package com.basespringboot.service;

import com.basespringboot.dto.RegisterDto;
import com.basespringboot.dto.UserDto;

public interface UserService {

    UserDto register(RegisterDto dto);

    UserDto getByUsername(String username);
}
