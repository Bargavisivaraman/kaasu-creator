package kaasu_creator.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.service.BudgetService;
import kaasu_creator.service.CurrentUserService;

/**
 * Verifies expense-add validation: bad input redirects with an error flash and
 * never reaches the service (a non-positive amount would corrupt the dashboard
 * balance math).
 */
@WebMvcTest(BudgetController.class)
@AutoConfigureMockMvc(addFilters = false)
class BudgetControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BudgetService budgetService;

    @MockBean
    private CurrentUserService currentUserService;

    @BeforeEach
    void auth() {
        when(currentUserService.requireUserId(any())).thenReturn(1L);
    }

    @Test
    void zeroAmount_isRejected() throws Exception {
        mockMvc.perform(post("/budget/add")
                        .param("title", "Coffee")
                        .param("category", "Food")
                        .param("amount", "0"))
                .andExpect(redirectedUrl("/budget"))
                .andExpect(flash().attributeExists("error"));

        verify(budgetService, never()).addExpense(any(), any(), any(), any());
    }

    @Test
    void negativeAmount_isRejected() throws Exception {
        mockMvc.perform(post("/budget/add")
                        .param("title", "Coffee")
                        .param("category", "Food")
                        .param("amount", "-4.50"))
                .andExpect(flash().attributeExists("error"));

        verify(budgetService, never()).addExpense(any(), any(), any(), any());
    }

    @Test
    void blankTitle_isRejected() throws Exception {
        mockMvc.perform(post("/budget/add")
                        .param("title", "   ")
                        .param("category", "Food")
                        .param("amount", "4.50"))
                .andExpect(flash().attributeExists("error"));

        verify(budgetService, never()).addExpense(any(), any(), any(), any());
    }

    @Test
    void validExpense_isSavedTrimmed() throws Exception {
        mockMvc.perform(post("/budget/add")
                        .param("title", "  Coffee  ")
                        .param("category", "Food")
                        .param("amount", "4.50"))
                .andExpect(redirectedUrl("/budget"))
                .andExpect(flash().attributeExists("success"));

        verify(budgetService).addExpense(1L, "Coffee", "Food", new BigDecimal("4.50"));
    }

    @Test
    void craftedCategory_isNormalizedToOther() throws Exception {
        // The form is a fixed <select>, so anything outside the known set can
        // only arrive from a hand-built request. It must not be stored as-is.
        mockMvc.perform(post("/budget/add")
                        .param("title", "Coffee")
                        .param("category", "=HYPERLINK(\"https://evil.example\")")
                        .param("amount", "4.50"))
                .andExpect(redirectedUrl("/budget"))
                .andExpect(flash().attributeExists("success"));

        verify(budgetService).addExpense(1L, "Coffee", "Other", new BigDecimal("4.50"));
    }

    @Test
    void blankCategory_isNormalizedToOther() throws Exception {
        mockMvc.perform(post("/budget/add")
                        .param("title", "Coffee")
                        .param("category", "   ")
                        .param("amount", "4.50"))
                .andExpect(flash().attributeExists("success"));

        verify(budgetService).addExpense(1L, "Coffee", "Other", new BigDecimal("4.50"));
    }

    @Test
    void knownCategory_isTrimmedNotRewritten() throws Exception {
        mockMvc.perform(post("/budget/add")
                        .param("title", "Bus pass")
                        .param("category", " Transport ")
                        .param("amount", "25.00"))
                .andExpect(flash().attributeExists("success"));

        verify(budgetService).addExpense(1L, "Bus pass", "Transport", new BigDecimal("25.00"));
    }

    @Test
    void budgetPage_monthParamNarrowsToThatMonth() throws Exception {
        when(budgetService.getExpensesForMonth(1L, java.time.YearMonth.of(2026, 11)))
                .thenReturn(java.util.List.of());
        when(budgetService.getTotalForMonth(1L, java.time.YearMonth.of(2026, 11)))
                .thenReturn(java.math.BigDecimal.ZERO);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/budget").param("month", "2026-11"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .model().attribute("selectedMonth", "2026-11"));

        verify(budgetService).getExpensesForMonth(1L, java.time.YearMonth.of(2026, 11));
        verify(budgetService, never()).getExpensesByUser(any());
    }

    @Test
    void budgetPage_garbageMonthFallsBackToAllTime() throws Exception {
        when(budgetService.getExpensesByUser(1L)).thenReturn(java.util.List.of());
        when(budgetService.getTotalExpenses(1L)).thenReturn(java.math.BigDecimal.ZERO);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/budget").param("month", "not-a-month"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .model().attribute("selectedMonth", org.hamcrest.Matchers.nullValue()));

        verify(budgetService).getExpensesByUser(1L);
        verify(budgetService, never()).getExpensesForMonth(any(), any());
    }
}
