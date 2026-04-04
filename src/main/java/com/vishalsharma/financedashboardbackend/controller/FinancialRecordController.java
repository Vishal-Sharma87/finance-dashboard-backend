package com.vishalsharma.financedashboardbackend.controller;

import com.vishalsharma.financedashboardbackend.dto.FinancialRecordRequest;
import com.vishalsharma.financedashboardbackend.dto.FinancialRecordResponse;
import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import com.vishalsharma.financedashboardbackend.service.FinancialRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/*
 * this is the main hub for all the actual money stuff.
 * any time the frontend wants to save a receipt, look at old expenses,
 * or fix a typo in a transaction, it talks to this file.
 * it catches the web requests, passes the heavy lifting to the FinancialRecordService,
 * and sends back the neat, formatted results.
 */
@RestController
@RequestMapping("/api/records")
@RequiredArgsConstructor
public class FinancialRecordController {

    private final FinancialRecordService recordService;

    /*
     * catch a POST request when a user adds a new income or expense.
     * the @Valid tag double-checks that they didn't do something dumb like
     * leave the amount blank or forget the category.
     * if it's all good, save it and return a 201 Created status code.
     */
    @PostMapping
    public ResponseEntity<FinancialRecordResponse> create(
            @Valid @RequestBody FinancialRecordRequest request) {
        return new ResponseEntity<>(recordService.create(request), HttpStatus.CREATED);
    }

    /*
     * catch a GET request to list out the transactions.
     * this one is a bit beefy because it handles all the search filters
     * (like showing only "EXPENSE" or dates between x and y) AND pagination
     * (so we don't accidentally crash the browser by sending 10,000 records at once).
     * if the frontend doesn't send filters, they just default to null, page 0, size 10.
     */
    @GetMapping
    public ResponseEntity<Page<FinancialRecordResponse>> getAll(
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(
                recordService.getAll(type, category, startDate, endDate, page, size));
    }

    /*
     * catch a GET request to look at one specific transaction.
     * just grabs the ID right out of the URL (like /api/records/42) and asks the service for it.
     */
    @GetMapping("/{id}")
    public ResponseEntity<FinancialRecordResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(recordService.getById(id));
    }

    /*
     * catch a PUT request when a user realizes they made a typo and needs to fix a record.
     * grab the new, corrected data from the request body, find the old record
     * using the ID in the URL, and tell the service to overwrite it.
     */
    @PutMapping("/{id}")
    public ResponseEntity<FinancialRecordResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody FinancialRecordRequest request) {
        return ResponseEntity.ok(recordService.update(id, request));
    }

    /*
     * catch a DELETE request to throw a transaction in the trash.
     * remember, our service does a "soft delete" (just hiding it with a boolean flag),
     * but the frontend doesn't need to know that.
     * just tell the service to hide it and send back a 204 No Content
     * because as far as the user is concerned, it's gone!
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        recordService.delete(id);
        return ResponseEntity.noContent().build();
    }
}