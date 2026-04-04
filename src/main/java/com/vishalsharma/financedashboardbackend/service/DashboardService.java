package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.DashboardSummaryResponse;
import com.vishalsharma.financedashboardbackend.dto.FinancialRecordResponse;
import com.vishalsharma.financedashboardbackend.dto.MonthlyTrendResponse;
import com.vishalsharma.financedashboardbackend.entity.FinancialRecord;
import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import com.vishalsharma.financedashboardbackend.repository.FinancialRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/*
 * act as the main brain for the dashboard screen
 * gather all numbers and stats from the db and pack them into one giant summary for the frontend
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final FinancialRecordRepository recordRepository;

    public DashboardSummaryResponse getSummary() {

        /*
         * figure out how much money came in
         * add up all amounts where the type is INCOME
         */
        BigDecimal totalIncome = recordRepository
                .sumByType(TransactionType.INCOME);

        /*
         * add up all amounts where the type is EXPENSE
         */
        BigDecimal totalExpenses = recordRepository
                .sumByType(TransactionType.EXPENSE);

        /*
         * subtract expenses from income to get the net balance
         */
        BigDecimal netBalance = totalIncome.subtract(totalExpenses);

        /*
         * fetch a list of object arrays from the db to see where the money went
         * row[0] is the category name, row[1] is the total amount
         */
        List<Object[]> categoryData = recordRepository.sumByCategory();

        /*
         * create an empty map to hold the categories cleanly
         */
        Map<String, BigDecimal> categoryWiseTotals = new HashMap<>();

        /*
         * loop through the raw db list and stuff it into the clean map
         * to get key-value pairs like "Groceries" -> 500.00
         */
        for (Object[] row : categoryData) {
            String category = (String) row[0];
            BigDecimal total = (BigDecimal) row[1];
            categoryWiseTotals.put(category, total);
        }

        /*
         * fetch the user's monthly trend raw arrays from the db
         * row[0] = month, row[1] = year, row[2] = type, row[3] = total amount
         */
        List<Object[]> trendData = recordRepository.monthlyTrends();

        /*
         * use java streams to loop through the arrays and convert each one
         * into a clean MonthlyTrendResponse object for the frontend
         */
        List<MonthlyTrendResponse> monthlyTrends = trendData.stream()
                .map(row -> MonthlyTrendResponse.builder()
                        .month((Integer) row[0])
                        .year((Integer) row[1])
                        .type(TransactionType.valueOf(row[2].toString()))
                        .total((BigDecimal) row[3])
                        .build())
                .toList();

        /*
         * ask the db for page 0, size 5, sorted newest to oldest by date
         */
        List<FinancialRecordResponse> recentTransactions = recordRepository
                .findAll(PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "date")))
                .stream()
                /*
                 * filter out soft-deleted ghost records
                 */
                .filter(r -> !r.isDeleted())
                /*
                 * convert heavy database entities into clean response objects
                 */
                .map(this::toResponse)
                .toList();

        /*
         * take all the calculated pieces and shove them into one massive summary object to send back
         */
        return DashboardSummaryResponse.builder()
                .totalIncome(totalIncome)
                .totalExpenses(totalExpenses)
                .netBalance(netBalance)
                .categoryWiseTotals(categoryWiseTotals)
                .monthlyTrends(monthlyTrends)
                .recentTransactions(recentTransactions)
                .build();
    }

    /*
     * convert the heavy database entity into a lightweight, clean response object
     * grab only the exact fields the frontend needs to show
     */
    private FinancialRecordResponse toResponse(FinancialRecord record) {
        return FinancialRecordResponse.builder()
                .id(record.getId())
                .amount(record.getAmount())
                .type(record.getType())
                .category(record.getCategory())
                .date(record.getDate())
                .notes(record.getNotes())
                /*
                 * extract just the username string instead of the whole user object
                 */
                .createdBy(record.getCreatedBy().getUsername())
                .createdAt(record.getCreatedAt())
                .build();
    }
}