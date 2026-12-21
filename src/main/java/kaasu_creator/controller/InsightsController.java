package kaasu_creator.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import kaasu_creator.model.CategorySpend;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.InsightsService;
import kaasu_creator.util.Csv;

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
    private static final DateTimeFormatter TREND_LABEL =
            DateTimeFormatter.ofPattern("MMM");

    private static final DateTimeFormatter MONTH_LABEL =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final CurrentUserService currentUserService;
    private final InsightsService insightsService;

    public InsightsController(CurrentUserService currentUserService, InsightsService insightsService) {
        this.currentUserService = currentUserService;
        this.insightsService = insightsService;
    }

    @GetMapping("/insights")
    public String showInsights(Authentication authentication,
                               @RequestParam(name = "month", required = false) String monthParam,
                               Model model) {
        Long userId = currentUserService.requireUserId(authentication);

        YearMonth currentMonth = YearMonth.now();
        YearMonth thisMonth = parseMonth(monthParam, currentMonth);
        YearMonth lastMonth = thisMonth.minusMonths(1);
        boolean isCurrentMonth = thisMonth.equals(currentMonth);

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

        // Six-month trend strip: totals for the viewed month and the five
        // before it, oldest first. Bar heights are percentages of the
        // window's biggest month, like the category bars.
        List<TrendPoint> trendMonths = new java.util.ArrayList<>();
        BigDecimal windowMax = BigDecimal.ZERO;
        for (int i = 5; i >= 0; i--) {
            YearMonth m = thisMonth.minusMonths(i);
            BigDecimal total = m.equals(thisMonth) ? thisMonthTotal
                    : (m.equals(lastMonth) ? lastMonthTotal
                    : insightsService.getMonthTotal(userId, m));
            if (total.compareTo(windowMax) > 0) {
                windowMax = total;
            }
            trendMonths.add(new TrendPoint(m.format(TREND_LABEL), m.toString(), total,
                    m.equals(thisMonth)));
        }
        for (TrendPoint point : trendMonths) {
            point.percentOfMax = windowMax.signum() > 0
                    ? point.total.multiply(HUNDRED).divide(windowMax, 0, RoundingMode.HALF_UP).intValue()
                    : 0;
        }
        model.addAttribute("trendMonths", trendMonths);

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

        // Month navigation. "Next" only exists while browsing the past: the
        // current month has no future data to page into.
        model.addAttribute("selectedMonth", thisMonth.toString());
        model.addAttribute("isCurrentMonth", isCurrentMonth);
        model.addAttribute("prevMonth", lastMonth.toString());
        model.addAttribute("prevMonthLabel", lastMonth.format(MONTH_LABEL));
        model.addAttribute("nextMonth", isCurrentMonth ? null : thisMonth.plusMonths(1).toString());
        model.addAttribute("nextMonthLabel", isCurrentMonth ? null : thisMonth.plusMonths(1).format(MONTH_LABEL));
        return "insights";
    }

    /**
     * CSV download of the selected month's category breakdown, matching the
     * budget and timesheet exports: one row per category (largest first) and
     * a closing month-total row, all through {@link Csv} so titles can never
     * break a row or smuggle in a spreadsheet formula.
     */
    @GetMapping("/insights/export")
    public ResponseEntity<String> exportInsights(Authentication authentication,
            @RequestParam(name = "month", required = false) String monthParam) {
        Long userId = currentUserService.requireUserId(authentication);
        YearMonth month = parseMonth(monthParam, YearMonth.now());

        StringBuilder csv = new StringBuilder(Csv.row("Category", "Total"));
        for (CategorySpend spend : insightsService.getCategorySpending(userId, month)) {
            csv.append(Csv.row(spend.getCategory(), spend.getTotal()));
        }
        csv.append(Csv.row("Month total", insightsService.getMonthTotal(userId, month)));

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"insights-" + month + ".csv\"")
                .body(csv.toString());
    }

    /**
     * Parses a ?month=YYYY-MM query value. Anything unparseable falls back to
     * the current month, and future months are clamped to the current one so
     * the page never claims to know about money not yet spent.
     */
    private static YearMonth parseMonth(String raw, YearMonth currentMonth) {
        if (raw == null || raw.isBlank()) {
            return currentMonth;
        }
        try {
            YearMonth parsed = YearMonth.parse(raw.trim());
            return parsed.isAfter(currentMonth) ? currentMonth : parsed;
        } catch (DateTimeParseException e) {
            return currentMonth;
        }
    }

    /** One month of the trend strip; fields read by Thymeleaf via getters. */
    public static final class TrendPoint {
        private final String label;
        private final String month;
        private final BigDecimal total;
        private final boolean current;
        private int percentOfMax;

        TrendPoint(String label, String month, BigDecimal total, boolean current) {
            this.label = label;
            this.month = month;
            this.total = total;
            this.current = current;
        }

        public String getLabel() { return label; }
        public String getMonth() { return month; }
        public BigDecimal getTotal() { return total; }
        public boolean isCurrent() { return current; }
        public int getPercentOfMax() { return percentOfMax; }
    }
}
