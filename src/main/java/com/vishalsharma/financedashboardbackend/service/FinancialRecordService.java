package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.FinancialRecordRequest;
import com.vishalsharma.financedashboardbackend.dto.FinancialRecordResponse;
import com.vishalsharma.financedashboardbackend.entity.FinancialRecord;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import com.vishalsharma.financedashboardbackend.exception.AppException;
import com.vishalsharma.financedashboardbackend.repository.FinancialRecordRepository;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class FinancialRecordService {

    private final FinancialRecordRepository recordRepository;
    private final UserRepository userRepository;

    /*
     * get the currently logged-in user from the security context and look them up in the db
     */
    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();


        return userRepository.findByEmail(email)
                .orElseThrow(() -> new AppException("User not found", HttpStatus.NOT_FOUND));
    }

    /*
     * convert the heavy database entity into a clean response dto for the frontend
     */
    private FinancialRecordResponse toResponse(FinancialRecord record) {
        return FinancialRecordResponse.builder()
                .id(record.getId())
                .amount(record.getAmount())
                .type(record.getType())
                .category(record.getCategory())
                .date(record.getDate())
                .notes(record.getNotes())
                .createdBy(record.getCreatedBy().getUsername())
                .createdAt(record.getCreatedAt())
                .build();
    }

    /*
     * map the request data into a new database entity, link it to the logged-in user, and save it
     */
    public FinancialRecordResponse create(FinancialRecordRequest request) {
        User currentUser = getCurrentUser();

        FinancialRecord record = FinancialRecord.builder()
                .amount(request.getAmount())
                .type(request.getType())
                .category(request.getCategory())
                .date(request.getDate())
                .notes(request.getNotes())
                .deleted(false)
                .createdBy(currentUser)
                .build();

        return toResponse(recordRepository.save(record));
    }

    /*
     * setup pagination to sort newest to oldest, then fetch records matching the filters
     */
    public Page<FinancialRecordResponse> getAll(
            TransactionType type,
            String category,
            LocalDate startDate,
            LocalDate endDate,
            int page,
            int size) {

        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "date"));

        return recordRepository
                .findAllWithFilters(type, category, startDate, endDate, pageable)
                .map(this::toResponse);
    }

    /*
     * find record by id, but ignore it if it is soft-deleted
     */
    public FinancialRecordResponse getById(Long id) {
        FinancialRecord record = recordRepository.findById(id)
                .filter(r -> !r.isDeleted())
                .orElseThrow(() -> new AppException(
                        "Record not found", HttpStatus.NOT_FOUND));
        return toResponse(record);
    }

    /*
     * find the existing record, overwrite its fields with the new request data, and save it back
     */
    public FinancialRecordResponse update(Long id, FinancialRecordRequest request) {

        FinancialRecord record = recordRepository.findById(id)
                .filter(r -> !r.isDeleted())
                .orElseThrow(() -> new AppException(
                        "Record not found", HttpStatus.NOT_FOUND));

        record.setAmount(request.getAmount());
        record.setType(request.getType());
        record.setCategory(request.getCategory());
        record.setDate(request.getDate());
        record.setNotes(request.getNotes());

        return toResponse(recordRepository.save(record));
    }

    /*
     * find the record and flip its deleted flag to true instead of erasing it from the database
     */
    public void delete(Long id) {

        FinancialRecord record = recordRepository.findById(id)
                .filter(r -> !r.isDeleted())
                .orElseThrow(() -> new AppException(
                        "Record not found", HttpStatus.NOT_FOUND));

        record.setDeleted(true);
        recordRepository.save(record);
    }
}