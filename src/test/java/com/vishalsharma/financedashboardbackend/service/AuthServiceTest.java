package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.AuthResponse;
import com.vishalsharma.financedashboardbackend.dto.LoginRequest;
import com.vishalsharma.financedashboardbackend.dto.RegisterRequest;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.exception.AppException;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import com.vishalsharma.financedashboardbackend.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

// Telling JUnit: "Hey, we are faking the database and security stuff here.
// Don't actually boot up the server or connect to MySQL."
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    // These are my fake tools. Whenever my code tries to talk to the database
    // or generate a real token, it will talk to these fakes instead.
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private UserDetailsService userDetailsService;

    // This is the REAL code I'm actually testing.
    // Mockito is smart enough to take all those fakes above and shove them inside this service.
    @InjectMocks
    private AuthService authService;

    // Empty boxes to hold the dummy data I'll use in my tests.
    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;
    private User mockUser;

    // Run this before every single test so I always start with fresh data.
    // If I don't do this, one test might mess up the data for the next test.
    @BeforeEach
    void setUp() {
        // Dummy data someone might type into a signup form
        registerRequest = new RegisterRequest();
        registerRequest.setUsername("vishal_sharma");
        registerRequest.setEmail("vishal.sharma@finance.com");
        registerRequest.setPassword("vishal123");

        // Dummy data for a login form
        loginRequest = new LoginRequest();
        loginRequest.setEmail("vishal.sharma@finance.com");
        loginRequest.setPassword("vishal123");

        // What the user looks like AFTER it gets saved to the fake database
        mockUser = User.builder()
                .id(3L) // changed from 1 to 3
                .username("vishal_sharma")
                .email("vishal.sharma@finance.com")
                .password("encodedPassword") // password gets scrambled before saving
                .role(Role.VIEWER)
                .active(true)
                .build();
    }

    // Register test: everything goes perfectly
    @Test
    @DisplayName("Register — valid request should return token with VIEWER role")
    void register_validRequest_returnsAuthResponse() {
        // 1. Tell the fake DB: "If my code asks if this email or username exists, say NO (false)."
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByUsername(anyString())).thenReturn(false);

        // 2. Tell the fake encoder to just return a dummy scrambled string.
        when(passwordEncoder.encode(anyString())).thenReturn("encodedPassword");

        // 3. Tell the fake DB: "When the code tries to save the user, just hand back my mockUser."
        when(userRepository.save(any(User.class))).thenReturn(mockUser);

        // 4. Fake the Spring Security stuff that generates the JWT token
        UserDetails mockUserDetails = mock(UserDetails.class);
        when(userDetailsService.loadUserByUsername(anyString())).thenReturn(mockUserDetails);
        when(jwtService.generateToken(any(UserDetails.class))).thenReturn("mock.jwt.token");

        // 5. Actually run the real method!
        AuthResponse response = authService.register(registerRequest);

        // 6. Make sure the response isn't completely broken and has the right info
        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo("mock.jwt.token");
        assertThat(response.getEmail()).isEqualTo("vishal.sharma@finance.com");
        assertThat(response.getRole()).isEqualTo(Role.VIEWER);

        // 7. Double check that my code actually called the DB save() method.
        verify(userRepository).save(any(User.class));
    }

    // Register test: the sad path where the email is taken
    @Test
    @DisplayName("Register — duplicate email should throw 409 CONFLICT")
    void register_duplicateEmail_throwsConflict() {
        // Teach the fake DB to lie and say "Yes, someone already has this email!"
        when(userRepository.existsByEmail("vishal.sharma@finance.com")).thenReturn(true);

        // We EXPECT the code to crash here.
        // We're making sure it crashes with our exact custom error message.
        assertThatThrownBy(() -> authService.register(registerRequest))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Email already in use");

        // Since it crashed early, make sure it NEVER tried to save anything to the database.
        verify(userRepository, never()).save(any());
    }

    // Register test: the sad path where the username is taken
    @Test
    @DisplayName("Register — duplicate username should throw 409 CONFLICT")
    void register_duplicateUsername_throwsConflict() {
        // Email is free, but username is taken!
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByUsername("vishal_sharma")).thenReturn(true);

        // Make sure it crashes with the username error.
        assertThatThrownBy(() -> authService.register(registerRequest))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Username already taken");

        // Again, verify it didn't try to save a bad user.
        verify(userRepository, never()).save(any());
    }

    // Login test: everything goes perfectly
    @Test
    @DisplayName("Login — valid credentials should return token")
    void login_validCredentials_returnsAuthResponse() {
        // Tell the fake DB to actually find my mockUser when it searches for this email.
        when(userRepository.findByEmail("vishal.sharma@finance.com"))
                .thenReturn(Optional.of(mockUser));

        // Fake the token generation stuff again
        UserDetails mockUserDetails = mock(UserDetails.class);
        when(userDetailsService.loadUserByUsername(anyString())).thenReturn(mockUserDetails);
        when(jwtService.generateToken(any(UserDetails.class))).thenReturn("mock.jwt.token");

        // Run the login method!
        AuthResponse response = authService.login(loginRequest);

        // Check that we actually got our fake token back
        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo("mock.jwt.token");
        assertThat(response.getEmail()).isEqualTo("vishal.sharma@finance.com");
    }

    // Login test: typing the wrong password
    @Test
    @DisplayName("Login — wrong password should throw 401")
    void login_wrongPassword_throwsUnauthorized() {
        // Here we force Spring Security's bouncer (AuthenticationManager) to throw a fit
        // and reject the password by throwing a BadCredentialsException.
        doThrow(new BadCredentialsException("Bad credentials"))
                .when(authenticationManager)
                .authenticate(any(UsernamePasswordAuthenticationToken.class));

        // Make sure my service catches that fit, and turns it into my custom AppException.
        assertThatThrownBy(() -> authService.login(loginRequest))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Invalid email or password");
    }

    // Login test: account is locked/disabled
    @Test
    @DisplayName("Login — disabled account should throw 401")
    void login_disabledAccount_throwsUnauthorized() {
        // Same as above, but this time the bouncer says the account is disabled.
        doThrow(new DisabledException("Account disabled"))
                .when(authenticationManager)
                .authenticate(any(UsernamePasswordAuthenticationToken.class));

        // Make sure my code translates that into the correct error message for the user.
        assertThatThrownBy(() -> authService.login(loginRequest))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Account is disabled");
    }
}