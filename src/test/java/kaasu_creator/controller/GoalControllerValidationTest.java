package kaasu_creator.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.GoalService;

/**
 * Verifies goal-creation validation: bad input redirects with an error flash
 * and never reaches the service.
 */
@WebMvcTest(GoalController.class)
@AutoConfigureMockMvc(addFilters = false)
class GoalControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GoalService goalService;

    @MockBean
    private CurrentUserService currentUserService;

    private void auth() {
        when(currentUserService.requireUserId(any())).thenReturn(1L);
    }

    @Test
    void zeroTarget_isRejected() throws Exception {
        auth();
        mockMvc.perform(post("/goal/create")
                        .param("name", "Laptop")
                        .param("targetAmount", "0")
                        .param("deadline", "2026-12-31"))
                .andExpect(redirectedUrl("/goal"))
                .andExpect(flash().attributeExists("error"));

        verify(goalService, never()).createGoal(any(), any(), any(), any());
    }

    @Test
    void negativeTarget_isRejected() throws Exception {
        auth();
        mockMvc.perform(post("/goal/create")
                        .param("name", "Laptop")
                        .param("targetAmount", "-50")
                        .param("deadline", "2026-12-31"))
                .andExpect(flash().attributeExists("error"));

        verify(goalService, never()).createGoal(any(), any(), any(), any());
    }

    @Test
    void malformedDeadline_isRejectedInsteadOf500() throws Exception {
        auth();
        mockMvc.perform(post("/goal/create")
                        .param("name", "Laptop")
                        .param("targetAmount", "1500")
                        .param("deadline", "not-a-date"))
                .andExpect(redirectedUrl("/goal"))
                .andExpect(flash().attributeExists("error"));

        verify(goalService, never()).createGoal(any(), any(), any(), any());
    }
}
