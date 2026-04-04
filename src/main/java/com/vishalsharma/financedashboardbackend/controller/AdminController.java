package com.vishalsharma.financedashboardbackend.controller;

import com.vishalsharma.financedashboardbackend.dto.CreateUserRequest;
import com.vishalsharma.financedashboardbackend.dto.UserResponse;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/*
 * this is the front door for all the admin-only features.
 * because of our SecurityConfig, regular users and analysts will get blocked
 * before they even reach this file.
 * controllers don't do heavy thinking, they just catch the web requests,
 * hand the data to the AdminService, and return the result.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    /*
     * catch a POST request to make a brand new user.
     * the @Valid tag makes sure the incoming JSON isn't garbage (checks emails, passwords, etc).
     * return a 201 Created status code so the frontend knows it worked.
     */
    @PostMapping("/users")
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request) {
        return new ResponseEntity<>(adminService.createUser(request), HttpStatus.CREATED);
    }

    /*
     * catch a GET request to list everyone in the system.
     * just ask the service for the list and spit it back out as JSON with a 200 OK.
     */
    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(adminService.getAllUsers());
    }

    /*
     * catch a GET request for a specific person.
     * it reads the ID right out of the URL (like /api/admin/users/5).
     */
    @GetMapping("/users/{id}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.getUserById(id));
    }

    /*
     * catch a PATCH request to promote or demote someone.
     * PATCH is used instead of PUT because we are only updating one tiny piece of the user, not the whole thing.
     * it looks for a query parameter in the URL like ?role=ANALYST.
     */
    @PatchMapping("/users/{id}/role")
    public ResponseEntity<UserResponse> updateRole(
            @PathVariable Long id,
            @RequestParam Role role) {
        return ResponseEntity.ok(adminService.updateRole(id, role));
    }

    /*
     * catch a PATCH request to flip the active/inactive switch on an account.
     * no extra data needed, just hitting this URL with an ID tells the service to toggle it.
     */
    @PatchMapping("/users/{id}/toggle-status")
    public ResponseEntity<UserResponse> toggleStatus(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.updateStatus(id));
    }

    /*
     * catch a DELETE request.
     * tell the service to wipe the user from the database.
     * return a 204 No Content status code, because well... the user is gone, so there is nothing left to show!
     */
    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        adminService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}