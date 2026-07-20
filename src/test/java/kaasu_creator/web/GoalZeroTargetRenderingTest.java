package kaasu_creator.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.GoalDao;
import kaasu_creator.dao.UserDao;
import kaasu_creator.model.Goal;
import kaasu_creator.model.User;

/**
 * A zero-target goal row (possible before creation-time validation existed)
 * must not take down the goals page. Progress is now computed with a
 * zero-guard in the controller; this seeds the bad row directly through the
 * DAO to prove the page survives it.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GoalZeroTargetRenderingTest {

    private static final String EMAIL = "legacy-goal@example.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDao userDao;
    @Autowired private GoalDao goalDao;

    @BeforeEach
    void seedLegacyRow() {
        if (userDao.findByEmail(EMAIL).isEmpty()) {
            userDao.save(new User(null, "Legacy Tester", EMAIL, "hash", null));
        }
        Long userId = userDao.findByEmail(EMAIL).orElseThrow().getId();
        if (goalDao.findByUserId(userId).isEmpty()) {
            goalDao.save(new Goal(null, userId, "Broken Legacy Goal", BigDecimal.ZERO,
                    new BigDecimal("50"), LocalDate.now().plusWeeks(4), null));
        }
    }

    @Test
    void goalsPage_survivesZeroTargetGoal() throws Exception {
        mockMvc.perform(get("/goal").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Broken Legacy Goal")))
                .andExpect(content().string(Matchers.containsString("0</span>%")));
    }
}
