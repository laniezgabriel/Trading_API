package com.basespringboot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterDto {

    @NotBlank(message = "username is required")
    @Size(min = 3, max = 50, message = "username must contain 3 to 50 characters")
    private String username;

    // BCrypt only uses the first 72 bytes, so longer passwords are refused.
    @ToString.Exclude
    @NotBlank(message = "password is required")
    @Size(min = 8, max = 72, message = "password must contain 8 to 72 characters")
    private String password;
}
