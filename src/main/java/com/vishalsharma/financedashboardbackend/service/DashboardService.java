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

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final FinancialRecordRepository recordRepository;

    public DashboardSummaryResponse getSummary() {

        // ─── Income & Expenses ────────────────────────────────────────────────
        BigDecimal totalIncome = recordRepository
                .sumByType(TransactionType.INCOME);

        BigDecimal totalExpenses = recordRepository
                .sumByType(TransactionType.EXPENSE);

        BigDecimal netBalance = totalIncome.subtract(totalExpenses);

        // ─── Category wise totals ─────────────────────────────────────────────
        List<Object[]> categoryData = recordRepository.sumByCategory();
        Map<String, BigDecimal> categoryWiseTotals = new HashMap<>();
        for (Object[] row : categoryData) {
            String category = (String) row[0];
            BigDecimal total = (BigDecimal) row[1];
            categoryWiseTotals.put(category, total);
        }

        // ─── Monthly trends ───────────────────────────────────────────────────
        List<Object[]> trendData = recordRepository.monthlyTrends();
        List<MonthlyTrendResponse> monthlyTrends = trendData.stream()
                .map(row -> MonthlyTrendResponse.builder()
                        .month((Integer) row[0])
                        .year((Integer) row[1])
                        .type(TransactionType.valueOf(row[2].toString()))
                        .total((BigDecimal) row[3])
                        .build())
                .toList();

        // ─── Recent 5 transactions ────────────────────────────────────────────
        List<FinancialRecordResponse> recentTransactions = recordRepository
                .findAll(PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "date")))
                .stream()
                .filter(r -> !r.isDeleted())
                .map(this::toResponse)
                .toList();

        return DashboardSummaryResponse.builder()
                .totalIncome(totalIncome)
                .totalExpenses(totalExpenses)
                .netBalance(netBalance)
                .categoryWiseTotals(categoryWiseTotals)
                .monthlyTrends(monthlyTrends)
                .recentTransactions(recentTransactions)
                .build();
    }

    // ─── Helper ───────────────────────────────────────────────────────────────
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
}