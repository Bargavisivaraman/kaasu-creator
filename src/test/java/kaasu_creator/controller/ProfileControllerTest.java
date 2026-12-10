package kaasu_creator.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.model.Goal;
import kaasu_creator.model.User;
import kaasu_creator.service.BudgetService;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.GoalService;
import kaasu_creator.service.TimesheetService;

@WebMvcTest(ProfileController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private CurrentUserService currentUserService;
    @MockBean private BudgetService budgetService;
    @MockBean private TimesheetService timesheetService;
    @MockBean private GoalService goalService;

    @BeforeEach
    void stubSummary() {
        when(budgetService.getTotalExpenses(any())).thenReturn(new BigDecimal("321.50"));
        when(timesheetService.getTotalEarned(any())).thenReturn(new BigDecimal("1200.00"));
        when(goalService.getGoalsByUser(any())).thenReturn(List.of(new Goal(), new Goal()));
    }

    @Test
    void showProfile_usesFullNameWhenPresent() throws Exception {
        when(currentUserService.requireUser(any()))
                .thenReturn(new User(1L, "Ada Lovelace", "ada@example.com", "hash", null));

        mockMvc.perform(get("/profile"))
                .andExpect(view().name("profile"))
                .andExpect(model().attribute("userName", "Ada Lovelace"))
                .andExpect(model().attribute("userEmail", "ada@example.com"));
    }

    @Test
    void showProfile_fallsBackToEmailWhenNameBlank() throws Exception {
        when(currentUserService.requireUser(any()))
                .thenReturn(new User(1L, "   ", "ada@example.com", "hash", null));

        mockMvc.perform(get("/profile"))
                .andExpect(view().name("profile"))
                .andExpect(model().attribute("userName", "ada@example.com"));
    }

    @Test
    void showProfile_summarizesTheAccount() throws Exception {
        when(currentUserService.requireUser(any()))
                .thenReturn(new User(1L, "Ada", "ada@example.com", "hash",
                        Timestamp.valueOf("2026-03-15 10:00:00")));

        mockMvc.perform(get("/profile"))
                .andExpect(model().attribute("memberSince", "March 15, 2026"))
                .andExpect(model().attribute("totalSpent", new BigDecimal("321.50")))
                .andExpect(model().attribute("totalEarned", new BigDecimal("1200.00")))
                .andExpect(model().attribute("goalCount", 2));
    }

    @Test
    void showProfile_hidesMemberSinceForLegacyRowsWithoutCreatedAt() throws Exception {
        when(currentUserService.requireUser(any()))
                .thenReturn(new User(1L, "Ada", "ada@example.com", "hash", null));

        mockMvc.perform(get("/profile"))
                .andExpect(model().attribute("memberSince", Matchers.nullValue()));
    }
}
