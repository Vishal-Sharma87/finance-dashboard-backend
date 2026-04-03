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

    // helper centralized method to retrieve user email
    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();


        return userRepository.findByEmail(email)
                .orElseThrow(() -> new AppException("User not found", HttpStatus.NOT_FOUND));
    }

    //to generate common response DTO from the DB entity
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

//    create a new record
    public FinancialRecordResponse create(FinancialRecordRequest request) {
        User currentUser = getCurrentUser();

//        request to Db entity mapping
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

    // get all records with pagination and given filters
    public Page<FinancialRecordResponse> getAll(
            TransactionType type,
            String category,
            LocalDate startDate,
            LocalDate endDate,
            int page,
            int size) {

//        creating Pageable object
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "date"));

        return recordRepository
                .findAllWithFilters(type, category, startDate, endDate, pageable)
                .map(this::toResponse);
    }

    // get a record by given id
    public FinancialRecordResponse getById(Long id) {
        FinancialRecord record = recordRepository.findById(id)
                .filter(r -> !r.isDeleted())
                .orElseThrow(() -> new AppException(
                        "Record not found", HttpStatus.NOT_FOUND));
        return toResponse(record);
    }

    // update the record
    public FinancialRecordResponse update(Long id, FinancialRecordRequest request) {

//        first check if the record with given id is present or not
        FinancialRecord record = recordRepository.findById(id)
                .filter(r -> !r.isDeleted())
                .orElseThrow(() -> new AppException(
                        "Record not found", HttpStatus.NOT_FOUND));

//      covert the response fields into the given request filed
        record.setAmount(request.getAmount());
        record.setType(request.getType());
        record.setCategory(request.getCategory());
        record.setDate(request.getDate());
        record.setNotes(request.getNotes());

        return toResponse(recordRepository.save(record));
    }

    public void delete(Long id) {

//        check if the record is present or not or is deleted
        FinancialRecord record = recordRepository.findById(id)
                .filter(r -> !r.isDeleted())
                .orElseThrow(() -> new AppException(
                        "Record not found", HttpStatus.NOT_FOUND));

        /*
        * if found then set as deleted SOFT DELETE
        * Boolean variable false
        * meaning the record is marked as deleted not actually deleted
        * */
        record.setDeleted(true);
        recordRepository.save(record);
    }
}