package kaasu_creator.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import kaasu_creator.model.CategorySpend;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.InsightsService;

/**
 * InsightsController - the spending-insights page.
 *
 * Shows where this month's money went by category, compares this month's
 * total against last month's, and calls out the top category. All the
 * number-crunching lives in the DAO/service; this controller only shapes
 * the results for the template (bar widths, trend direction).
 */
@Controller
public class InsightsController {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final DateTimeFormatter MONTH_LABEL =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final CurrentUserService currentUserService;
    private final InsightsService insightsService;

    public InsightsController(CurrentUserService currentUserService, InsightsService insightsService) {
        this.currentUserService = currentUserService;
        this.insightsService = insightsService;
    }

    @GetMapping("/insights")
    public String showInsights(Authentication authentication, Model model) {
        Long userId = currentUserService.requireUserId(authentication);

        YearMonth thisMonth = YearMonth.now();
        YearMonth lastMonth = thisMonth.minusMonths(1);

        List<CategorySpend> categorySpends = insightsService.getCategorySpending(userId, thisMonth);
        BigDecimal thisMonthTotal = insightsService.getMonthTotal(userId, thisMonth);
        BigDecimal lastMonthTotal = insightsService.getMonthTotal(userId, lastMonth);
        int expenseCount = insightsService.getExpenseCount(userId, thisMonth);

        // Bar widths: each category as a percentage of the biggest one. The
        // list arrives sorted largest-first, so the first entry is the max.
        if (!categorySpends.isEmpty()) {
            BigDecimal max = categorySpends.get(0).getTotal();
            for (CategorySpend spend : categorySpends) {
                int percent = max.signum() > 0
                        ? spend.getTotal().multiply(HUNDRED).divide(max, 0, RoundingMode.HALF_UP).intValue()
                        : 0;
                spend.setPercentOfMax(percent);
            }
        }

        // Month-over-month change. When last month was 0 there is no
        // meaningful percentage (divide-by-zero), so changePercent stays null
        // and the template falls back to a plain "nothing last month" note.
        BigDecimal changePercent = null;
        String trend = "flat";
        if (lastMonthTotal.signum() > 0) {
            changePercent = thisMonthTotal.subtract(lastMonthTotal)
                    .multiply(HUNDRED)
                    .divide(lastMonthTotal, 1, RoundingMode.HALF_UP);
            if (changePercent.signum() > 0) {
                trend = "up";
            } else if (changePercent.signum() < 0) {
                trend = "down";
            }
        } else if (thisMonthTotal.signum() > 0) {
            trend = "up";
        }

        model.addAttribute("monthLabel", thisMonth.format(MONTH_LABEL));
        model.addAttribute("categorySpends", categorySpends);
        model.addAttribute("thisMonthTotal", thisMonthTotal);
        model.addAttribute("lastMonthTotal", lastMonthTotal);
        model.addAttribute("expenseCount", expenseCount);
        model.addAttribute("hasExpenses", expenseCount > 0);
        model.addAttribute("topCategory", categorySpends.isEmpty() ? null : categorySpends.get(0));
        model.addAttribute("changePercent", changePercent);
        model.addAttribute("changeAbs", changePercent == null ? null : changePercent.abs());
        model.addAttribute("trend", trend);
        return "insights";
    }
}
