package kaasu_creator.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import kaasu_creator.model.User;
import kaasu_creator.service.BudgetService;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.IncomeService;
import kaasu_creator.service.TimesheetService;

/**
 * DashboardController - the main hub of the app.
 */
@Controller
public class DashboardController {

    private final CurrentUserService currentUserService;
    private final BudgetService budgetService;
    private final IncomeService incomeService;
    private final TimesheetService timesheetService;

    public DashboardController(CurrentUserService currentUserService, BudgetService budgetService,
                              IncomeService incomeService, TimesheetService timesheetService) {
        this.currentUserService = currentUserService;
        this.budgetService = budgetService;
        this.incomeService = incomeService;
        this.timesheetService = timesheetService;
    }

    @GetMapping("/dashboard")
    public String showDashboard(Authentication authentication, Model model) {
        User user = currentUserService.requireUser(authentication);

        String fullName = user.getFullName();
        String displayName = (fullName != null && !fullName.trim().isEmpty())
                ? fullName
                : user.getEmail();

        Long userId = user.getId();
        // Total income = extra income entries + timesheet earnings; summing
        // only the incomes table showed $0 income for users whose money all
        // comes from logged work hours.
        var totalIncome = incomeService.getTotalIncome(userId)
                .add(timesheetService.getTotalEarned(userId));
        var totalExpenses = budgetService.getTotalExpenses(userId);

        model.addAttribute("totalIncome", totalIncome);
        model.addAttribute("totalExpenses", totalExpenses);
        model.addAttribute("currentBalance", totalIncome.subtract(totalExpenses));
        model.addAttribute("userId", userId);
        model.addAttribute("userName", displayName);
        return "dashboard";
    }

    @GetMapping("/")
    public String showHome() {
        return "redirect:/dashboard";
    }

    @PostMapping("/dashboard/delete-account")
    public String deleteAccount(Authentication authentication) {
        currentUserService.deleteCurrentUser(authentication);
        // login.html shows its confirmation off the ?deleted param; the
        // "message" flash it used to set here was never rendered anywhere.
        return "redirect:/login?deleted";
    }
}