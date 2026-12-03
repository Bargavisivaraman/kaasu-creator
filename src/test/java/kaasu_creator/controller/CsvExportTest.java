package kaasu_creator.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.model.Expense;
import kaasu_creator.service.BudgetService;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.util.Csv;

/**
 * Covers the expense CSV export and the Csv escaping helper: fields with
 * commas and quotes must never break a row, and the response must download
 * as a CSV attachment scoped to the signed-in user.
 */
@WebMvcTest(BudgetController.class)
@AutoConfigureMockMvc(addFilters = false)
class CsvExportTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private BudgetService budgetService;
    @MockBean private CurrentUserService currentUserService;

    @Test
    void csvEscaping_quotesEveryFieldAndDoublesQuotes() {
        assertThat(Csv.escape("plain")).isEqualTo("\"plain\"");
        assertThat(Csv.escape("a \"quoted\" word")).isEqualTo("\"a \"\"quoted\"\" word\"");
        assertThat(Csv.escape(null)).isEqualTo("\"\"");
        assertThat(Csv.row("a,b", "c")).isEqualTo("\"a,b\",\"c\"\r\n");
    }

    @Test
    void csvEscaping_neutralizesFormulaPrefixes() {
        // Spreadsheet formula injection: =, +, @ (and tab/CR) starts a
        // formula in Excel/Sheets even inside a quoted CSV field.
        assertThat(Csv.escape("=HYPERLINK(\"http://evil\")"))
                .isEqualTo("\"'=HYPERLINK(\"\"http://evil\"\")\"");
        assertThat(Csv.escape("+SUM(A1:A9)")).isEqualTo("\"'+SUM(A1:A9)\"");
        assertThat(Csv.escape("@cmd")).isEqualTo("\"'@cmd\"");
        assertThat(Csv.escape("-2+3")).isEqualTo("\"'-2+3\"");
        // Plain numbers (amounts) must stay untouched.
        assertThat(Csv.escape("-5.00")).isEqualTo("\"-5.00\"");
        assertThat(Csv.escape(new BigDecimal("4.50"))).isEqualTo("\"4.50\"");
    }

    @Test
    void exportsTheUsersExpensesAsAnAttachment() throws Exception {
        when(currentUserService.requireUserId(any())).thenReturn(1L);
        when(budgetService.getExpensesByUser(1L)).thenReturn(List.of(
                new Expense(1L, 1L, "Coffee, oat milk", "Food",
                        new BigDecimal("4.50"), Timestamp.valueOf("2026-11-09 10:00:00"))));

        mockMvc.perform(get("/budget/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"expenses.csv\""))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "\"Title\",\"Category\",\"Amount\",\"Date\"")))
                // The comma inside the title stays inside its quoted field
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "\"Coffee, oat milk\",\"Food\",\"4.50\"")));
    }
}
