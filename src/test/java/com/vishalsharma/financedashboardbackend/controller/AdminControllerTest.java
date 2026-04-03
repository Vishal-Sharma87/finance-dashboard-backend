package com.vishalsharma.financedashboardbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishalsharma.financedashboardbackend.dto.CreateUserRequest;
import com.vishalsharma.financedashboardbackend.dto.UserResponse;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.service.AdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// boot up the app but keep it lightweight
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminControllerTest {

    // our fake postman
    @Autowired private MockMvc mockMvc;

    // turns java objects into json strings
    @Autowired private ObjectMapper objectMapper;

    // the magic trick. we fake the service so we don't touch the real database.
    // we only want to test if the controller routes traffic properly.
    @MockBean
    private AdminService adminService;

    // boxes for our dummy data
    private UserResponse dummyUserResponse;
    private CreateUserRequest validCreateRequest;

    @BeforeEach
    void setUp() {
        // what the service will hand back to the controller
        dummyUserResponse = UserResponse.builder()
                .id(1L)
                .username("new_guy")
                .email("newguy@finance.com")
                .role(Role.ANALYST)
                .active(true)
                .build();

        // what the frontend (postman) will send to the controller
        validCreateRequest = new CreateUserRequest();
        validCreateRequest.setUsername("new_guy");
        validCreateRequest.setEmail("newguy@finance.com");
        validCreateRequest.setPassword("securepass");
        validCreateRequest.setRole(Role.ANALYST);
    }

    // --- security tests ---

    /*
     * test: viewers get blocked!
     * this is super important. we pretend to be a regular viewer and try to
     * hit an admin endpoint. the bouncer (spring security) should throw a 403.
     */
    @Test
    @WithMockUser(authorities = "ROLE_VIEWER")
    @DisplayName("Security — Viewer gets 403 Forbidden trying to access admin endpoints")
    void nonAdmin_getsForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isForbidden());
    }

    // --- controller routing tests ---

    /*
     * test: create user
     * we are an admin now, so we should be allowed in.
     */
    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("Create User — returns 201")
    void createUser_returns201() throws Exception {
        // teach the fake service what to return
        when(adminService.createUser(any(CreateUserRequest.class))).thenReturn(dummyUserResponse);

        // hit the endpoint
        mockMvc.perform(post("/api/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validCreateRequest)))
                // expect 201 created
                .andExpect(status().isCreated())
                // check if the controller actually passed the json through correctly
                .andExpect(jsonPath("$.username").value("new_guy"))
                .andExpect(jsonPath("$.role").value("ANALYST"));
    }

    /*
     * test: get all users
     */
    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("Get All Users — returns list with 200")
    void getAllUsers_returns200() throws Exception {
        // fake service returns a list containing our one dummy user
        when(adminService.getAllUsers()).thenReturn(List.of(dummyUserResponse));

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isOk())
                // check if it's an array and grab the first item's username
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].username").value("new_guy"));
    }

    /*
     * test: get user by id
     */
    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("Get User By Id — returns 200")
    void getUserById_returns200() throws Exception {
        // fake finding user #1
        when(adminService.getUserById(1L)).thenReturn(dummyUserResponse);

        mockMvc.perform(get("/api/admin/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("newguy@finance.com"));
    }

    /*
     * test: update role
     * testing a patch request that uses a query parameter (?role=ADMIN)
     */
    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("Update Role — returns 200")
    void updateRole_returns200() throws Exception {
        // make a new dummy response showing the updated role
        UserResponse updatedResponse = UserResponse.builder()
                .id(1L)
                .username("new_guy")
                .role(Role.ADMIN) // <--- promoted!
                .build();

        // when the service gets called with ID 1 and Role ADMIN, return the updated dummy
        when(adminService.updateRole(eq(1L), eq(Role.ADMIN))).thenReturn(updatedResponse);

        // notice how we pass the role as a param at the end of the url
        mockMvc.perform(patch("/api/admin/users/1/role")
                        .param("role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    /*
     * test: toggle status
     */
    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("Toggle Status — returns 200")
    void toggleStatus_returns200() throws Exception {
        // make a dummy response where the user is deactivated
        UserResponse deactivatedResponse = UserResponse.builder()
                .id(1L)
                .active(false) // <--- switched to false
                .build();

        when(adminService.updateStatus(1L)).thenReturn(deactivatedResponse);

        mockMvc.perform(patch("/api/admin/users/1/toggle-status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    /*
     * test: delete user
     * doesn't return any data, just a 204 status code meaning "all good, it's gone"
     */
    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    @DisplayName("Delete User — returns 204")
    void deleteUser_returns204() throws Exception {
        // since the service method returns 'void', we don't actually need a 'when().thenReturn()' here.
        // mockito just does nothing when it's called, which is exactly what we want!

        mockMvc.perform(delete("/api/admin/users/1"))
                .andExpect(status().isNoContent());

        // just to be extra sure, check that the controller actually told the service to delete ID 1
        verify(adminService).deleteUser(1L);
    }
}