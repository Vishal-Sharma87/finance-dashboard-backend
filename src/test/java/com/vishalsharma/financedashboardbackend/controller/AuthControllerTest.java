package com.vishalsharma.financedashboardbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishalsharma.financedashboardbackend.dto.LoginRequest;
import com.vishalsharma.financedashboardbackend.dto.RegisterRequest;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;

    /*
     * helper method
     * instead of typing out user details in every single test,
     * this method acts as a factory to quickly give us a valid dummy user.
     */
    private RegisterRequest buildRegisterRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("vishal_sharma_test");
        request.setEmail("vishal.sharma.test@finance.com");
        request.setPassword("vishal123");
        return request;
    }

    // --- register tests ---

    /*
     * test: successful registration
     * 1. grab our valid dummy user.
     * 2. send it to the server.
     * 3. make sure the server says "created" (201) and gives back a token and a role.
     */
    @Test
    @DisplayName("Register — valid request returns 201 with VIEWER role")
    void register_validRequest_returns201() throws Exception {
        RegisterRequest request = buildRegisterRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value(request.getEmail()))
                .andExpect(jsonPath("$.role").value("VIEWER"));
    }

    /*
     * test: missing data
     * 1. send a completely empty json body "{}" to the server.
     * 2. make sure the server rejects it as a "bad request" (400)
     * and flags that the username, email, and password are all missing.
     */
    @Test
    @DisplayName("Register — empty body returns 400 with field errors")
    void register_emptyBody_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").isNotEmpty())
                .andExpect(jsonPath("$.email").isNotEmpty())
                .andExpect(jsonPath("$.password").isNotEmpty());
    }

    /*
     * test: bad email format
     * 1. grab our dummy user, but intentionally break the email structure.
     * 2. send it to the server.
     * 3. make sure the server rejects it (400) specifically because of the email field.
     */
    @Test
    @DisplayName("Register — invalid email format returns 400")
    void register_invalidEmail_returns400() throws Exception {
        RegisterRequest request = buildRegisterRequest();
        request.setEmail("not-an-email");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.email").isNotEmpty());
    }

    /*
     * test: password too short
     * 1. grab our dummy user, but make the password only 3 characters long.
     * 2. send it to the server.
     * 3. make sure the server rejects it (400) specifically because of the password field.
     */
    @Test
    @DisplayName("Register — short password returns 400")
    void register_shortPassword_returns400() throws Exception {
        RegisterRequest request = buildRegisterRequest();
        request.setPassword("123");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.password").isNotEmpty());
    }

    /*
     * test: email already exists
     * 1. send the dummy user to register them normally.
     * 2. try to register the exact same dummy user a second time.
     * 3. make sure the server blocks the second attempt with a "conflict" (409) error.
     */
    @Test
    @DisplayName("Register — duplicate email returns 409")
    void register_duplicateEmail_returns409() throws Exception {
        RegisterRequest request = buildRegisterRequest();

        // first registration
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // duplicate registration
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email already in use"));
    }

    // --- login tests ---

    /*
     * test: successful login
     * 1. register a user so they exist in the database.
     * 2. create a login request using that exact same email and password.
     * 3. make sure the server says "ok" (200) and gives us a login token.
     */
    @Test
    @DisplayName("Login — valid credentials returns 200 with token")
    void login_validCredentials_returns200() throws Exception {
        RegisterRequest registerReq = buildRegisterRequest();

        // register first
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setEmail(registerReq.getEmail());
        loginRequest.setPassword(registerReq.getPassword());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("VIEWER"));
    }

    /*
     * test: wrong password
     * 1. register a user so they exist.
     * 2. try to log in with their correct email, but a made-up password.
     * 3. make sure the server blocks it with an "unauthorized" (401) error.
     */
    @Test
    @DisplayName("Login — wrong password returns 401")
    void login_wrongPassword_returns401() throws Exception {
        RegisterRequest registerReq = buildRegisterRequest();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated());

        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setEmail(registerReq.getEmail());
        loginRequest.setPassword("wrongpassword");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    /*
     * test: missing login data
     * 1. try to hit the login endpoint with an empty json body.
     * 2. make sure the server immediately rejects it as a "bad request" (400).
     */
    @Test
    @DisplayName("Login — empty body returns 400")
    void login_emptyBody_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /*
     * test: user doesn't exist
     * 1. try to log in with an email that has never been registered.
     * 2. make sure the server rejects it with an "unauthorized" (401) error.
     */
    @Test
    @DisplayName("Login — non existent email returns 401")
    void login_nonExistentEmail_returns401() throws Exception {
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setEmail("nobody@finance.com");
        loginRequest.setPassword("somepassword");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isUnauthorized());
    }
}