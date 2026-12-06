package kaasu_creator.controller;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import kaasu_creator.model.Goal;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.GoalService;

/**
 * GoalController - handles savings goals and roadmaps.
 *
 * Key concept: Nested objects in the Model
 * We pass both the Goal AND its associated Roadmap entries to the template.
 * The roadmap shows the week-by-week milestones for reaching the goal.
 */
@Controller
public class GoalController {

    private final GoalService goalService;
    private final CurrentUserService currentUserService;

    public GoalController(GoalService goalService, CurrentUserService currentUserService) {
        this.goalService = goalService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/goal")
    public String showGoalPage(Authentication authentication, Model model) {
        Long userId = currentUserService.requireUserId(authentication);
        java.util.List<Goal> goals = goalService.getGoalsByUser(userId);

        // Progress percentages are computed here (with a zero-target guard)
        // instead of in the template: BigDecimal math in Thymeleaf expressions
        // is fragile, and a legacy zero-target row would 500 the whole page.
        java.util.Map<Long, BigDecimal> progressByGoal = new java.util.HashMap<>();
        for (Goal g : goals) {
            BigDecimal pct = BigDecimal.ZERO;
            if (g.getTargetAmount() != null && g.getTargetAmount().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal current = g.getCurrentAmount() != null ? g.getCurrentAmount() : BigDecimal.ZERO;
                pct = current.multiply(new BigDecimal("100"))
                        .divide(g.getTargetAmount(), 1, java.math.RoundingMode.HALF_UP);
            }
            progressByGoal.put(g.getId(), pct);
        }

        model.addAttribute("goals", goals);
        model.addAttribute("progressByGoal", progressByGoal);
        return "goal";
    }

    @PostMapping("/goal/create")
    public String createGoal(Authentication authentication,
                             @RequestParam String name,
                             @RequestParam BigDecimal targetAmount,
                             @RequestParam String deadline,
                             RedirectAttributes redirectAttributes) {
        Long userId = currentUserService.requireUserId(authentication);

        // A blank name renders an unnamed goal card — reject it up front.
        if (name == null || name.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Please give the goal a name.");
            return "redirect:/goal";
        }

        // A zero/negative target would blow up the progress math on the goal
        // page (division by target), so reject it here with a friendly error.
        if (targetAmount == null || targetAmount.compareTo(BigDecimal.ZERO) <= 0) {
            redirectAttributes.addFlashAttribute("error", "Target amount must be greater than zero.");
            return "redirect:/goal";
        }

        LocalDate deadlineDate;
        try {
            deadlineDate = LocalDate.parse(deadline);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Please pick a valid deadline date.");
            return "redirect:/goal";
        }

        Goal goal = goalService.createGoal(userId, name.trim(), targetAmount, deadlineDate);
        redirectAttributes.addFlashAttribute("success",
            "Goal created! " + goal.getName() + " - roadmap generated.");
        return "redirect:/goal";
    }

    @PostMapping("/goal/add-savings")
    public String addSavings(Authentication authentication,
                             @RequestParam Long goalId,
                             @RequestParam BigDecimal amount,
                             RedirectAttributes redirectAttributes) {
        Long userId = currentUserService.requireUserId(authentication);

        // A zero/negative "savings" entry would silently walk the goal's
        // progress backwards — reject it like the other money inputs.
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            redirectAttributes.addFlashAttribute("error", "Savings amount must be greater than zero.");
            return "redirect:/goal";
        }

        if (!ownsGoal(goalId, userId)) {
            redirectAttributes.addFlashAttribute("error", "Goal not found.");
            return "redirect:/goal";
        }
        goalService.addSavings(goalId, amount);
        redirectAttributes.addFlashAttribute("success", "Savings added to goal!");
        return "redirect:/goal";
    }

    @PostMapping("/goal/delete")
    public String deleteGoal(Authentication authentication,
                             @RequestParam Long goalId,
                             RedirectAttributes redirectAttributes) {
        Long userId = currentUserService.requireUserId(authentication);

        // The delete is owner-scoped in SQL; a zero row count covers both a
        // missing goal and someone else's goal, without leaking which.
        int deleted = goalService.deleteGoal(goalId, userId);
        if (deleted > 0) {
            redirectAttributes.addFlashAttribute("success", "Goal deleted.");
        } else {
            redirectAttributes.addFlashAttribute("error", "Goal not found.");
        }
        return "redirect:/goal";
    }

    @GetMapping("/goal/view")
    public String viewGoal(Authentication authentication,
                           @RequestParam Long goalId,
                           Model model,
                           RedirectAttributes redirectAttributes) {
        Long userId = currentUserService.requireUserId(authentication);
        if (!ownsGoal(goalId, userId)) {
            redirectAttributes.addFlashAttribute("error", "Goal not found.");
            return "redirect:/goal";
        }
        model.addAttribute("goal", goalService.getGoalById(goalId));
        model.addAttribute("roadmap", goalService.getRoadmap(goalId));
        model.addAttribute("progress", goalService.getProgress(goalId));
        return "goal-detail";
    }

    /**
     * Verify the goal exists and belongs to the given user. Prevents one user
     * from viewing or modifying another user's goal by guessing its id.
     */
    private boolean ownsGoal(Long goalId, Long userId) {
        Goal goal = goalService.getGoalById(goalId);
        return goal != null && userId.equals(goal.getUserId());
    }
}