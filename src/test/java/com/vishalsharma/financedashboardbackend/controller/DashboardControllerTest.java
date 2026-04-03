package com.vishalsharma.financedashboardbackend.controller;

import com.vishalsharma.financedashboardbackend.dto.DashboardSummaryResponse;
import com.vishalsharma.financedashboardbackend.service.DashboardService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// boot up the app for testing
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardControllerTest {

    // our fake postman
    @Autowired private MockMvc mockMvc;

    // ok, here is the new magic trick: @MockBean.
    // this tells spring: "hey, don't load the REAL dashboard service that connects to the database.
    // instead, make a fake dummy service and inject THAT into the controller."
    // this way, we are purely testing the controller's routing, not the database logic!
    @MockBean
    private DashboardService dashboardService;

    /*
     * test: get summary successfully
     * anyone logged in (even a basic viewer) should be able to see their dashboard.
     */
    @Test
    @WithMockUser(username = "vishal@finance.com", authorities = "ROLE_VIEWER")
    @DisplayName("Get Summary — returns 200 and dashboard data")
    void getSummary_returns200() throws Exception {

        // 1. build a dummy response that our fake service will spit out
        DashboardSummaryResponse dummyResponse = DashboardSummaryResponse.builder()
                .totalIncome(new BigDecimal("10000.00"))
                .totalExpenses(new BigDecimal("3000.00"))
                .netBalance(new BigDecimal("7000.00"))
                // i'm just passing empty lists/maps here to keep the dummy data simple,
                // because we already thoroughly tested the lists in the service layer tests!
                .categoryWiseTotals(Collections.emptyMap())
                .monthlyTrends(Collections.emptyList())
                .recentTransactions(Collections.emptyList())
                .build();

        // 2. teach our fake service what to do.
        // "whenever the controller asks you for the summary, just hand it this dummy response."
        when(dashboardService.getSummary()).thenReturn(dummyResponse);

        // 3. pretend to be the frontend making a request
        mockMvc.perform(get("/api/dashboard/summary"))
                // expect an OK (200) response
                .andExpect(status().isOk())
                // verify the controller actually grabbed the math from our dummy service
                // and turned it into JSON properly
                .andExpect(jsonPath("$.totalIncome").value(10000.00))
                .andExpect(jsonPath("$.totalExpenses").value(3000.00))
                .andExpect(jsonPath("$.netBalance").value(7000.00));
    }

    /*
     * test: block random people
     * making sure spring security actually protects this url from logged-out users
     */
    @Test
    @DisplayName("Get Summary — unauthenticated user gets forbidden error (403)")
    void getSummary_unauthenticated_returns401() throws Exception {
        // notice there is NO @WithMockUser on this test!
        // we are attacking the endpoint completely anonymously.

        mockMvc.perform(get("/api/dashboard/summary"))
                // spring security should act like a bouncer and bounce us out
                .andExpect(status().isForbidden());
    }
}