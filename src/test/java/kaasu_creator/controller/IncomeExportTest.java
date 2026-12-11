package kaasu_creator.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.Income;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.IncomeService;
import kaasu_creator.service.JobService;
import kaasu_creator.service.TimesheetService;

/**
 * Covers the extra-income CSV export: owner-scoped rows, the attachment
 * header, and formula-prefix neutralization of a hostile source name.
 */
@WebMvcTest(IncomeController.class)
@AutoConfigureMockMvc(addFilters = false)
class IncomeExportTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private JobService jobService;
    @MockBean private IncomeService incomeService;
    @MockBean private TimesheetService timesheetService;
    @MockBean private UserDao userDao;
    @MockBean private CurrentUserService currentUserService;

    @Test
    void exportsTheUsersExtraIncomeAsAnAttachment() throws Exception {
        when(currentUserService.requireUserId(any())).thenReturn(1L);
        when(incomeService.getExtraIncomesByUser(1L)).thenReturn(List.of(
                new Income(1L, 1L, "EXTRA", "Sold textbooks", new BigDecimal("80.00"),
                        Date.valueOf("2026-12-01"), "paid in cash"),
                new Income(2L, 1L, "EXTRA", "=HYPERLINK(\"http://evil\")",
                        new BigDecimal("5.00"), Date.valueOf("2026-12-02"), null)));

        mockMvc.perform(get("/income/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"extra-income.csv\""))
                .andExpect(content().string(
                        "\"Source\",\"Amount\",\"Date\",\"Notes\"\r\n"
                        + "\"Sold textbooks\",\"80.00\",\"2026-12-01\",\"paid in cash\"\r\n"
                        // The formula prefix is neutralized with a leading
                        // apostrophe so it renders as text in Excel/Sheets;
                        // a null note becomes an empty quoted cell.
                        + "\"'=HYPERLINK(\"\"http://evil\"\")\",\"5.00\",\"2026-12-02\",\"\"\r\n"));
    }

    @Test
    void exportsAnEmptyListAsJustTheHeaderRow() throws Exception {
        when(currentUserService.requireUserId(any())).thenReturn(1L);
        when(incomeService.getExtraIncomesByUser(1L)).thenReturn(List.of());

        mockMvc.perform(get("/income/export"))
                .andExpect(status().isOk())
                .andExpect(content().string("\"Source\",\"Amount\",\"Date\",\"Notes\"\r\n"));
    }
}
