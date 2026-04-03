package com.vishalsharma.financedashboardbackend.dto;

import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
@AllArgsConstructor
public class MonthlyTrendResponse {
    private int year;
    private int month;
    private TransactionType type;
    private BigDecimal total;
}