package com.documentorganizer.service;

import java.nio.charset.StandardCharsets;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.documentorganizer.dto.RegisterRequest;
import com.documentorganizer.dto.UserResponse;
import com.documentorganizer.entity.AppUser;
import com.documentorganizer.exception.UsernameAlreadyExistsException;
import com.documentorganizer.repository.UserRepository;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes");
        }
        if (userRepository.existsByUsername(request.username())) {
            throw new UsernameAlreadyExistsException();
        }
        try {
            var user = userRepository.saveAndFlush(new AppUser(request.username(), passwordEncoder.encode(request.password())));
            return new UserResponse(user.getUsername());
        } catch (DataIntegrityViolationException ex) {
            // The unique constraint also protects concurrent registrations of the same username.
            throw new UsernameAlreadyExistsException();
        }
    }
}
