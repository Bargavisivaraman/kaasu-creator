package kaasu_creator.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.model.Job;
import kaasu_creator.model.User;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.JobService;
import kaasu_creator.service.TimesheetService;

/**
 * Verifies timesheet row bounds: zero, negative, and >24h rows are skipped
 * (surfacing the no-valid-rows error when nothing survives), while a full
 * 24-hour day still saves.
 */
@WebMvcTest(TimesheetController.class)
@AutoConfigureMockMvc(addFilters = false)
class TimesheetControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private TimesheetService timesheetService;
    @MockBean private JobService jobService;
    @MockBean private CurrentUserService currentUserService;

    @BeforeEach
    void auth() {
        when(currentUserService.requireUser(any()))
                .thenReturn(new User(1L, "Tester", "t@example.com", "hash", null));
        when(currentUserService.requireUserId(any())).thenReturn(1L);
        Job job = new Job();
        job.setId(7L);
        job.setUserId(1L);
        job.setJobName("Barista");
        job.setHourlyWage(new BigDecimal("20.00"));
        when(jobService.getJobByIdAndUser(eq(7L), eq(1L))).thenReturn(Optional.of(job));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder row(String hours) {
        return post("/timesheet/entries")
                .param("jobId", "7")
                .param("workDate", "2026-11-09")
                .param("hoursWorked", hours);
    }

    @Test
    void moreThan24Hours_isSkippedWithError() throws Exception {
        mockMvc.perform(row("25"))
                .andExpect(redirectedUrl("/timesheet"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(timesheetService, never()).save(any());
    }

    @Test
    void zeroHours_isSkippedWithError() throws Exception {
        mockMvc.perform(row("0"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(timesheetService, never()).save(any());
    }

    @Test
    void exactly24Hours_isSaved() throws Exception {
        mockMvc.perform(row("24"))
                .andExpect(redirectedUrl("/timesheet"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(timesheetService).save(any());
    }

    @Test
    void jobUpdateMatchingNoRows_flashesErrorNotSuccess() throws Exception {
        // Owner-scoped UPDATE matches 0 rows for someone else's job id;
        // this used to flash "Job updated successfully." anyway.
        when(jobService.updateJob(any())).thenReturn(0);

        mockMvc.perform(post("/timesheet/job/save")
                        .param("jobId", "99")
                        .param("jobName", "Barista")
                        .param("hourlyWage", "20.00"))
                .andExpect(redirectedUrl("/timesheet"))
                .andExpect(flash().attribute("errorMessage", "Job not found."))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    void jobUpdateMatchingARow_flashesSuccess() throws Exception {
        when(jobService.updateJob(any())).thenReturn(1);

        mockMvc.perform(post("/timesheet/job/save")
                        .param("jobId", "7")
                        .param("jobName", "Barista")
                        .param("hourlyWage", "22.00"))
                .andExpect(redirectedUrl("/timesheet"))
                .andExpect(flash().attributeExists("successMessage"));
    }
}
