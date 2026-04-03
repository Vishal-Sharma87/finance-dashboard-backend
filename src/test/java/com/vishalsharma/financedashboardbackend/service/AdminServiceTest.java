package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.CreateUserRequest;
import com.vishalsharma.financedashboardbackend.dto.UserResponse;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.exception.AppException;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

// tell junit we are doing fake database stuff
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    // our fake tools
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    // the real service getting the fake tools shoved into it
    @InjectMocks
    private AdminService adminService;

    // boxes for dummy data
    private User mockAdmin;
    private User mockViewer;
    private CreateUserRequest createRequest;

    // run this before every test so we have fresh dummy data
    @BeforeEach
    void setUp() {
        mockAdmin = User.builder()
                .id(1L)
                .username("boss_admin")
                .email("admin@finance.com")
                .password("encoded_pass")
                .role(Role.ADMIN)
                .active(true)
                .build();

        mockViewer = User.builder()
                .id(2L)
                .username("just_a_viewer")
                .email("viewer@finance.com")
                .password("encoded_pass")
                .role(Role.VIEWER)
                .active(true)
                .build();

        createRequest = new CreateUserRequest();
        createRequest.setUsername("newbie");
        createRequest.setEmail("newbie@finance.com");
        createRequest.setPassword("raw_password");
        createRequest.setRole(Role.ANALYST);
    }

    // tests for creating a user

    @Test
    @DisplayName("create user — success")
    void createUser_success() {
        // tell the fake db this email and username are completely free to use
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByUsername(anyString())).thenReturn(false);

        // fake the password scrambler
        when(passwordEncoder.encode(anyString())).thenReturn("scrambled_eggs");

        // tell the fake db to just return the user it was asked to save
        // we use a trick here: we just return whatever got passed into the save method
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User savedUser = invocation.getArgument(0);
            savedUser.setId(3L); // pretend the db generated an ID
            return savedUser;
        });

        // click the button
        UserResponse response = adminService.createUser(createRequest);

        // check if it worked
        assertThat(response.getUsername()).isEqualTo("newbie");
        assertThat(response.getRole()).isEqualTo(Role.ANALYST);

        // make sure it actually tried to save
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("create user — duplicate email crashes")
    void createUser_duplicateEmail_throwsError() {
        // teach db to lie and say the email is taken
        when(userRepository.existsByEmail(anyString())).thenReturn(true);

        // expect it to throw our custom error
        assertThatThrownBy(() -> adminService.createUser(createRequest))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Email already in use");
    }

    // tests for getting users

    @Test
    @DisplayName("get all users — returns list")
    void getAllUsers_returnsList() {
        // give the fake db a list to return
        when(userRepository.findAll()).thenReturn(List.of(mockAdmin, mockViewer));

        List<UserResponse> users = adminService.getAllUsers();

        // should be exactly 2 users
        assertThat(users).hasSize(2);
        assertThat(users.get(0).getUsername()).isEqualTo("boss_admin");
    }

    @Test
    @DisplayName("get user by id — success")
    void getUserById_success() {
        // fake finding the user
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdmin));

        UserResponse response = adminService.getUserById(1L);

        assertThat(response.getUsername()).isEqualTo("boss_admin");
    }

    @Test
    @DisplayName("get user by id — not found crashes")
    void getUserById_notFound_throwsError() {
        // fake finding nothing
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.getUserById(99L))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("User not found");
    }

    // tests for updating stuff

    @Test
    @DisplayName("update role — success")
    void updateRole_success() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(mockViewer));
        // just return the modified user when saving
        when(userRepository.save(any(User.class))).thenReturn(mockViewer);

        // promote the viewer to an analyst
        UserResponse response = adminService.updateRole(2L, Role.ANALYST);

        // check if the promotion went through
        assertThat(response.getRole()).isEqualTo(Role.ANALYST);
    }

    @Test
    @DisplayName("update status — normal user toggles correctly")
    void updateStatus_normalUser_success() {
        // start with an active viewer
        when(userRepository.findById(2L)).thenReturn(Optional.of(mockViewer));
        when(userRepository.save(any(User.class))).thenReturn(mockViewer);

        UserResponse response = adminService.updateStatus(2L);

        // they should now be deactivated (false)
        assertThat(response.isActive()).isFalse();
    }

    @Test
    @DisplayName("update status — disable last admin crashes")
    void updateStatus_lastAdmin_throwsError() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdmin));

        // this is the crucial part. the service calls findAll() to count admins.
        // we need to return a list that only has ONE active admin inside it.
        when(userRepository.findAll()).thenReturn(List.of(mockAdmin, mockViewer));

        // expect it to block us from locking ourselves out
        assertThatThrownBy(() -> adminService.updateStatus(1L))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Cannot disable the last active ADMIN");
    }

    @Test
    @DisplayName("update status — disable an admin when another exists is fine")
    void updateStatus_notLastAdmin_success() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdmin));

        // make a backup admin so we don't trigger the block
        User backupAdmin = User.builder().role(Role.ADMIN).active(true).build();

        // now findAll() returns TWO active admins
        when(userRepository.findAll()).thenReturn(List.of(mockAdmin, backupAdmin, mockViewer));
        when(userRepository.save(any(User.class))).thenReturn(mockAdmin);

        UserResponse response = adminService.updateStatus(1L);

        // should successfully deactivate the first admin
        assertThat(response.isActive()).isFalse();
    }

    // tests for deleting users

    @Test
    @DisplayName("delete user — normal user gets deleted")
    void deleteUser_normalUser_success() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(mockViewer));

        adminService.deleteUser(2L);

        // make sure the repository's delete method was actually fired
        verify(userRepository).delete(mockViewer);
    }

    @Test
    @DisplayName("delete user — delete last admin crashes")
    void deleteUser_lastAdmin_throwsError() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdmin));

        // the code checks findAll() again, so we give it a list with only one admin
        when(userRepository.findAll()).thenReturn(List.of(mockAdmin, mockViewer));

        assertThatThrownBy(() -> adminService.deleteUser(1L))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Cannot delete the last ADMIN");

        // make double sure it didn't accidentally delete them before crashing
        verify(userRepository, never()).delete(any());
    }
}