package kaasu_creator.dao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import kaasu_creator.model.Income;

@Repository
public class IncomeDao {

    private static final Logger log = LoggerFactory.getLogger(IncomeDao.class);

    private static final String EXTRA_INCOME_TYPE = "EXTRA";

    private final JdbcTemplate jdbc;

    public IncomeDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // RowMapper converts a database row into an Income object
    @SuppressWarnings("null")
    private final RowMapper<Income> incomeRowMapper = (rs, rowNum) -> new Income(
        rs.getLong("id"),
        rs.getLong("user_id"),
        rs.getString("income_type"),
        rs.getString("source"),
        rs.getBigDecimal("amount"),
        rs.getDate("income_date"),
        rs.getString("notes")
    );

    // INSERT a new income
    public void save(Income income) {
        String sql = "INSERT INTO incomes (user_id, income_type, source, amount, income_date, notes) VALUES (?, ?, ?, ?, ?, ?)";
        String incomeType = (income.getIncomeType() == null || income.getIncomeType().isBlank())
                ? EXTRA_INCOME_TYPE
                : income.getIncomeType().trim();

        jdbc.update(sql,
            income.getUserId(),
            incomeType,
            income.getSource(),
            income.getAmount(),
            income.getIncomeDate(),
            income.getNotes()
        );
    }

    // FIND all incomes for a specific user, ordered by income_date (newest first)
    @SuppressWarnings("null")
    public List<Income> findByUserId(Long userId) {
        String sql = "SELECT id, user_id, income_type, source, amount, income_date, notes "
                   + "FROM incomes WHERE user_id = ? ORDER BY income_date DESC";
        try {
            return jdbc.query(sql, incomeRowMapper, userId);
        } catch (Exception e) {
            log.error("Failed to load incomes for user {}", userId, e);
            return new ArrayList<>();
        }
    }

    // SUM all incomes for a specific user
    public BigDecimal sumByUserId(Long userId) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM incomes WHERE user_id = ?";
        try {
            return jdbc.queryForObject(sql, BigDecimal.class, userId);
        } catch (Exception e) {
            log.error("Failed to sum incomes for user {}", userId, e);
            return BigDecimal.ZERO;
        }
    }

    // FIND extra incomes for a specific user
    @SuppressWarnings("null")
    public List<Income> findExtraByUserId(Long userId) {
        String sql = "SELECT id, user_id, income_type, source, amount, income_date, notes "
                   + "FROM incomes WHERE user_id = ? AND income_type = ? ORDER BY income_date DESC";
        try {
            return jdbc.query(sql, incomeRowMapper, userId, EXTRA_INCOME_TYPE);
        } catch (Exception e) {
            log.error("Failed to load extra incomes for user {}", userId, e);
            return new ArrayList<>();
        }
    }

    // SUM extra incomes for a specific user
    public BigDecimal sumExtraByUserId(Long userId) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM incomes WHERE user_id = ? AND income_type = ?";
        try {
            return jdbc.queryForObject(sql, BigDecimal.class, userId, EXTRA_INCOME_TYPE);
        } catch (Exception e) {
            log.error("Failed to sum extra incomes for user {}", userId, e);
            return BigDecimal.ZERO;
        }
    }

    // FIND one extra-income entry, scoped to its owner. Returns null when it
    // does not exist or belongs to someone else, without saying which.
    public Income findByIdAndUserId(Long id, Long userId) {
        String sql = "SELECT id, user_id, income_type, source, amount, income_date, notes "
                   + "FROM incomes WHERE id = ? AND user_id = ?";
        List<Income> rows = jdbc.query(sql, incomeRowMapper, id, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // UPDATE an entry's editable fields, scoped to its owner. Returns the
    // number of rows affected (0 when missing or not theirs).
    public int updateByIdAndUserId(Long id, Long userId, String source,
                                   java.math.BigDecimal amount, String notes) {
        String sql = "UPDATE incomes SET source = ?, amount = ?, notes = ? "
                   + "WHERE id = ? AND user_id = ?";
        return jdbc.update(sql, source, amount, notes, id, userId);
    }

    // DELETE an income entry, scoped to its owner so a user cannot delete
    // another user's entry by guessing its id. Returns rows affected.
    public int deleteByIdAndUserId(Long id, Long userId) {
        String sql = "DELETE FROM incomes WHERE id = ? AND user_id = ?";
        return jdbc.update(sql, id, userId);
    }
}