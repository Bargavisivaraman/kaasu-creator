package kaasu_creator.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Date;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.Job;
import kaasu_creator.model.TimesheetEntry;
import kaasu_creator.model.User;
import kaasu_creator.repository.JobRepository;
import kaasu_creator.repository.TimesheetRepository;

/**
 * Renders the timesheet WITH data. Thymeleaf parses attribute expressions
 * lazily, so broken expressions inside th:each rows only fail once rows
 * exist — an empty-dataset smoke test cannot catch them. This seeds a job
 * and a work entry so the job table, summary table, and history rows all
 * actually process.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TimesheetDataRenderingTest {

    private static final String EMAIL = "hours@example.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDao userDao;
    @Autowired private JobRepository jobRepository;
    @Autowired private TimesheetRepository timesheetRepository;

    @BeforeEach
    void seed() {
        if (userDao.findByEmail(EMAIL).isEmpty()) {
            userDao.save(new User(null, "Hours Tester", EMAIL, "hash", null));
        }
        Long userId = userDao.findByEmail(EMAIL).orElseThrow().getId();

        if (jobRepository.findByUserId(userId).isEmpty()) {
            jobRepository.save(new Job(null, userId, "Barista", new BigDecimal("21.50"), "", null));
            Long jobId = jobRepository.findByUserId(userId).get(0).getId();
            timesheetRepository.save(new TimesheetEntry(null, userId, jobId,
                    Date.valueOf("2026-07-01"), new BigDecimal("4.00"), "shift", null));
        }
    }

    @Test
    void timesheetPage_rendersWithJobsEntriesAndSummaries() throws Exception {
        mockMvc.perform(get("/timesheet").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Barista")))
                // formatted wage from the once-broken expressions
                .andExpect(content().string(Matchers.containsString("$21.50")))
                // earned = 4.00 h * 21.50 = 86.00 in the summary bar
                .andExpect(content().string(Matchers.containsString("86.00")));
    }
}
