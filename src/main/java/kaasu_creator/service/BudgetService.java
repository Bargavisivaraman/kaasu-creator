package kaasu_creator.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;

import kaasu_creator.dao.ExpenseDao;
import kaasu_creator.model.Expense;

/**
 * BudgetService handles expense tracking for users.
 *
 * Key concept: BigDecimal for money
 * We use BigDecimal instead of double for money calculations.
 * Why? Because double can have rounding errors (e.g., 0.1 + 0.2 = 0.30000000000000004)
 * BigDecimal gives us precise decimal arithmetic for financial calculations.
 */
@Service
public class BudgetService {

    private final ExpenseDao expenseDao;

    public BudgetService(ExpenseDao expenseDao) {
        this.expenseDao = expenseDao;
    }

    /**
     * Add a new expense for a user.
     */
    public void addExpense(Long userId, String title, String category, BigDecimal amount) {
        Expense expense = new Expense(null, userId, title, category, amount, null);
        expenseDao.save(expense);
    }

    /**
     * Get all expenses for a user.
     */
    public List<Expense> getExpensesByUser(Long userId) {
        return expenseDao.findByUserId(userId);
    }

    /**
     * Calculate total expenses for a user.
     */
    public BigDecimal getTotalExpenses(Long userId) {
        return expenseDao.sumByUserId(userId);
    }

    /**
     * Get one calendar month's expenses for a user, newest first. The month
     * is a half-open window [first day 00:00, first day of next month 00:00).
     */
    public List<Expense> getExpensesForMonth(Long userId, YearMonth month) {
        return expenseDao.findByUserIdBetween(userId, startOf(month), startOf(month.plusMonths(1)));
    }

    /**
     * Total spent in one calendar month (0 when there are no expenses).
     */
    public BigDecimal getTotalForMonth(Long userId, YearMonth month) {
        return expenseDao.sumBetween(userId, startOf(month), startOf(month.plusMonths(1)));
    }

    private static Timestamp startOf(YearMonth month) {
        return Timestamp.valueOf(month.atDay(1).atStartOfDay());
    }

    /**
     * Load one expense the given user owns, or null.
     */
    public Expense getExpense(Long expenseId, Long userId) {
        return expenseDao.findByIdAndUserId(expenseId, userId);
    }

    /**
     * Update an expense the given user owns. Returns rows affected (0 when
     * the expense does not exist or belongs to another user).
     */
    public int updateExpense(Long expenseId, Long userId, String title, String category,
                             BigDecimal amount) {
        return expenseDao.updateByIdAndUserId(expenseId, userId, title, category, amount);
    }

    /**
     * Delete an expense owned by the given user. Returns the number of rows
     * deleted (0 if the expense does not exist or belongs to another user).
     */
    public int deleteExpense(Long expenseId, Long userId) {
        return expenseDao.deleteByIdAndUserId(expenseId, userId);
    }
}