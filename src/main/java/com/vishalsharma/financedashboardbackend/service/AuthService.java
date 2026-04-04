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

/*
 * this is the bouncer and the welcoming committee for the app.
 * it handles signing people up and checking their passwords when they log in.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;

    public AuthResponse register(RegisterRequest request) {

        /*
         * make sure nobody is trying to use an email or username that is already taken.
         * if they are, crash early and tell them exactly why.
         */
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AppException("Email already in use", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AppException("Username already taken", HttpStatus.CONFLICT);
        }

        /*
         * build the new user object.
         * notice we strictly force the role to VIEWER here.
         * nobody gets to secretly make themselves an admin through the public signup form!
         */
        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.VIEWER)
                .active(true)
                .build();

        /*
         * actually save them to the database
         */
        userRepository.save(user);

        /*
         * grab the user details and generate a shiny new jwt token right away.
         * this way the user is instantly logged in and doesn't have to type their password again.
         */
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
            /*
             * throw the email and password at spring security's built-in bouncer (authentication manager).
             * if the password is correct, it quietly succeeds. if not, it throws a fit (an exception).
             */
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );
        } catch (InternalAuthenticationServiceException e) {
            /*
             * catch the weird internal exceptions spring throws.
             * we unwrap the root cause to see if the account was disabled,
             * and translate it into a clean, readable error for the frontend.
             */
            if (e.getCause() instanceof DisabledException) {
                throw new AppException(
                        "Account is disabled. Please contact administrator.",
                        HttpStatus.UNAUTHORIZED);
            }
            throw new AppException(
                    "Authentication failed. Please try again.",
                    HttpStatus.UNAUTHORIZED);
        } catch (BadCredentialsException e) {
            /*
             * they just typed the wrong password or email
             */
            throw new AppException(
                    "Invalid email or password",
                    HttpStatus.UNAUTHORIZED);
        } catch (DisabledException e) {
            /*
             * the account exists but an admin flipped their active switch to false
             */
            throw new AppException(
                    "Account is disabled. Please contact administrator.",
                    HttpStatus.UNAUTHORIZED);
        }

        /*
         * if we survived the bouncer without crashing, grab the actual user from the database
         */
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new AppException("User not found", HttpStatus.NOT_FOUND));

        /*
         * generate a fresh token for this new session and pack it into a nice response
         */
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