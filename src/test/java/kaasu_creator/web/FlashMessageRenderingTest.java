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
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.User;

/**
 * Flash messages only help if the target template actually renders them.
 * These tests render each redirect target with the flash attribute its
 * controller sets, asserting the message is visible — guarding against
 * set-but-never-shown flashes (the register-success and expense-delete
 * errors were both invisible before).
 */
@SpringBootTest
@AutoConfigureMockMvc
class FlashMessageRenderingTest {

    private static final String EMAIL = "flash@example.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDao userDao;

    @BeforeEach
    void seedUser() {
        if (userDao.findByEmail(EMAIL).isEmpty()) {
            userDao.save(new User(null, "Flash Tester", EMAIL, "hash", null));
        }
    }

    @Test
    void loginPage_rendersRegistrationSuccessFlash() throws Exception {
        mockMvc.perform(get("/login").flashAttr("success", "Account created! Please log in."))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Account created! Please log in.")));
    }

    @Test
    void registerPage_rendersDuplicateEmailErrorFlash() throws Exception {
        mockMvc.perform(get("/register").flashAttr("error", "Email is already registered"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Email is already registered")));
    }

    @Test
    void budgetPage_rendersExpenseErrorFlash() throws Exception {
        mockMvc.perform(get("/budget").with(user(EMAIL)).flashAttr("errorMessage", "Expense not found."))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Expense not found.")));
    }

    @Test
    void goalPage_rendersValidationErrorFlash() throws Exception {
        mockMvc.perform(get("/goal").with(user(EMAIL))
                        .flashAttr("error", "Target amount must be greater than zero."))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Target amount must be greater than zero.")));
    }
}
