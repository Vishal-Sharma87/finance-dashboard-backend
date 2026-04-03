package com.vishalsharma.financedashboardbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishalsharma.financedashboardbackend.dto.FinancialRecordRequest;
import com.vishalsharma.financedashboardbackend.entity.FinancialRecord;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import com.vishalsharma.financedashboardbackend.repository.FinancialRecordRepository;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// this boots up a tiny version of spring boot just for testing
// @transactional means spring will automatically undo any database saves we do here
// so our real database doesn't get cluttered with test junk
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FinancialRecordControllerTest {

    // mockMvc is basically a fake postman built into spring
    @Autowired private MockMvc mockMvc;

    // objectmapper turns our java objects into JSON strings so we can send them
    @Autowired private ObjectMapper objectMapper;

    // we need these to poke around in the database directly
    @Autowired private UserRepository userRepository;
    @Autowired private FinancialRecordRepository recordRepository;

    // an empty box to hold the dummy user we create for these tests
    private User testUser;

    // this runs before EVERY single test method below
    // we need a real user in the database because our service code tries to look them up!
    @BeforeEach
    void setUp() {
        // first, check if we already made this user in a previous test run
        testUser = userRepository.findByEmail("vishal@finance.com").orElse(null);

        // if we didn't find them, make a brand new one
        if (testUser == null) {
            testUser = new User();
            // adding the time to the username makes sure we never accidentally make duplicates
            testUser.setUsername("vishal_test_" + System.currentTimeMillis());
            testUser.setEmail("vishal@finance.com");
            testUser.setPassword("password123");
            testUser.setRole(Role.VIEWER);

            // actually save the dummy to the test database
            testUser = userRepository.save(testUser);
        }
    }

    // helper function so we don't have to type all this out in every test
    // just gives us a valid, ready-to-go request body
    private FinancialRecordRequest buildValidRequest() {
        FinancialRecordRequest request = new FinancialRecordRequest();
        request.setAmount(new BigDecimal("500.00"));
        request.setType(TransactionType.EXPENSE);
        request.setCategory("Groceries");
        request.setDate(LocalDate.now());
        request.setNotes("Weekly supermarket run");
        return request;
    }

    // another helper. some tests (like update or delete) need a record to already exist.
    // this builds one and saves it straight to the DB, bypassing the controller entirely.
    private FinancialRecord saveDummyRecordToDb() {
        FinancialRecord record = FinancialRecord.builder()
                .amount(new BigDecimal("1000.00"))
                .type(TransactionType.INCOME)
                .category("Salary")
                .date(LocalDate.now())
                .notes("Monthly salary")
                .deleted(false)
                .createdBy(testUser) // link it to our dummy user
                .build();
        return recordRepository.save(record);
    }

    // --- Create Tests ---

    // testing our security rules!
    // we pretend to be a VIEWER. viewers shouldn't be allowed to create records.
    @Test
    @WithMockUser(username = "vishal@finance.com", authorities = "ROLE_VIEWER")
    @DisplayName("Create — Invalid request returns 403")
    void create_validRequest_returns201() throws Exception {
        // grab our dummy data
        FinancialRecordRequest request = buildValidRequest();

        // send it to the endpoint
        mockMvc.perform(post("/api/records")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                // we EXPECT spring security to block us and say "forbidden" (403)
                .andExpect(status().isForbidden());
    }

    // --- Read Tests ---

    // viewers ARE allowed to look at stuff.
    @Test
    @WithMockUser(username = "vishal@finance.com", authorities = "ROLE_VIEWER")
    @DisplayName("Get All — returns paginated list with 200")
    void getAll_returns200() throws Exception {
        // save a dummy record so the database isn't empty
        saveDummyRecordToDb();

        // hit the endpoint, asking for the first page
        mockMvc.perform(get("/api/records")
                        .param("page", "0")
                        .param("size", "10"))
                // expect an OK (200) response
                .andExpect(status().isOk())
                // check that the 'content' field in the JSON response is actually an array
                .andExpect(jsonPath("$.content").isArray())
                // check that the first item in that array is the "Salary" record we just made
                .andExpect(jsonPath("$.content[0].category").value("Salary"));
    }

    // looking up one specific record
    @Test
    @WithMockUser(username = "vishal@finance.com", authorities = "ROLE_VIEWER")
    @DisplayName("Get By Id — existing record returns 200")
    void getById_existingRecord_returns200() throws Exception {
        // save one directly to the DB so we know its ID
        FinancialRecord savedRecord = saveDummyRecordToDb();

        // ask the controller for that specific ID
        mockMvc.perform(get("/api/records/" + savedRecord.getId()))
                .andExpect(status().isOk())
                // make sure the data it returns matches what we put in
                .andExpect(jsonPath("$.amount").value(1000.00))
                .andExpect(jsonPath("$.category").value("Salary"));
    }

    // looking up a record that doesn't exist
    @Test
    @WithMockUser(username = "vishal@finance.com", authorities = "ROLE_VIEWER")
    @DisplayName("Get By Id — non-existent record returns 404")
    void getById_nonExistentRecord_returns404() throws Exception {
        // ask for ID 999, which we know isn't there
        mockMvc.perform(get("/api/records/999"))
                // expect the controller to handle it gracefully and return 404 Not Found
                .andExpect(status().isNotFound());
    }

    // --- Update Tests ---

    // analysts have permission to update things
    @Test
    @WithMockUser(username = "vishal@finance.com", authorities = "ROLE_ANALYST") // <-- notice the role change!
    @DisplayName("Update — existing record returns 200 with updated data")
    void update_existingRecord_returns200() throws Exception {
        // make an old record
        FinancialRecord savedRecord = saveDummyRecordToDb();

        // prep the new data we want to overwrite it with
        FinancialRecordRequest updateRequest = buildValidRequest();
        updateRequest.setAmount(new BigDecimal("1500.00"));
        updateRequest.setCategory("Freelance");

        // hit the PUT endpoint with the new data
        mockMvc.perform(put("/api/records/" + savedRecord.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                // verify the response shows the newly updated values
                .andExpect(jsonPath("$.amount").value(1500.00))
                .andExpect(jsonPath("$.category").value("Freelance"));
    }

    // --- Delete Tests ---

    // only admins can delete stuff
    @Test
    @WithMockUser(username = "vishal@finance.com", authorities = "ROLE_ADMIN") // <-- role change again!
    @DisplayName("Delete — existing record returns 204")
    void delete_existingRecord_returns204() throws Exception {
        // make a record we can delete
        FinancialRecord savedRecord = saveDummyRecordToDb();

        // 1. Hit the delete endpoint. 204 means "No Content", which is standard for a successful delete.
        mockMvc.perform(delete("/api/records/" + savedRecord.getId()))
                .andExpect(status().isNoContent());

        // 2. Try to fetch that same record right after.
        // It should be gone (or marked as soft-deleted), so we expect a 404 Not Found.
        mockMvc.perform(get("/api/records/" + savedRecord.getId()))
                .andExpect(status().isNotFound());
    }
}