package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.*;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.exception.AppException;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import com.vishalsharma.financedashboardbackend.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;

    public AuthResponse register(RegisterRequest request) {

        // duplicate check username and email must be unique
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AppException("Email already in use", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AppException("Username already taken", HttpStatus.CONFLICT);
        }

        // create new user with given details
        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.VIEWER) // new user will always be a VIEWER, only Existing ADMIN can promote it
                .active(true)
                .build();

//        save the user
        userRepository.save(user);

//        directly generate JWT so that user need not to login again
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
        String token = jwtService.generateToken(userDetails);

        return AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }

//    public AuthResponse login(LoginRequest request) {
//        try {
//            authenticationManager.authenticate(
//                    new UsernamePasswordAuthenticationToken(
//                            request.getEmail(),
//                            request.getPassword()
//                    )
//            );
//        } catch (InternalAuthenticationServiceException e) {
//            throw new AppException(
//                    "Account is disabled. Please contact administrator.",
//                    HttpStatus.UNAUTHORIZED);
//        } catch (BadCredentialsException e) {
//            throw new AppException(
//                    "Invalid email or password",
//                    HttpStatus.UNAUTHORIZED);
//        }
//
//        User user = userRepository.findByEmail(request.getEmail())
//                .orElseThrow(() -> new AppException("User not found", HttpStatus.NOT_FOUND));
//
//        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
//        String token = jwtService.generateToken(userDetails);
//
//        return AuthResponse.builder()
//                .token(token)
//                .username(user.getUsername())
//                .email(user.getEmail())
//                .role(user.getRole())
//                .build();
//    }


    public AuthResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );
        } catch (InternalAuthenticationServiceException e) {
            // Unwrap the root cause
            if (e.getCause() instanceof DisabledException) {
                throw new AppException(
                        "Account is disabled. Please contact administrator.",
                        HttpStatus.UNAUTHORIZED);
            }
            throw new AppException(
                    "Authentication failed. Please try again.",
                    HttpStatus.UNAUTHORIZED);
        } catch (BadCredentialsException e) {
            throw new AppException(
                    "Invalid email or password",
                    HttpStatus.UNAUTHORIZED);
        } catch (DisabledException e) {
            throw new AppException(
                    "Account is disabled. Please contact administrator.",
                    HttpStatus.UNAUTHORIZED);
        }

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new AppException("User not found", HttpStatus.NOT_FOUND));

        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
        String token = jwtService.generateToken(userDetails);

        return AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }
}