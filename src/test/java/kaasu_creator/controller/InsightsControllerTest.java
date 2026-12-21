package kaasu_creator.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import kaasu_creator.model.CategorySpend;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.InsightsService;

@WebMvcTest(InsightsController.class)
@AutoConfigureMockMvc(addFilters = false)
class InsightsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private CurrentUserService currentUserService;
    @MockBean private InsightsService insightsService;

    @Test
    void showInsights_populatesCategoryBarsTrendAndTopCategory() throws Exception {
        YearMonth thisMonth = YearMonth.now();
        YearMonth lastMonth = thisMonth.minusMonths(1);

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(5L, thisMonth)).thenReturn(List.of(
                new CategorySpend("Food", new BigDecimal("123.45")),
                new CategorySpend("Transport", new BigDecimal("41.15"))));
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getMonthTotal(5L, thisMonth)).thenReturn(new BigDecimal("164.60"));
        when(insightsService.getMonthTotal(5L, lastMonth)).thenReturn(new BigDecimal("100.00"));
        when(insightsService.getExpenseCount(eq(5L), eq(thisMonth))).thenReturn(7);

        MvcResult result = mockMvc.perform(get("/insights"))
                .andExpect(status().isOk())
                .andExpect(view().name("insights"))
                .andExpect(model().attribute("thisMonthTotal", new BigDecimal("164.60")))
                .andExpect(model().attribute("lastMonthTotal", new BigDecimal("100.00")))
                .andExpect(model().attribute("expenseCount", 7))
                .andExpect(model().attribute("hasExpenses", true))
                // (164.60 - 100.00) / 100.00 = +64.6% month over month
                .andExpect(model().attribute("changePercent", new BigDecimal("64.6")))
                .andExpect(model().attribute("trend", "up"))
                .andReturn();

        // Bars are sized against the largest category; top category is first.
        @SuppressWarnings("unchecked")
        List<CategorySpend> spends =
                (List<CategorySpend>) result.getModelAndView().getModel().get("categorySpends");
        assertThat(spends).hasSize(2);
        assertThat(spends.get(0).getPercentOfMax()).isEqualTo(100);
        assertThat(spends.get(1).getPercentOfMax()).isEqualTo(33); // 41.15 / 123.45

        CategorySpend top = (CategorySpend) result.getModelAndView().getModel().get("topCategory");
        assertThat(top.getCategory()).isEqualTo("Food");
        assertThat(top.getTotal()).isEqualByComparingTo("123.45");
    }

    @Test
    void showInsights_guardsDivideByZeroWhenLastMonthWasZero() throws Exception {
        YearMonth thisMonth = YearMonth.now();

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(5L, thisMonth)).thenReturn(List.of(
                new CategorySpend("Food", new BigDecimal("50.00"))));
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getMonthTotal(5L, thisMonth)).thenReturn(new BigDecimal("50.00"));
        when(insightsService.getMonthTotal(5L, thisMonth.minusMonths(1))).thenReturn(BigDecimal.ZERO);
        when(insightsService.getExpenseCount(eq(5L), eq(thisMonth))).thenReturn(1);

        mockMvc.perform(get("/insights"))
                .andExpect(status().isOk())
                // No percentage when last month was $0: nothing to divide by.
                .andExpect(model().attribute("changePercent", Matchers.nullValue()))
                .andExpect(model().attribute("trend", "up"))
                .andExpect(content().string(Matchers.containsString("Nothing spent in")));
    }

    @Test
    void showInsights_monthParamSelectsAPastMonth() throws Exception {
        YearMonth october = YearMonth.of(2026, 10);
        YearMonth september = YearMonth.of(2026, 9);

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(5L, october)).thenReturn(List.of(
                new CategorySpend("Bills", new BigDecimal("80.00"))));
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getMonthTotal(5L, october)).thenReturn(new BigDecimal("80.00"));
        when(insightsService.getMonthTotal(5L, september)).thenReturn(new BigDecimal("40.00"));
        when(insightsService.getExpenseCount(5L, october)).thenReturn(2);

        mockMvc.perform(get("/insights").param("month", "2026-10"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedMonth", "2026-10"))
                .andExpect(model().attribute("monthLabel", "October 2026"))
                .andExpect(model().attribute("isCurrentMonth", false))
                // The month-over-month comparison is relative to the month
                // being viewed, not to the real calendar's last month.
                .andExpect(model().attribute("lastMonthTotal", new BigDecimal("40.00")))
                .andExpect(model().attribute("changePercent", new BigDecimal("100.0")))
                .andExpect(model().attribute("prevMonth", "2026-09"))
                .andExpect(model().attribute("nextMonth", "2026-11"))
                .andExpect(content().string(Matchers.containsString("Jump to current month")));
    }

    @Test
    void showInsights_clampsFutureMonthsToTheCurrentOne() throws Exception {
        YearMonth thisMonth = YearMonth.now();
        String future = thisMonth.plusMonths(3).toString();

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(eq(5L), any())).thenReturn(List.of());
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getExpenseCount(eq(5L), any())).thenReturn(0);

        mockMvc.perform(get("/insights").param("month", future))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedMonth", thisMonth.toString()))
                .andExpect(model().attribute("isCurrentMonth", true))
                // The newest month has nothing to page forward into.
                .andExpect(model().attribute("nextMonth", Matchers.nullValue()));
    }

    @Test
    void showInsights_fallsBackToTheCurrentMonthOnGarbageInput() throws Exception {
        YearMonth thisMonth = YearMonth.now();

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(eq(5L), any())).thenReturn(List.of());
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getExpenseCount(eq(5L), any())).thenReturn(0);

        mockMvc.perform(get("/insights").param("month", "not-a-month"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedMonth", thisMonth.toString()))
                .andExpect(model().attribute("isCurrentMonth", true));
    }

    @Test
    void exportInsights_streamsTheCategoryBreakdownForTheSelectedMonth() throws Exception {
        YearMonth october = YearMonth.of(2026, 10);

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(5L, october)).thenReturn(List.of(
                new CategorySpend("Food", new BigDecimal("123.45")),
                new CategorySpend("Bills", new BigDecimal("80.00"))));
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getMonthTotal(5L, october)).thenReturn(new BigDecimal("203.45"));

        mockMvc.perform(get("/insights/export").param("month", "2026-10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"insights-2026-10.csv\""))
                .andExpect(content().string(
                        "\"Category\",\"Total\"\r\n"
                        + "\"Food\",\"123.45\"\r\n"
                        + "\"Bills\",\"80.00\"\r\n"
                        + "\"Month total\",\"203.45\"\r\n"));
    }

    @Test
    void exportInsights_fallsBackToTheCurrentMonthOnGarbageInput() throws Exception {
        YearMonth thisMonth = YearMonth.now();

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(eq(5L), any())).thenReturn(List.of());
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);

        mockMvc.perform(get("/insights/export").param("month", "<script>"))
                .andExpect(status().isOk())
                // The crafted value never reaches the filename: it is parsed
                // into a YearMonth or replaced by the current month.
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"insights-" + thisMonth + ".csv\""));

        verify(insightsService).getCategorySpending(5L, thisMonth);
    }

    @Test
    void showInsights_rendersEmptyStateWhenNoExpensesThisMonth() throws Exception {
        YearMonth thisMonth = YearMonth.now();

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(5L, thisMonth)).thenReturn(List.of());
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getExpenseCount(eq(5L), eq(thisMonth))).thenReturn(0);

        mockMvc.perform(get("/insights"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("hasExpenses", false))
                .andExpect(model().attribute("topCategory", Matchers.nullValue()))
                .andExpect(model().attribute("changePercent", Matchers.nullValue()))
                .andExpect(model().attribute("trend", "flat"))
                .andExpect(content().string(Matchers.containsString("No expenses this month yet")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void trendStrip_coversSixMonthsOldestFirstWithPercentagesOfTheWindowMax() throws Exception {
        YearMonth viewed = YearMonth.parse("2026-10");

        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(eq(5L), any())).thenReturn(List.of());
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getMonthTotal(5L, viewed)).thenReturn(new BigDecimal("50.00"));
        when(insightsService.getMonthTotal(5L, YearMonth.parse("2026-07")))
                .thenReturn(new BigDecimal("200.00"));
        when(insightsService.getExpenseCount(eq(5L), any())).thenReturn(1);

        MvcResult result = mockMvc.perform(get("/insights").param("month", "2026-10"))
                .andExpect(status().isOk())
                .andReturn();

        var trendMonths = (List<kaasu_creator.controller.InsightsController.TrendPoint>)
                result.getModelAndView().getModel().get("trendMonths");

        org.assertj.core.api.Assertions.assertThat(trendMonths).hasSize(6);
        org.assertj.core.api.Assertions.assertThat(trendMonths.get(0).getMonth())
                .isEqualTo("2026-05");
        org.assertj.core.api.Assertions.assertThat(trendMonths.get(5).getMonth())
                .isEqualTo("2026-10");
        org.assertj.core.api.Assertions.assertThat(trendMonths.get(5).isCurrent()).isTrue();
        org.assertj.core.api.Assertions.assertThat(trendMonths.get(4).isCurrent()).isFalse();
        // 2026-07 is the window max (100%); the viewed month is a quarter of it.
        org.assertj.core.api.Assertions.assertThat(trendMonths.get(2).getPercentOfMax())
                .isEqualTo(100);
        org.assertj.core.api.Assertions.assertThat(trendMonths.get(5).getPercentOfMax())
                .isEqualTo(25);
        org.assertj.core.api.Assertions.assertThat(trendMonths.get(0).getPercentOfMax())
                .isZero();
    }

    @Test
    @SuppressWarnings("unchecked")
    void trendStrip_handlesAnAllZeroWindowWithoutDividing() throws Exception {
        when(currentUserService.requireUserId(any())).thenReturn(5L);
        when(insightsService.getCategorySpending(eq(5L), any())).thenReturn(List.of());
        when(insightsService.getMonthTotal(eq(5L), any())).thenReturn(BigDecimal.ZERO);
        when(insightsService.getExpenseCount(eq(5L), any())).thenReturn(0);

        MvcResult result = mockMvc.perform(get("/insights"))
                .andExpect(status().isOk())
                .andReturn();

        var trendMonths = (List<kaasu_creator.controller.InsightsController.TrendPoint>)
                result.getModelAndView().getModel().get("trendMonths");

        org.assertj.core.api.Assertions.assertThat(trendMonths).hasSize(6);
        org.assertj.core.api.Assertions.assertThat(trendMonths)
                .allSatisfy(point -> org.assertj.core.api.Assertions
                        .assertThat(point.getPercentOfMax()).isZero());
    }
}
