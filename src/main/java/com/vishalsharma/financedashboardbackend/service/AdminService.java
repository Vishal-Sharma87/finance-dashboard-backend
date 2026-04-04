package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.CreateUserRequest;
import com.vishalsharma.financedashboardbackend.dto.UserResponse;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.exception.AppException;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/*
 * this service handles all the superuser stuff.
 * only admins can hit the endpoints that trigger this code.
 * it handles creating staff, changing roles, and making sure the system isn't left without an admin.
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /*
     * helper function!
     * databases hold heavy entity objects with passwords and stuff.
     * we use this to convert the heavy db object into a clean, safe response object for the frontend.
     */
    private UserResponse toResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .build();
    }

    /*
     * create a user but let the admin pick their exact role.
     */
    public UserResponse createUser(CreateUserRequest request) {

        /*
         * first, check if someone already stole this email or username and crash if they did.
         */
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AppException("Email already in use", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AppException("Username already taken", HttpStatus.CONFLICT);
        }

        /*
         * build the user.
         * unlike the public register form, we actually trust the 'role' field passed in the request here.
         * scramble the password before saving!
         */
        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .active(true)
                .build();

        return toResponse(userRepository.save(user));
    }

    /*
     * just grab literally everyone from the database,
     * loop through them, and convert them to safe response objects.
     */
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /*
     * try to find a specific person by their id.
     * if they don't exist, throw a 404 error so the frontend knows they're ghosts.
     */
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));
        return toResponse(user);
    }

    /*
     * promote or demote someone.
     * find them, swap their role field, and save them back to the db.
     */
    public UserResponse updateRole(Long id, Role role) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));
        user.setRole(role);
        return toResponse(userRepository.save(user));
    }

    /*
     * toggle someone's account on or off (active vs inactive).
     */
    public UserResponse updateStatus(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));

        /*
         * SUPER IMPORTANT EDGE CASE:
         * what if the very last admin in the whole system tries to deactivate themselves?
         * if we let them do it, everyone is locked out of the admin panel forever!
         * so, if this user is an admin, we count how many active admins are left.
         * if the count is 1 (meaning just them), we block it and throw a fit.
         */
        if (user.getRole() == Role.ADMIN && user.isActive()) {
            long adminCount = userRepository.findAll()
                    .stream()
                    .filter(u -> u.getRole() == Role.ADMIN && u.isActive())
                    .count();
            if (adminCount <= 1) {
                throw new AppException(
                        "Cannot disable the last active ADMIN", HttpStatus.BAD_REQUEST);
            }
        }

        /*
         * survived the check! just flip their status (true becomes false, false becomes true) and save.
         */
        user.setActive(!user.isActive());
        return toResponse(userRepository.save(user));
    }

    /*
     * completely erase a user from the database.
     */
    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));

        /*
         * same dangerous edge case as above.
         * if the last living admin tries to delete themselves, we have to stop it!
         * count the admins, and if it's 1 or less, throw an error to protect the system.
         */
        if (user.getRole() == Role.ADMIN) {
            long adminCount = userRepository.findAll()
                    .stream()
                    .filter(u -> u.getRole() == Role.ADMIN)
                    .count();
            if (adminCount <= 1) {
                throw new AppException(
                        "Cannot delete the last ADMIN", HttpStatus.BAD_REQUEST);
            }
        }

        /*
         * safe to delete! wipe them from the database.
         */
        userRepository.delete(user);
    }
}