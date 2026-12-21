package kaasu_creator.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.User;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.IncomeService;
import kaasu_creator.service.JobService;
import kaasu_creator.service.TimesheetService;

/**
 * Verifies income job-save validation: blank names and negative wages redirect
 * with an error flash and never reach the service.
 */
@WebMvcTest(IncomeController.class)
@AutoConfigureMockMvc(addFilters = false)
class IncomeControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private JobService jobService;
    @MockBean private IncomeService incomeService;
    @MockBean private TimesheetService timesheetService;
    @MockBean private UserDao userDao;
    @MockBean private CurrentUserService currentUserService;

    @BeforeEach
    void auth() {
        when(currentUserService.requireUser(any()))
                .thenReturn(new User(1L, "Tester", "t@example.com", "hash", null));
        when(currentUserService.requireUserId(any())).thenReturn(1L);
    }

    @Test
    void blankJobName_isRejected() throws Exception {
        mockMvc.perform(post("/income/job/save")
                        .param("jobName", "   ")
                        .param("hourlyWage", "20.00"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(jobService, never()).addJob(any());
    }

    @Test
    void negativeWage_isRejected() throws Exception {
        mockMvc.perform(post("/income/job/save")
                        .param("jobName", "Barista")
                        .param("hourlyWage", "-5"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(jobService, never()).addJob(any());
    }

    @Test
    void validJob_isSaved() throws Exception {
        mockMvc.perform(post("/income/job/save")
                        .param("jobName", "Barista")
                        .param("hourlyWage", "21.50"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(jobService).addJob(any());
    }

    @Test
    void workEntryWithNegativeHours_isRejected() throws Exception {
        mockMvc.perform(post("/income/work/save")
                        .param("jobId", "7")
                        .param("workDate", "2026-11-16")
                        .param("hoursWorked", "-3"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(timesheetService, never()).save(any());
    }

    @Test
    void workEntryWithZeroHours_isRejected() throws Exception {
        mockMvc.perform(post("/income/work/save")
                        .param("jobId", "7")
                        .param("workDate", "2026-11-16")
                        .param("hoursWorked", "0"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(timesheetService, never()).save(any());
    }

    @Test
    void workEntryOver24Hours_isRejected() throws Exception {
        mockMvc.perform(post("/income/work/save")
                        .param("jobId", "7")
                        .param("workDate", "2026-11-16")
                        .param("hoursWorked", "25"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(timesheetService, never()).save(any());
    }

    @Test
    void validWorkEntry_isSaved() throws Exception {
        when(jobService.getJobByIdAndUser(7L, 1L)).thenReturn(java.util.Optional.of(
                new kaasu_creator.model.Job(7L, 1L, "Barista",
                        new java.math.BigDecimal("20.00"), "", null)));

        mockMvc.perform(post("/income/work/save")
                        .param("jobId", "7")
                        .param("workDate", "2026-11-16")
                        .param("hoursWorked", "6.5"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(timesheetService).save(any());
    }

    @Test
    void deleteIncome_confirmsAndReturnsToTheExtraTab() throws Exception {
        auth();
        when(incomeService.deleteIncome(5L, 1L)).thenReturn(1);

        mockMvc.perform(post("/income/delete").param("incomeId", "5"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("successMessage"))
                .andExpect(flash().attribute("activeTab", "extra"));

        verify(incomeService).deleteIncome(5L, 1L);
    }

    @Test
    void deleteIncome_flashesNotFoundWhenTheOwnerScopedDeleteMatchesNothing() throws Exception {
        auth();
        when(incomeService.deleteIncome(99L, 1L)).thenReturn(0);

        mockMvc.perform(post("/income/delete").param("incomeId", "99"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    void extraIncome_savesTrimmedNotesAndNullsBlankOnes() throws Exception {
        auth();

        mockMvc.perform(post("/income/save")
                        .param("sourceName", "Sold textbooks", "Cashback")
                        .param("amount", "80.00", "5.00")
                        .param("notes", "  paid in cash  ", "   "))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("successMessage"));

        org.mockito.ArgumentCaptor<kaasu_creator.model.Income> captor =
                org.mockito.ArgumentCaptor.forClass(kaasu_creator.model.Income.class);
        verify(incomeService, org.mockito.Mockito.times(2)).addIncome(captor.capture());
        assertThat(captor.getAllValues().get(0).getNotes()).isEqualTo("paid in cash");
        assertThat(captor.getAllValues().get(1).getNotes()).isNull();
    }

    @Test
    void extraIncome_savesWithoutAnyNotesParam() throws Exception {
        auth();

        mockMvc.perform(post("/income/save")
                        .param("sourceName", "Gift")
                        .param("amount", "25.00"))
                .andExpect(flash().attributeExists("successMessage"));

        org.mockito.ArgumentCaptor<kaasu_creator.model.Income> captor =
                org.mockito.ArgumentCaptor.forClass(kaasu_creator.model.Income.class);
        verify(incomeService).addIncome(captor.capture());
        assertThat(captor.getValue().getNotes()).isNull();
    }

    @Test
    void editIncome_updatesAndReturnsToTheExtraTab() throws Exception {
        auth();
        when(incomeService.updateIncome(7L, 1L, "Birthday gift",
                new java.math.BigDecimal("120.00"), "from grandma")).thenReturn(1);

        mockMvc.perform(post("/income/edit")
                        .param("incomeId", "7")
                        .param("sourceName", "  Birthday gift  ")
                        .param("amount", "120.00")
                        .param("notes", "from grandma"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attribute("activeTab", "extra"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(incomeService).updateIncome(7L, 1L, "Birthday gift",
                new java.math.BigDecimal("120.00"), "from grandma");
    }

    @Test
    void editIncome_treatsABlankNoteAsNull() throws Exception {
        auth();
        when(incomeService.updateIncome(7L, 1L, "Gift",
                new java.math.BigDecimal("100"), null)).thenReturn(1);

        mockMvc.perform(post("/income/edit")
                        .param("incomeId", "7")
                        .param("sourceName", "Gift")
                        .param("amount", "100")
                        .param("notes", "   "))
                .andExpect(flash().attributeExists("successMessage"));

        verify(incomeService).updateIncome(7L, 1L, "Gift",
                new java.math.BigDecimal("100"), null);
    }

    @Test
    void editIncome_rejectsANonPositiveAmountAndReturnsToTheCard() throws Exception {
        auth();

        mockMvc.perform(post("/income/edit")
                        .param("incomeId", "7")
                        .param("sourceName", "Gift")
                        .param("amount", "0"))
                .andExpect(redirectedUrl("/income?editIncome=7"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(incomeService, org.mockito.Mockito.never())
                .updateIncome(any(), any(), any(), any(), any());
    }

    @Test
    void editIncome_flashesNotFoundWhenTheOwnerScopedUpdateMatchesNothing() throws Exception {
        auth();
        when(incomeService.updateIncome(99L, 1L, "Gift",
                new java.math.BigDecimal("100"), null)).thenReturn(0);

        mockMvc.perform(post("/income/edit")
                        .param("incomeId", "99")
                        .param("sourceName", "Gift")
                        .param("amount", "100"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    void editJob_updatesNameAndWageKeepingNotes() throws Exception {
        auth();
        kaasu_creator.model.Job job = new kaasu_creator.model.Job(
                7L, 1L, "Barista", new java.math.BigDecimal("15.00"),
                "weekend shifts", null);
        when(jobService.getJobByIdAndUser(7L, 1L))
                .thenReturn(java.util.Optional.of(job));
        when(jobService.updateJob(job)).thenReturn(1);

        mockMvc.perform(post("/income/job/edit")
                        .param("jobId", "7")
                        .param("jobName", "  Head barista  ")
                        .param("hourlyWage", "17.50"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attribute("activeTab", "jobs"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(jobService).updateJob(job);
        org.assertj.core.api.Assertions.assertThat(job.getJobName()).isEqualTo("Head barista");
        org.assertj.core.api.Assertions.assertThat(job.getHourlyWage())
                .isEqualByComparingTo("17.50");
        org.assertj.core.api.Assertions.assertThat(job.getNotes()).isEqualTo("weekend shifts");
    }

    @Test
    void editJob_rejectsABlankNameAndReturnsToThePanel() throws Exception {
        auth();

        mockMvc.perform(post("/income/job/edit")
                        .param("jobId", "7")
                        .param("jobName", "   ")
                        .param("hourlyWage", "17.50"))
                .andExpect(redirectedUrl("/income?editJob=7"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(jobService, org.mockito.Mockito.never()).updateJob(any());
    }

    @Test
    void editJob_rejectsANegativeWage() throws Exception {
        auth();

        mockMvc.perform(post("/income/job/edit")
                        .param("jobId", "7")
                        .param("jobName", "Barista")
                        .param("hourlyWage", "-1"))
                .andExpect(redirectedUrl("/income?editJob=7"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(jobService, org.mockito.Mockito.never()).updateJob(any());
    }

    @Test
    void editJob_flashesNotFoundForAForeignOrUnknownJob() throws Exception {
        auth();
        when(jobService.getJobByIdAndUser(99L, 1L))
                .thenReturn(java.util.Optional.empty());

        mockMvc.perform(post("/income/job/edit")
                        .param("jobId", "99")
                        .param("jobName", "Barista")
                        .param("hourlyWage", "17.50"))
                .andExpect(redirectedUrl("/income"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(jobService, org.mockito.Mockito.never()).updateJob(any());
    }
}
