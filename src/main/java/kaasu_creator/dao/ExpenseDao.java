package kaasu_creator.dao;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import kaasu_creator.model.CategorySpend;
import kaasu_creator.model.Expense;

@Repository
public class ExpenseDao {

    private final JdbcTemplate jdbc;

    public ExpenseDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // RowMapper converts a database row into an Expense object
    private final RowMapper<Expense> expenseRowMapper = (rs, rowNum) -> new Expense(
        rs.getLong("id"),
        rs.getLong("user_id"),
        rs.getString("title"),
        rs.getString("category"),
        rs.getBigDecimal("amount"),
        rs.getTimestamp("date")
    );

    // INSERT a new expense
    public void save(Expense expense) {
        String sql = "INSERT INTO expenses (user_id, title, category, amount) VALUES (?, ?, ?, ?)";
        jdbc.update(sql, expense.getUserId(), expense.getTitle(), expense.getCategory(), expense.getAmount());
    }

    // FIND all expenses for a specific user, ordered by date (newest first)
    public List<Expense> findByUserId(Long userId) {
        String sql = "SELECT id, user_id, title, category, amount, date "
                   + "FROM expenses WHERE user_id = ? ORDER BY date DESC";
        return jdbc.query(sql, expenseRowMapper, userId);
    }

    // SUM all expenses for a specific user
    public BigDecimal sumByUserId(Long userId) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE user_id = ?";
        return jdbc.queryForObject(sql, BigDecimal.class, userId);
    }

    // FIND one expense, scoped to its owner. Returns null when it does not
    // exist or belongs to someone else, without saying which.
    public Expense findByIdAndUserId(Long id, Long userId) {
        String sql = "SELECT id, user_id, title, category, amount, date "
                   + "FROM expenses WHERE id = ? AND user_id = ?";
        List<Expense> rows = jdbc.query(sql, expenseRowMapper, id, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // UPDATE an expense's editable fields, scoped to its owner. Returns the
    // number of rows affected (0 when missing or not theirs).
    public int updateByIdAndUserId(Long id, Long userId, String title, String category,
                                   java.math.BigDecimal amount) {
        String sql = "UPDATE expenses SET title = ?, category = ?, amount = ? "
                   + "WHERE id = ? AND user_id = ?";
        return jdbc.update(sql, title, category, amount, id, userId);
    }

    // DELETE an expense by ID, scoped to its owner so a user cannot delete
    // another user's expense. Returns the number of rows affected.
    public int deleteByIdAndUserId(Long id, Long userId) {
        String sql = "DELETE FROM expenses WHERE id = ? AND user_id = ?";
        return jdbc.update(sql, id, userId);
    }

    // FIND expenses inside a half-open window [start, end), owner-scoped,
    // newest first. Columns mirror findByUserId so the shared row mapper fits.
    public List<Expense> findByUserIdBetween(Long userId, Timestamp startInclusive, Timestamp endExclusive) {
        String sql = "SELECT id, user_id, title, category, amount, date "
                   + "FROM expenses WHERE user_id = ? AND date >= ? AND date < ? ORDER BY date DESC";
        return jdbc.query(sql, expenseRowMapper, userId, startInclusive, endExclusive);
    }

    // SUM per category inside a half-open window [start, end), owner-scoped,
    // largest categories first. The boundaries are bound as parameters so the
    // SQL stays portable between Postgres (production) and H2 (tests).
    public List<CategorySpend> sumByCategoryBetween(Long userId, Timestamp startInclusive, Timestamp endExclusive) {
        String sql = "SELECT category, SUM(amount) AS total FROM expenses "
                   + "WHERE user_id = ? AND date >= ? AND date < ? "
                   + "GROUP BY category ORDER BY total DESC, category ASC";
        return jdbc.query(sql, (rs, rowNum) -> new CategorySpend(
                rs.getString("category"), rs.getBigDecimal("total")),
                userId, startInclusive, endExclusive);
    }

    // SUM all expenses inside a half-open window [start, end), owner-scoped.
    public BigDecimal sumBetween(Long userId, Timestamp startInclusive, Timestamp endExclusive) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM expenses "
                   + "WHERE user_id = ? AND date >= ? AND date < ?";
        return jdbc.queryForObject(sql, BigDecimal.class, userId, startInclusive, endExclusive);
    }

    // COUNT expenses inside a half-open window [start, end), owner-scoped.
    public int countBetween(Long userId, Timestamp startInclusive, Timestamp endExclusive) {
        String sql = "SELECT COUNT(*) FROM expenses "
                   + "WHERE user_id = ? AND date >= ? AND date < ?";
        Integer count = jdbc.queryForObject(sql, Integer.class, userId, startInclusive, endExclusive);
        return count != null ? count : 0;
    }
}