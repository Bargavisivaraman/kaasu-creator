package kaasu_creator.dao;

import java.sql.PreparedStatement;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import kaasu_creator.model.Goal;

@Repository
public class GoalDao {

    private final JdbcTemplate jdbc;

    public GoalDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // RowMapper converts a database row into a Goal object
    private final RowMapper<Goal> goalRowMapper = (rs, rowNum) -> {
        java.sql.Date deadline = rs.getDate("deadline");
        return new Goal(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("name"),
            rs.getBigDecimal("target_amount"),
            rs.getBigDecimal("current_amount"),
            deadline != null ? deadline.toLocalDate() : null,
            rs.getTimestamp("created_at")
        );
    };

    // INSERT a new goal and populate its generated id. Callers (roadmap
    // generation) need the id right after saving; without the key holder the
    // goal's id stayed null and every roadmap row failed its NOT NULL goal_id.
    public void save(Goal goal) {
        String sql = "INSERT INTO goals (user_id, name, target_amount, current_amount, deadline) VALUES (?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"id"});
            ps.setLong(1, goal.getUserId());
            ps.setString(2, goal.getName());
            ps.setBigDecimal(3, goal.getTargetAmount());
            ps.setBigDecimal(4, goal.getCurrentAmount());
            ps.setObject(5, goal.getDeadline());
            return ps;
        }, keyHolder);
        Number id = keyHolder.getKey();
        if (id != null) {
            goal.setId(id.longValue());
        }
    }

    // FIND all goals for a specific user
    public List<Goal> findByUserId(Long userId) {
        String sql = "SELECT id, user_id, name, target_amount, current_amount, deadline, created_at "
                   + "FROM goals WHERE user_id = ? ORDER BY created_at DESC";
        return jdbc.query(sql, goalRowMapper, userId);
    }

    // FIND a single goal by ID
    public Goal findById(Long id) {
        String sql = "SELECT id, user_id, name, target_amount, current_amount, deadline, created_at "
                   + "FROM goals WHERE id = ?";
        return jdbc.query(sql, goalRowMapper, id).stream().findFirst().orElse(null);
    }

    // UPDATE the current_amount of a goal (when user adds savings)
    public void updateCurrentAmount(Long goalId, java.math.BigDecimal newAmount) {
        String sql = "UPDATE goals SET current_amount = ? WHERE id = ?";
        jdbc.update(sql, newAmount, goalId);
    }

    // UPDATE the current_amount incrementally
    public void addToCurrentAmount(Long goalId, java.math.BigDecimal amountToAdd) {
        String sql = "UPDATE goals SET current_amount = current_amount + ? WHERE id = ?";
        jdbc.update(sql, amountToAdd, goalId);
    }

    // DELETE a goal, scoped to its owner so a user cannot delete another
    // user's goal by guessing its id. The goal's roadmap rows go with it via
    // the ON DELETE CASCADE on roadmaps.goal_id. Returns rows affected.
    public int deleteByIdAndUserId(Long id, Long userId) {
        String sql = "DELETE FROM goals WHERE id = ? AND user_id = ?";
        return jdbc.update(sql, id, userId);
    }
}