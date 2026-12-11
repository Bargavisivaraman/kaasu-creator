package kaasu_creator.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.Expense;
import kaasu_creator.dao.ExpenseDao;
import kaasu_creator.model.User;

/**
 * Full render of the budget page's edit card with real data. Thymeleaf
 * parses expressions lazily, so the card's pre-filled inputs and selected
 * category only execute with an actual editingExpense; this is the test
 * that would catch a broken expression inside the card.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExpenseEditRenderingTest {

    private static final String EMAIL = "edit-render@example.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDao userDao;
    @Autowired private ExpenseDao expenseDao;
    @Autowired private JdbcTemplate jdbc;

    private Long userId;
    private Long expenseId;

    @BeforeEach
    void seed() {
        if (userDao.findByEmail(EMAIL).isEmpty()) {
            userDao.save(new User(null, "Edit Tester", EMAIL, "hash", null));
        }
        userId = userDao.findByEmail(EMAIL).orElseThrow().getId();
        jdbc.update("DELETE FROM expenses WHERE user_id = ?", userId);
        expenseDao.save(new Expense(null, userId, "Groceries & snacks", "Food",
                new BigDecimal("42.50"), null));
        expenseId = expenseDao.findByUserId(userId).get(0).getId();
    }

    @Test
    void editCard_rendersPrefilledForAnOwnedExpense() throws Exception {
        mockMvc.perform(get("/budget").param("edit", String.valueOf(expenseId))
                        .with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("✏️ Edit Expense")))
                .andExpect(content().string(Matchers.containsString("Groceries &amp; snacks")))
                .andExpect(content().string(Matchers.containsString("42.5")))
                // The delete control must be a real form: a CSRF token is
                // injected into th:action forms, and the old JS-built form
                // sent none (and its onclick inline expression never ran).
                .andExpect(content().string(Matchers.containsString("action=\"/budget/delete\"")))
                .andExpect(content().string(
                        Matchers.containsString("name=\"expenseId\" value=\"" + expenseId + "\"")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("confirmDelete("))));
    }

    @Test
    void editCard_isAbsentForAForeignOrUnknownExpense() throws Exception {
        mockMvc.perform(get("/budget").param("edit", "999999")
                        .with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString("✏️ Edit Expense"))))
                .andExpect(content().string(Matchers.containsString("Add Expense")));
    }
}
