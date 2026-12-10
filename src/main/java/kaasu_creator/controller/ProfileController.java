package kaasu_creator.controller;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import kaasu_creator.model.User;
import kaasu_creator.service.BudgetService;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.GoalService;
import kaasu_creator.service.TimesheetService;

/**
 * ProfileController - displays user profile information.
 *
 * Shows the logged-in user's details plus a small account summary (member
 * since, totals, goal count) sourced from the same services the feature
 * pages use, so the numbers always agree with them.
 */
@Controller
public class ProfileController {

    private static final DateTimeFormatter MEMBER_SINCE =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    private final CurrentUserService currentUserService;
    private final BudgetService budgetService;
    private final TimesheetService timesheetService;
    private final GoalService goalService;

    public ProfileController(CurrentUserService currentUserService,
                             BudgetService budgetService,
                             TimesheetService timesheetService,
                             GoalService goalService) {
        this.currentUserService = currentUserService;
        this.budgetService = budgetService;
        this.timesheetService = timesheetService;
        this.goalService = goalService;
    }

    @GetMapping("/profile")
    public String showProfile(Authentication authentication, Model model) {
        User user = currentUserService.requireUser(authentication);

        String fullName = user.getFullName();
        String displayName = (fullName != null && !fullName.trim().isEmpty())
                ? fullName
                : user.getEmail();

        model.addAttribute("userName", displayName);
        model.addAttribute("userEmail", user.getEmail());

        // Legacy rows predate the created_at column, so it can be null.
        model.addAttribute("memberSince", user.getCreatedAt() == null ? null
                : user.getCreatedAt().toLocalDateTime().toLocalDate().format(MEMBER_SINCE));

        Long userId = user.getId();
        model.addAttribute("totalSpent", budgetService.getTotalExpenses(userId));
        model.addAttribute("totalEarned", timesheetService.getTotalEarned(userId));
        model.addAttribute("goalCount", goalService.getGoalsByUser(userId).size());

        return "profile";
    }
}
