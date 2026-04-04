package com.vishalsharma.financedashboardbackend.controller;

import com.vishalsharma.financedashboardbackend.dto.DashboardSummaryResponse;
import com.vishalsharma.financedashboardbackend.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * this is the endpoint for the main dashboard screen.
 * it is super short and sweet because all the crazy math, data sorting,
 * and database queries are completely handled over in the DashboardService.
 * this file just catches the web request and serves up the final result.
 */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /*
     * catch a GET request when the frontend loads the main page.
     * we don't need any inputs, ids, or filters from the user here.
     * just tell the service to run its massive calculation,
     * grab the giant summary object it builds, and send it straight back with a 200 OK!
     */
    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponse> getSummary() {
        return ResponseEntity.ok(dashboardService.getSummary());
    }
}