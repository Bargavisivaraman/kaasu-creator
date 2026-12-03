package kaasu_creator.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;

import kaasu_creator.dao.ExpenseDao;
import kaasu_creator.model.CategorySpend;

/**
 * InsightsService answers "where did my money go this month?" questions.
 *
 * Each query is scoped to one calendar month as a half-open window
 * [first day 00:00, first day of next month 00:00), so a timestamp on the
 * last second of the month counts and midnight of the next month does not.
 */
@Service
public class InsightsService {

    private final ExpenseDao expenseDao;

    public InsightsService(ExpenseDao expenseDao) {
        this.expenseDao = expenseDao;
    }

    /**
     * Total spent per category in the given month, largest first.
     */
    public List<CategorySpend> getCategorySpending(Long userId, YearMonth month) {
        return expenseDao.sumByCategoryBetween(userId, startOf(month), startOf(month.plusMonths(1)));
    }

    /**
     * Total spent in the given month (0 when there are no expenses).
     */
    public BigDecimal getMonthTotal(Long userId, YearMonth month) {
        return expenseDao.sumBetween(userId, startOf(month), startOf(month.plusMonths(1)));
    }

    /**
     * How many expenses were logged in the given month.
     */
    public int getExpenseCount(Long userId, YearMonth month) {
        return expenseDao.countBetween(userId, startOf(month), startOf(month.plusMonths(1)));
    }

    private static Timestamp startOf(YearMonth month) {
        return Timestamp.valueOf(month.atDay(1).atStartOfDay());
    }
}
