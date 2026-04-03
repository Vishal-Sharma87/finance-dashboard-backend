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

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

//    helper method to convert entity into a response dto User -> UserResponse
    private UserResponse toResponse(User user) {

//        map using builder
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .build();
    }

    // create user with given ROLE
    public UserResponse createUser(CreateUserRequest request) {        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AppException("Email already in use", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AppException("Username already taken", HttpStatus.CONFLICT);
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole()) // desired role
                .active(true)
                .build();

        return toResponse(userRepository.save(user));
    }

    // get all users
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // get one user with given id
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));
        return toResponse(user);
    }

//    update role of a user by given id
    public UserResponse updateRole(Long id, Role role) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));
        user.setRole(role);
        return toResponse(userRepository.save(user));
    }

//    update status of a user Active -> Inactive or Inactive -> Active
    public UserResponse updateStatus(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));

        /*
        * Edge case what if the last admin is trying to disable itself
        *
        * means the admin is restricting the admin services,
        * system will need to restart for default admin creation
        *
        * RESTRICT THIS SCENARIO
        * */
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

        user.setActive(!user.isActive());
        return toResponse(userRepository.save(user));
    }

//  delete a user by given id
    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "User not found", HttpStatus.NOT_FOUND));

        /*
        * Case last admin deleting itself
        *
        * similar to deactivating last admin in updateStatus() method
        *
        * stop this
        *  */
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

        userRepository.delete(user);
    }
}
