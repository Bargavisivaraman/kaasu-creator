package kaasu_creator.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.model.User;
import kaasu_creator.service.BudgetService;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.IncomeService;
import kaasu_creator.service.TimesheetService;

@WebMvcTest(DashboardController.class)
@AutoConfigureMockMvc(addFilters = false)
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private CurrentUserService currentUserService;
    @MockBean private IncomeService incomeService;
    @MockBean private BudgetService budgetService;
    @MockBean private TimesheetService timesheetService;

    @Test
    void showDashboard_computesBalanceFromIncomeEarningsAndExpenses() throws Exception {
        when(currentUserService.requireUser(any()))
                .thenReturn(new User(5L, "Bo", "bo@example.com", "hash", null));
        when(incomeService.getTotalIncome(5L)).thenReturn(new BigDecimal("2000"));
        when(timesheetService.getTotalEarned(5L)).thenReturn(new BigDecimal("300"));
        when(budgetService.getTotalExpenses(5L)).thenReturn(new BigDecimal("500"));

        mockMvc.perform(get("/dashboard"))
                .andExpect(view().name("dashboard"))
                .andExpect(model().attribute("userName", "Bo"))
                // Extra income + timesheet earnings; work-hour money used to
                // be invisible here.
                .andExpect(model().attribute("totalIncome", new BigDecimal("2300")))
                .andExpect(model().attribute("totalExpenses", new BigDecimal("500")))
                .andExpect(model().attribute("currentBalance", new BigDecimal("1800")));
    }

    @Test
    void deleteAccount_deletesCurrentUserAndRedirectsWithConfirmationParam() throws Exception {
        mockMvc.perform(post("/dashboard/delete-account"))
                .andExpect(redirectedUrl("/login?deleted"));

        verify(currentUserService).deleteCurrentUser(any());
    }
}
