package kaasu_creator.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import kaasu_creator.dao.GoalDao;
import kaasu_creator.dao.RoadmapDao;
import kaasu_creator.model.Goal;
import kaasu_creator.model.Roadmap;

/**
 * Runs GoalService against real DAOs over the schema instead of mocks.
 *
 * Regression test: GoalDao.save used to discard the generated goal id, so
 * every roadmap row was inserted with a NULL goal_id — which the NOT NULL
 * constraint rejected, turning every goal creation into a 500 (with the goal
 * row already inserted and no roadmap ever persisted). The mocked service
 * test could not catch this.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({GoalDao.class, RoadmapDao.class})
@Sql(scripts = "classpath:schema.sql")
class GoalServiceIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GoalDao goalDao;

    @Autowired
    private RoadmapDao roadmapDao;

    private GoalService goalService;
    private Long userId;

    @BeforeEach
    void setUp() {
        goalService = new GoalService(goalDao, roadmapDao);
        jdbc.update("INSERT INTO users (full_name, email, password) VALUES (?, ?, ?)",
                "Tester", "tester@example.com", "hash");
        userId = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class,
                "tester@example.com");
    }

    @Test
    void createGoal_persistsWeeklyRoadmapForTheSavedGoal() {
        Goal goal = goalService.createGoal(userId, "Laptop",
                new BigDecimal("1000"), LocalDate.now().plusWeeks(8));

        assertThat(goal.getId()).isNotNull();

        List<Roadmap> roadmap = roadmapDao.findByGoalId(goal.getId());
        assertThat(roadmap).hasSize(8);
        assertThat(roadmap)
                .allSatisfy(week -> assertThat(week.getGoalId()).isEqualTo(goal.getId()));
        assertThat(roadmap.get(0).getWeekNumber()).isEqualTo(1);
        assertThat(roadmap.get(0).getTargetAmount()).isEqualByComparingTo("125");
    }
}
