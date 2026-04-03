package com.vishalsharma.financedashboardbackend.repository;

import com.vishalsharma.financedashboardbackend.entity.FinancialRecord;
import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;

@Repository
public interface FinancialRecordRepository extends JpaRepository<FinancialRecord, Long> {

    // Filtered listing — only non-deleted records
    @Query("SELECT f FROM FinancialRecord f WHERE f.deleted = false " +
            "AND (:type IS NULL OR f.type = :type) " +
            "AND (:category IS NULL OR f.category = :category) " +
            "AND (:startDate IS NULL OR f.date >= :startDate) " +
            "AND (:endDate IS NULL OR f.date <= :endDate)")
    Page<FinancialRecord> findAllWithFilters(
            @Param("type") TransactionType type,
            @Param("category") String category,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable
    );

    // Dashboard summary queries
    @Query("SELECT COALESCE(SUM(f.amount), 0) FROM FinancialRecord f " +
            "WHERE f.deleted = false AND f.type = :type")
    BigDecimal sumByType(@Param("type") TransactionType type);

    @Query("SELECT f.category, COALESCE(SUM(f.amount), 0) FROM FinancialRecord f " +
            "WHERE f.deleted = false GROUP BY f.category")
    java.util.List<Object[]> sumByCategory();

    @Query("SELECT MONTH(f.date), YEAR(f.date), f.type, COALESCE(SUM(f.amount), 0) " +
            "FROM FinancialRecord f WHERE f.deleted = false " +
            "GROUP BY YEAR(f.date), MONTH(f.date), f.type " +
            "ORDER BY YEAR(f.date), MONTH(f.date)")
    java.util.List<Object[]> monthlyTrends();
}