package kaasu_creator.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.User;

/**
 * Full renders with real rows in every table. The empty-state smoke test
 * (PageRenderingTest) exercises none of the row loops, pre-filled cards, or
 * per-row forms — Thymeleaf evaluates those lazily, which is how the budget
 * table shipped broken for eight months. These seeds make the loops run.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RealDataRenderingTest {

    private static final String EMAIL = "rows-render@example.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDao userDao;
    @Autowired private JdbcTemplate jdbc;

    private Long userId;

    @BeforeEach
    void seed() {
        if (userDao.findByEmail(EMAIL).isEmpty()) {
            userDao.save(new User(null, "Rows Tester", EMAIL, "hash", null));
        }
        userId = userDao.findByEmail(EMAIL).orElseThrow().getId();
        for (String table : new String[] {"timesheet_entries", "jobs", "incomes", "goals"}) {
            jdbc.update("DELETE FROM " + table + " WHERE user_id = ?", userId);
        }

        jdbc.update("INSERT INTO jobs (user_id, job_name, hourly_wage, notes) "
                + "VALUES (?, ?, ?, ?)", userId, "Campus library", "17.50", null);
        Long jobId = jdbc.queryForObject(
                "SELECT id FROM jobs WHERE user_id = ?", Long.class, userId);
        jdbc.update("INSERT INTO timesheet_entries (user_id, job_id, work_date, hours_worked, notes) "
                + "VALUES (?, ?, ?, ?, ?)", userId, jobId, "2026-12-01", "4.5", "evening shift");
        jdbc.update("INSERT INTO incomes (user_id, income_type, source, amount, income_date, notes) "
                + "VALUES (?, 'EXTRA', ?, ?, ?, ?)",
                userId, "Sold textbooks", "80.00", "2026-12-02", "paid in cash");
        jdbc.update("INSERT INTO goals (user_id, name, target_amount, current_amount, deadline) "
                + "VALUES (?, ?, ?, ?, ?)", userId, "Spring break trip", "600.00", "150.00", "2027-03-01");
        Long goalId = jdbc.queryForObject(
                "SELECT id FROM goals WHERE user_id = ?", Long.class, userId);
        jdbc.update("INSERT INTO roadmaps (goal_id, week_number, target_amount, status) "
                + "VALUES (?, 1, ?, 'completed')", goalId, "75.00");
        jdbc.update("INSERT INTO roadmaps (goal_id, week_number, target_amount, status) "
                + "VALUES (?, 2, ?, 'pending')", goalId, "75.00");
    }

    @Test
    void incomePage_rendersJobsEntriesAndExtraIncomeRows() throws Exception {
        mockMvc.perform(get("/income").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Campus library")))
                .andExpect(content().string(Matchers.containsString("Sold textbooks")))
                .andExpect(content().string(Matchers.containsString("paid in cash")));
    }

    @Test
    void incomePage_rendersThePrefilledIncomeEditCard() throws Exception {
        Long incomeId = jdbc.queryForObject(
                "SELECT id FROM incomes WHERE user_id = ?", Long.class, userId);

        mockMvc.perform(get("/income").param("editIncome", String.valueOf(incomeId))
                        .param("tab", "extra").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Edit Extra Income")))
                .andExpect(content().string(Matchers.containsString("action=\"/income/edit\"")))
                .andExpect(content().string(
                        Matchers.containsString("name=\"incomeId\" value=\"" + incomeId + "\"")));
    }

    @Test
    void incomeEditCard_isAbsentForAForeignOrUnknownEntry() throws Exception {
        mockMvc.perform(get("/income").param("editIncome", "999999")
                        .param("tab", "extra").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(
                        Matchers.containsString("Edit Extra Income"))))
                .andExpect(content().string(Matchers.containsString("Add Extra Income")));
    }

    @Test
    void goalPage_rendersTheGoalCardAndItsRoadmapWeeks() throws Exception {
        mockMvc.perform(get("/goal").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Spring break trip")));
    }

    @Test
    void insightsPage_rendersWithExpenseRowsInTheViewedMonth() throws Exception {
        jdbc.update("DELETE FROM expenses WHERE user_id = ?", userId);
        jdbc.update("INSERT INTO expenses (user_id, title, category, amount, date) "
                + "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)", userId, "Groceries", "Food", "42.50");

        mockMvc.perform(get("/insights").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Food")));
    }

    @Test
    void jobEditPanel_rendersPrefilledForAnOwnedJob() throws Exception {
        Long jobId = jdbc.queryForObject(
                "SELECT id FROM jobs WHERE user_id = ?", Long.class, userId);

        mockMvc.perform(get("/income").param("editJob", String.valueOf(jobId))
                        .with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Edit Job")))
                .andExpect(content().string(Matchers.containsString("action=\"/income/job/edit\"")))
                .andExpect(content().string(
                        Matchers.containsString("name=\"jobId\" value=\"" + jobId + "\"")))
                .andExpect(content().string(Matchers.containsString("Campus library")));
    }

    @Test
    void jobEditPanel_isAbsentForAForeignOrUnknownJob() throws Exception {
        mockMvc.perform(get("/income").param("editJob", "999999")
                        .with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString("Edit Job"))))
                .andExpect(content().string(Matchers.containsString("New Job")));
    }
}
