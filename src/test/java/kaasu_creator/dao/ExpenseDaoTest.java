package kaasu_creator.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import kaasu_creator.model.CategorySpend;
import kaasu_creator.model.Expense;

/**
 * Data-layer tests for ExpenseDao against an in-memory H2 database loaded
 * with the production schema.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ExpenseDao.class)
@Sql(scripts = "classpath:schema.sql")
class ExpenseDaoTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ExpenseDao expenseDao;

    private Long userId;

    @BeforeEach
    void insertUser() {
        jdbc.update("INSERT INTO users (full_name, email, password) VALUES (?, ?, ?)",
                "Tester", "tester@example.com", "hash");
        userId = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class,
                "tester@example.com");
    }

    @Test
    void saveAndFindByUserId() {
        expenseDao.save(new Expense(null, userId, "Coffee", "Food", new BigDecimal("4.50"), null));

        List<Expense> expenses = expenseDao.findByUserId(userId);
        assertThat(expenses).hasSize(1);
        assertThat(expenses.get(0).getTitle()).isEqualTo("Coffee");
        assertThat(expenses.get(0).getAmount()).isEqualByComparingTo("4.50");
    }

    @Test
    void sumByUserId_addsAmounts() {
        expenseDao.save(new Expense(null, userId, "A", "Food", new BigDecimal("4.50"), null));
        expenseDao.save(new Expense(null, userId, "B", "Rent", new BigDecimal("900.00"), null));

        assertThat(expenseDao.sumByUserId(userId)).isEqualByComparingTo("904.50");
    }

    @Test
    void sumByUserId_isZeroWhenNoExpenses() {
        assertThat(expenseDao.sumByUserId(userId)).isEqualByComparingTo("0");
    }

    @Test
    void sumByCategoryBetween_groupsAndSortsWithinWindow_andScopesToOwner() {
        Long otherUserId = insertOtherUser();

        // Inside November 2026
        insertExpenseOn(userId, "Lunch", "Food", "10.00", "2026-11-15 12:00:00");
        insertExpenseOn(userId, "Dinner", "Food", "20.00", "2026-11-20 19:30:00");
        insertExpenseOn(userId, "Bus pass", "Transport", "5.00", "2026-11-01 00:00:00"); // first instant, inclusive
        // Outside the window
        insertExpenseOn(userId, "October rent", "Bills", "900.00", "2026-10-31 23:59:59"); // just before
        insertExpenseOn(userId, "December movie", "Entertainment", "15.00", "2026-12-01 00:00:00"); // end is exclusive
        // Same month, different owner: must not leak in
        insertExpenseOn(otherUserId, "Their sushi", "Food", "500.00", "2026-11-10 12:00:00");

        List<CategorySpend> spends = expenseDao.sumByCategoryBetween(userId,
                Timestamp.valueOf("2026-11-01 00:00:00"), Timestamp.valueOf("2026-12-01 00:00:00"));

        assertThat(spends).extracting(CategorySpend::getCategory)
                .containsExactly("Food", "Transport"); // largest first, boundary rows excluded
        assertThat(spends.get(0).getTotal()).isEqualByComparingTo("30.00"); // not 530: other user's row excluded
        assertThat(spends.get(1).getTotal()).isEqualByComparingTo("5.00");
    }

    @Test
    void sumBetween_respectsMonthBoundariesAndOwner() {
        Long otherUserId = insertOtherUser();

        insertExpenseOn(userId, "Groceries", "Food", "40.00", "2026-11-05 09:00:00");
        insertExpenseOn(userId, "Snacks", "Food", "2.50", "2026-11-30 23:59:59"); // last second, still inside
        insertExpenseOn(userId, "Old bill", "Bills", "70.00", "2026-10-15 10:00:00");
        insertExpenseOn(otherUserId, "Their bill", "Bills", "99.00", "2026-11-15 10:00:00");

        assertThat(expenseDao.sumBetween(userId,
                Timestamp.valueOf("2026-11-01 00:00:00"), Timestamp.valueOf("2026-12-01 00:00:00")))
                .isEqualByComparingTo("42.50");
    }

    @Test
    void sumBetween_isZeroWhenWindowIsEmpty() {
        insertExpenseOn(userId, "Old bill", "Bills", "70.00", "2026-10-15 10:00:00");

        assertThat(expenseDao.sumBetween(userId,
                Timestamp.valueOf("2026-11-01 00:00:00"), Timestamp.valueOf("2026-12-01 00:00:00")))
                .isEqualByComparingTo("0");
    }

    @Test
    void countBetween_countsOnlyOwnedRowsInsideWindow() {
        Long otherUserId = insertOtherUser();

        insertExpenseOn(userId, "A", "Food", "1.00", "2026-11-02 08:00:00");
        insertExpenseOn(userId, "B", "Food", "2.00", "2026-11-28 18:00:00");
        insertExpenseOn(userId, "C", "Bills", "3.00", "2026-12-01 00:00:00"); // excluded: end boundary
        insertExpenseOn(otherUserId, "Theirs", "Food", "4.00", "2026-11-10 10:00:00"); // excluded: other owner

        assertThat(expenseDao.countBetween(userId,
                Timestamp.valueOf("2026-11-01 00:00:00"), Timestamp.valueOf("2026-12-01 00:00:00")))
                .isEqualTo(2);
    }

    private Long insertOtherUser() {
        jdbc.update("INSERT INTO users (full_name, email, password) VALUES (?, ?, ?)",
                "Someone Else", "other@example.com", "hash");
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class,
                "other@example.com");
    }

    // Insert with an explicit date so the month-window queries can be pinned,
    // rather than relying on the column's CURRENT_TIMESTAMP default.
    private void insertExpenseOn(Long ownerId, String title, String category, String amount, String timestamp) {
        jdbc.update("INSERT INTO expenses (user_id, title, category, amount, date) VALUES (?, ?, ?, ?, ?)",
                ownerId, title, category, new BigDecimal(amount), Timestamp.valueOf(timestamp));
    }

    @Test
    void deleteByIdAndUserId_onlyDeletesOwnedRow() {
        expenseDao.save(new Expense(null, userId, "A", "Food", new BigDecimal("4.50"), null));
        Long expenseId = expenseDao.findByUserId(userId).get(0).getId();

        // Wrong user cannot delete
        assertThat(expenseDao.deleteByIdAndUserId(expenseId, userId + 999)).isZero();
        assertThat(expenseDao.findByUserId(userId)).hasSize(1);

        // Owner can delete
        assertThat(expenseDao.deleteByIdAndUserId(expenseId, userId)).isEqualTo(1);
        assertThat(expenseDao.findByUserId(userId)).isEmpty();
    }

    @Test
    void findByUserIdBetween_returnsTheWindowNewestFirstAndScopesToOwner() {
        Long otherUserId = insertOtherUser();

        insertExpenseOn(userId, "Groceries", "Food", "40.00", "2026-11-05 09:00:00");
        insertExpenseOn(userId, "Snacks", "Food", "2.50", "2026-11-30 23:59:59"); // last second, inside
        insertExpenseOn(userId, "October rent", "Bills", "900.00", "2026-10-31 23:59:59"); // just before
        insertExpenseOn(userId, "December movie", "Entertainment", "15.00", "2026-12-01 00:00:00"); // end exclusive
        insertExpenseOn(otherUserId, "Their sushi", "Food", "500.00", "2026-11-10 12:00:00");

        var expenses = expenseDao.findByUserIdBetween(userId,
                Timestamp.valueOf("2026-11-01 00:00:00"), Timestamp.valueOf("2026-12-01 00:00:00"));

        assertThat(expenses).extracting("title")
                .containsExactly("Snacks", "Groceries"); // newest first, boundary rows out
    }

    @Test
    void updateByIdAndUserId_changesOnlyTheOwnersRow() {
        insertExpenseOn(userId, "Coffee", "Food", "4.50", "2026-11-05 09:00:00");
        Long id = expenseDao.findByUserId(userId).get(0).getId();

        int updated = expenseDao.updateByIdAndUserId(id, userId, "Latte", "Food",
                new BigDecimal("5.25"));

        assertThat(updated).isEqualTo(1);
        var row = expenseDao.findByIdAndUserId(id, userId);
        assertThat(row.getTitle()).isEqualTo("Latte");
        assertThat(row.getAmount()).isEqualByComparingTo("5.25");
    }

    @Test
    void updateByIdAndUserId_ignoresAnotherUsersRow() {
        Long otherUserId = insertOtherUser();
        insertExpenseOn(userId, "Coffee", "Food", "4.50", "2026-11-05 09:00:00");
        Long id = expenseDao.findByUserId(userId).get(0).getId();

        int updated = expenseDao.updateByIdAndUserId(id, otherUserId, "Hijacked", "Other",
                new BigDecimal("0.01"));

        assertThat(updated).isZero();
        assertThat(expenseDao.findByIdAndUserId(id, userId).getTitle()).isEqualTo("Coffee");
    }

    @Test
    void findByIdAndUserId_isNullForAForeignRow() {
        Long otherUserId = insertOtherUser();
        insertExpenseOn(userId, "Coffee", "Food", "4.50", "2026-11-05 09:00:00");
        Long id = expenseDao.findByUserId(userId).get(0).getId();

        assertThat(expenseDao.findByIdAndUserId(id, otherUserId)).isNull();
    }
}
