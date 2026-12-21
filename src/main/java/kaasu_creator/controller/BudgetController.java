package kaasu_creator.controller;

import java.math.BigDecimal;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import kaasu_creator.model.Expense;
import kaasu_creator.service.BudgetService;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.util.Csv;

/**
 * BudgetController - handles expense tracking.
 *
 * Key concept: Getting the logged-in user's ID
 * We look up the user by their email (from Authentication) to get their user ID.
 * This ID is then used to scope all expense operations to the correct user.
 */
@Controller
public class BudgetController {

    // The categories the add-expense form offers. The form's <select> only
    // enforces this in the browser; a crafted POST can send anything, which
    // would then pollute the insights grouping and render as an arbitrary
    // string in the expense table.
    private static final Set<String> CATEGORIES =
            Set.of("Food", "Transport", "Entertainment", "Shopping", "Bills", "Health", "Other");

    private final BudgetService budgetService;
    private final CurrentUserService currentUserService;

    public BudgetController(BudgetService budgetService, CurrentUserService currentUserService) {
        this.budgetService = budgetService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/budget")
    public String showBudgetPage(Authentication authentication,
                                 @RequestParam(name = "month", required = false) String monthParam,
                                 @RequestParam(name = "edit", required = false) Long editId,
                                 Model model) {
        Long userId = currentUserService.requireUserId(authentication);

        // ?edit=<id> pre-fills the edit card with an expense the user owns;
        // an unknown or foreign id simply shows no card.
        model.addAttribute("editingExpense",
                editId == null ? null : budgetService.getExpense(editId, userId));

        // ?month=YYYY-MM narrows the table (and the analysis card computed
        // from it) to one calendar month; absent or unparseable means the
        // all-time view the page always had.
        java.time.YearMonth month = null;
        if (monthParam != null && !monthParam.isBlank()) {
            try {
                month = java.time.YearMonth.parse(monthParam.trim());
            } catch (java.time.format.DateTimeParseException e) {
                month = null;
            }
        }

        if (month != null) {
            model.addAttribute("expenses", budgetService.getExpensesForMonth(userId, month));
            model.addAttribute("total", budgetService.getTotalForMonth(userId, month));
            model.addAttribute("selectedMonth", month.toString());

            // Arrows step one month at a time; the forward arrow stops at the
            // current month, matching the insights page.
            java.time.YearMonth current = java.time.YearMonth.now();
            model.addAttribute("prevMonth", month.minusMonths(1).toString());
            model.addAttribute("nextMonth",
                    month.isBefore(current) ? month.plusMonths(1).toString() : null);
        } else {
            model.addAttribute("expenses", budgetService.getExpensesByUser(userId));
            model.addAttribute("total", budgetService.getTotalExpenses(userId));
            model.addAttribute("selectedMonth", null);
        }
        return "budget";
    }

    @PostMapping("/budget/add")
    public String addExpense(Authentication authentication,
                             @RequestParam String title,
                             @RequestParam String category,
                             @RequestParam BigDecimal amount,
                             RedirectAttributes redirectAttributes) {
        Long userId = currentUserService.requireUserId(authentication);

        // A zero/negative amount silently corrupts the dashboard balance math,
        // and a blank title renders an empty row — reject both with a flash.
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "Amount must be greater than zero.");
            return "redirect:/budget";
        }
        if (title == null || title.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please give the expense a title.");
            return "redirect:/budget";
        }

        String normalizedCategory = category == null ? "" : category.trim();
        if (!CATEGORIES.contains(normalizedCategory)) {
            normalizedCategory = "Other";
        }

        budgetService.addExpense(userId, title.trim(), normalizedCategory, amount);
        redirectAttributes.addFlashAttribute("successMessage", "Expense added!");
        return "redirect:/budget";
    }


    @PostMapping("/budget/edit")
    public String editExpense(Authentication authentication,
                              @RequestParam Long expenseId,
                              @RequestParam String title,
                              @RequestParam String category,
                              @RequestParam BigDecimal amount,
                              RedirectAttributes redirectAttributes) {
        Long userId = currentUserService.requireUserId(authentication);

        // Same rules as adding: the edit form is the add form pre-filled.
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "Amount must be greater than zero.");
            return "redirect:/budget?edit=" + expenseId;
        }
        if (title == null || title.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please give the expense a title.");
            return "redirect:/budget?edit=" + expenseId;
        }
        String normalizedCategory = category == null ? "" : category.trim();
        if (!CATEGORIES.contains(normalizedCategory)) {
            normalizedCategory = "Other";
        }

        int updated = budgetService.updateExpense(expenseId, userId,
                title.trim(), normalizedCategory, amount);
        if (updated > 0) {
            redirectAttributes.addFlashAttribute("successMessage", "Expense updated.");
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Expense not found.");
        }
        return "redirect:/budget";
    }

    @GetMapping("/budget/export")
    public ResponseEntity<String> exportExpenses(Authentication authentication,
            @RequestParam(name = "month", required = false) String monthParam) {
        Long userId = currentUserService.requireUserId(authentication);

        // ?month=YYYY-MM exports the same rows the filtered page shows;
        // absent or unparseable keeps the all-time export this always was.
        java.time.YearMonth month = null;
        if (monthParam != null && !monthParam.isBlank()) {
            try {
                month = java.time.YearMonth.parse(monthParam.trim());
            } catch (java.time.format.DateTimeParseException e) {
                month = null;
            }
        }
        java.util.List<Expense> rows = month == null
                ? budgetService.getExpensesByUser(userId)
                : budgetService.getExpensesForMonth(userId, month);
        String filename = month == null ? "expenses.csv" : "expenses-" + month + ".csv";

        StringBuilder csv = new StringBuilder(Csv.row("Title", "Category", "Amount", "Date"));
        for (Expense e : rows) {
            csv.append(Csv.row(e.getTitle(), e.getCategory(), e.getAmount(), e.getDate()));
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .body(csv.toString());
    }

    @PostMapping("/budget/delete")
    public String deleteExpense(Authentication authentication,
                               @RequestParam Long expenseId,
                               RedirectAttributes redirectAttributes) {
        Long userId = currentUserService.requireUserId(authentication);
        int deleted = budgetService.deleteExpense(expenseId, userId);
        if (deleted > 0) {
            redirectAttributes.addFlashAttribute("successMessage", "Expense deleted.");
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Expense not found.");
        }
        return "redirect:/budget";
    }
}