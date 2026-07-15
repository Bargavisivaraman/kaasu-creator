package kaasu_creator.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.GoalDao;
import kaasu_creator.dao.RoadmapDao;
import kaasu_creator.dao.UserDao;
import kaasu_creator.model.Goal;
import kaasu_creator.model.Roadmap;
import kaasu_creator.model.User;

/**
 * Renders the goal roadmap page end-to-end against H2. GET /goal/view used to
 * 500 unconditionally because the goal-detail template did not exist.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GoalDetailRenderingTest {

    private static final String EMAIL = "roadmap@example.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserDao userDao;
    @Autowired private GoalDao goalDao;
    @Autowired private RoadmapDao roadmapDao;

    private Long goalId;

    @BeforeEach
    void seed() {
        if (userDao.findByEmail(EMAIL).isEmpty()) {
            userDao.save(new User(null, "Roadmap Tester", EMAIL, "hash", null));
        }
        Long userId = userDao.findByEmail(EMAIL).orElseThrow().getId();

        goalDao.save(new Goal(null, userId, "Test Laptop Fund", new BigDecimal("1000"),
                new BigDecimal("250"), LocalDate.now().plusWeeks(8), null));
        goalId = goalDao.findByUserId(userId).get(0).getId();

        roadmapDao.saveAll(List.of(
                new Roadmap(null, goalId, 1, new BigDecimal("125"), "completed"),
                new Roadmap(null, goalId, 2, new BigDecimal("125"), "pending")));
    }

    @Test
    void goalDetailPage_rendersGoalAndRoadmap() throws Exception {
        mockMvc.perform(get("/goal/view").param("goalId", String.valueOf(goalId))
                        .with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Test Laptop Fund")))
                .andExpect(content().string(Matchers.containsString("Weekly Roadmap")))
                .andExpect(content().string(Matchers.containsString("Week")))
                .andExpect(content().string(Matchers.containsString("completed")));
    }

    @Test
    void goalsPage_linksToTheRoadmap() throws Exception {
        mockMvc.perform(get("/goal").with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("/goal/view?goalId=")));
    }
}
