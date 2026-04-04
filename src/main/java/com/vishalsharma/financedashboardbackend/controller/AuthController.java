package com.vishalsharma.financedashboardbackend.controller;

import com.vishalsharma.financedashboardbackend.dto.AuthResponse;
import com.vishalsharma.financedashboardbackend.dto.LoginRequest;
import com.vishalsharma.financedashboardbackend.dto.RegisterRequest;
import com.vishalsharma.financedashboardbackend.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/*
 * this is the public lobby of our app.
 * anyone on the internet can hit these endpoints without a token.
 * our security config explicitly whitelists this controller
 * so people can actually sign up and log in to get their keys!
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /*
     * catch a POST request when someone submits the signup form.
     * @Valid makes sure they didn't send us a blank email or a bad password.
     * if it all works, hand the data to the auth service, and return a 201 Created
     * along with their shiny new jwt token.
     */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request) {
        return new ResponseEntity<>(authService.register(request), HttpStatus.CREATED);
    }

    /*
     * catch a POST request when an existing user tries to log in.
     * pass their email and password down to the auth service to check with the bouncer.
     * if they survive, return a 200 OK and their session token!
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}