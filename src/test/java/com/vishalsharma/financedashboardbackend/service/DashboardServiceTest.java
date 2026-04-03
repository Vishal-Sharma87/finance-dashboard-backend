package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.DashboardSummaryResponse;
import com.vishalsharma.financedashboardbackend.entity.FinancialRecord;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import com.vishalsharma.financedashboardbackend.repository.FinancialRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// hey junit, we are using mockito to fake our database interactions here
@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    // this is our fake database box
    @Mock private FinancialRecordRepository recordRepository;

    // this is the real service we are testing. mockito will shove the fake db inside it.
    @InjectMocks
    private DashboardService dashboardService;

    // declaring boxes to hold our dummy data
    private User mockUser;
    private FinancialRecord mockRecord;

    // run this before the test to get our dummy data ready
    @BeforeEach
    void setUp() {
        // we need a dummy user because the service maps the "createdBy.username"
        // if this is null, the test will crash with a null pointer exception!
        mockUser = User.builder()
                .username("vishal_sharma")
                .build();

        // a single dummy record to represent our "recent transactions"
        mockRecord = FinancialRecord.builder()
                .id(1L)
                .amount(new BigDecimal("1000.00"))
                .type(TransactionType.INCOME)
                .category("Freelance")
                .date(LocalDate.now())
                .notes("side gig")
                .deleted(false) // must be false, because the service filters out deleted ones!
                .createdBy(mockUser)
                .build();
    }

    // dashboard tests

    /*
     * test: get summary successfully
     * the dashboard service is basically a giant aggregator. it asks the db 5 different
     * questions and packs all the answers into one giant response object.
     * so, we just need to teach our fake db how to answer those 5 specific questions!
     */
    @Test
    @DisplayName("Get Summary — aggregates all data correctly")
    void getSummary_returnsCompleteDashboardData() {
        // 1. teach it how to answer the income question
        when(recordRepository.sumByType(TransactionType.INCOME))
                .thenReturn(new BigDecimal("5000.00"));

        // 2. teach it how to answer the expenses question
        when(recordRepository.sumByType(TransactionType.EXPENSE))
                .thenReturn(new BigDecimal("2000.00"));

        // 3. teach it how to answer the category totals question.
        // the repository returns a weird List of Object arrays, so we literally have to
        // build a fake list of object arrays to match it.
        List<Object[]> fakeCategoryData = List.of(
                new Object[]{"Salary", new BigDecimal("5000.00")},
                new Object[]{"Rent", new BigDecimal("2000.00")}
        );
        when(recordRepository.sumByCategory()).thenReturn(fakeCategoryData);

        // 4. teach it how to answer the monthly trends question.
        // again, building a weird object array: [month, year, type, total]
        List<Object[]> fakeTrendData = Collections.singletonList(
                new Object[]{4, 2026, "INCOME", new BigDecimal("5000.00")}
        );
        when(recordRepository.monthlyTrends()).thenReturn(fakeTrendData);

        // 5. teach it how to return the recent transactions.
        // the service uses a PageRequest to get a Page object, so we wrap our mockRecord
        // inside a fake PageImpl so the service doesn't get confused.
        when(recordRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(mockRecord)));

        // --- ACT ---
        // now that the fake db knows all the answers, we press the button!
        DashboardSummaryResponse response = dashboardService.getSummary();

        // --- ASSERT ---
        // time to check if the service did its math and packing correctly

        // check basic math (5000 income - 2000 expense = 3000 net)
        assertThat(response.getTotalIncome()).isEqualByComparingTo("5000.00");
        assertThat(response.getTotalExpenses()).isEqualByComparingTo("2000.00");
        assertThat(response.getNetBalance()).isEqualByComparingTo("3000.00");

        // check if it unpacked our weird category object arrays correctly into a map
        assertThat(response.getCategoryWiseTotals()).containsEntry("Salary", new BigDecimal("5000.00"));
        assertThat(response.getCategoryWiseTotals()).containsEntry("Rent", new BigDecimal("2000.00"));

        // check if it converted our weird trend object arrays into actual java objects
        assertThat(response.getMonthlyTrends()).hasSize(1);
        assertThat(response.getMonthlyTrends().get(0).getMonth()).isEqualTo(4);
        assertThat(response.getMonthlyTrends().get(0).getType()).isEqualTo(TransactionType.INCOME);

        // check if it mapped our database entity into a clean response dto for the frontend
        assertThat(response.getRecentTransactions()).hasSize(1);
        assertThat(response.getRecentTransactions().get(0).getCategory()).isEqualTo("Freelance");
        assertThat(response.getRecentTransactions().get(0).getCreatedBy()).isEqualTo("vishal_sharma");
    }
}