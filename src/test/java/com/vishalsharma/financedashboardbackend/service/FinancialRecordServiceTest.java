package com.vishalsharma.financedashboardbackend.service;

import com.vishalsharma.financedashboardbackend.dto.FinancialRecordRequest;
import com.vishalsharma.financedashboardbackend.dto.FinancialRecordResponse;
import com.vishalsharma.financedashboardbackend.entity.FinancialRecord;
import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.enums.TransactionType;
import com.vishalsharma.financedashboardbackend.exception.AppException;
import com.vishalsharma.financedashboardbackend.repository.FinancialRecordRepository;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Telling JUnit: "Hey, I'm going to use Mockito here to fake things.
// Don't bother starting up the whole heavy Spring Boot app or connecting to MySQL."
@ExtendWith(MockitoExtension.class)
class FinancialRecordServiceTest {

    // @Mock = FAKE DATABASES.
    // We are pretending these repositories exist so we can control exactly what they spit out.
    @Mock private FinancialRecordRepository recordRepository;
    @Mock private UserRepository userRepository;

    // @InjectMocks = THE REAL THING WE ARE TESTING.
    // Mockito is smart enough to look at this service, see it needs repositories,
    // and magically shove our fake @Mocks from above right into it.
    @InjectMocks
    private FinancialRecordService recordService;

    // Just declaring some empty boxes to hold our fake data
    private User mockUser;
    private FinancialRecord mockRecord;
    private FinancialRecordRequest validRequest;

    // Run this block of code before EVERY SINGLE TEST.
    // That way, if a test messes with the data, the next test still starts with a clean slate.
    @BeforeEach
    void setUp() {
        // Building a dummy user so my code thinks someone actually exists
        mockUser = User.builder()
                .id(1L)
                .username("vishal_sharma")
                .email("vishal.sharma@finance.com")
                .role(Role.ADMIN)
                .active(true)
                .build();

        // The fake JSON body that a user would send from the frontend (like Postman)
        validRequest = new FinancialRecordRequest();
        validRequest.setAmount(new BigDecimal("50000.00"));
        validRequest.setType(TransactionType.INCOME);
        validRequest.setCategory("Salary");
        validRequest.setDate(LocalDate.of(2024, 3, 1));
        validRequest.setNotes("March salary");

        // The fake database row that we pretend was saved
        mockRecord = FinancialRecord.builder()
                .id(1L)
                .amount(new BigDecimal("50000.00"))
                .type(TransactionType.INCOME)
                .category("Salary")
                .date(LocalDate.of(2024, 3, 1))
                .notes("March salary")
                .deleted(false) // very important for my soft-delete tests later!
                .createdBy(mockUser)
                .build();
    }

    // Okay, this part is kinda wild but necessary.
    // My service tries to grab the logged-in user from Spring Security.
    // Since we aren't running the real app, I have to literally fake the "bouncer" (SecurityContext)
    // and trick it into whispering "vishal.sharma@finance.com is logged in" to my service.
    private void mockSecurityContext() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("vishal.sharma@finance.com");
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);
    }

    // ─── Create Tests ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Create — valid request should return saved record")
    void create_validRequest_returnsResponse() {
        // 1. Trick the app into thinking I'm logged in
        mockSecurityContext();

        // 2. Tell the fake User DB: "If anyone asks for this email, give them my mockUser"
        when(userRepository.findByEmail("vishal.sharma@finance.com"))
                .thenReturn(Optional.of(mockUser));

        // 3. Tell the fake Record DB: "If anyone tries to save anything, just return my mockRecord"
        when(recordRepository.save(any(FinancialRecord.class))).thenReturn(mockRecord);

        // 4. Actually click the button (run the method we are testing)
        FinancialRecordResponse response = recordService.create(validRequest);

        // 5. Check if the answer we got back isn't broken and matches what we expect
        assertThat(response).isNotNull();
        assertThat(response.getAmount()).isEqualByComparingTo("50000.00");
        assertThat(response.getType()).isEqualTo(TransactionType.INCOME);
        assertThat(response.getCategory()).isEqualTo("Salary");
        assertThat(response.getCreatedBy()).isEqualTo("vishal_sharma");

        // 6. Double check that my code actually called the save() method on the fake DB.
        // If it didn't, we have a huge bug!
        verify(recordRepository).save(any(FinancialRecord.class));
    }

    // ─── Get By ID Tests ──────────────────────────────────────────────────────

    @Test
    @DisplayName("GetById — existing record should return response")
    void getById_existingRecord_returnsResponse() {
        // Teach the fake DB a rule: When asked for ID 1, spit out the mockRecord.
        when(recordRepository.findById(1L)).thenReturn(Optional.of(mockRecord));

        // Call the real method
        FinancialRecordResponse response = recordService.getById(1L);

        // Make sure it gave me back the right stuff
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getCategory()).isEqualTo("Salary");
    }

    @Test
    @DisplayName("GetById — non existent record should throw 404")
    void getById_nonExistentRecord_throwsNotFound() {
        // Testing the sad path!
        // Teach the fake DB to return absolutely nothing (Optional.empty) if someone asks for ID 99.
        when(recordRepository.findById(99L)).thenReturn(Optional.empty());

        // We EXPECT this to crash. If it doesn't crash, the test fails.
        // We are asserting that calling this method throws my custom AppException.
        assertThatThrownBy(() -> recordService.getById(99L))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Record not found");
    }

    @Test
    @DisplayName("GetById — soft deleted record should throw 404")
    void getById_softDeletedRecord_throwsNotFound() {
        // Oh right, we don't actually delete stuff in this app, we just hide it.
        // Let's manually flip the flag to true on my fake record.
        mockRecord.setDeleted(true);

        // The DB still finds it...
        when(recordRepository.findById(1L)).thenReturn(Optional.of(mockRecord));

        // ...BUT my service logic should see the 'deleted = true' flag and pretend it doesn't exist.
        // It should crash and throw a "Record not found" error just like the last test.
        assertThatThrownBy(() -> recordService.getById(1L))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Record not found");
    }

    // ─── Update Tests ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Update — valid request should return updated record")
    void update_validRequest_returnsUpdatedResponse() {
        // I don't need to mock the login here because my update method doesn't care who is logged in right now.

        // Let's pretend the user wants to change their salary to 55k.
        validRequest.setAmount(new BigDecimal("55000.00"));
        validRequest.setNotes("Updated by Vishal");

        // We need a fake record to represent what the DB will look like AFTER the save.
        FinancialRecord updatedRecord = FinancialRecord.builder()
                .id(1L)
                .amount(new BigDecimal("55000.00")) // <--- see, it's 55k now
                .type(TransactionType.INCOME)
                .category("Salary")
                .date(LocalDate.of(2024, 3, 1))
                .notes("Updated by Vishal")
                .deleted(false)
                .createdBy(mockUser)
                .build();

        // Rule 1: Find the old record first.
        when(recordRepository.findById(1L)).thenReturn(Optional.of(mockRecord));

        // Rule 2: When you go to save the changes, return the new 55k record.
        when(recordRepository.save(any(FinancialRecord.class))).thenReturn(updatedRecord);

        // Do the update!
        FinancialRecordResponse response = recordService.update(1L, validRequest);

        // Prove that the response actually has the new data.
        assertThat(response.getAmount()).isEqualByComparingTo("55000.00");
        assertThat(response.getNotes()).isEqualTo("Updated by Vishal");
    }

    // ─── Delete Tests ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Delete — existing record should mark as deleted")
    void delete_existingRecord_marksAsDeleted() {
        // DB finds the record we want to delete.
        when(recordRepository.findById(1L)).thenReturn(Optional.of(mockRecord));

        // Run the delete method.
        recordService.delete(1L);

        // Because we use "Soft Delete", we aren't actually erasing it.
        // I just need to make sure my code flipped the boolean flag to true.
        assertThat(mockRecord.isDeleted()).isTrue();

        // And make sure it actually saved that flag change to the database!
        verify(recordRepository).save(mockRecord);
    }

    @Test
    @DisplayName("Delete — non existent record should throw 404")
    void delete_nonExistentRecord_throwsNotFound() {
        // Try to delete a ghost. DB returns nothing.
        when(recordRepository.findById(99L)).thenReturn(Optional.empty());

        // Expect it to throw a fit and crash cleanly.
        assertThatThrownBy(() -> recordService.delete(99L))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Record not found");
    }
}