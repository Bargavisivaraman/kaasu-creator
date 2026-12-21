package kaasu_creator.controller;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.Income;
import kaasu_creator.model.Job;
import kaasu_creator.model.TimesheetEntry;
import kaasu_creator.service.CurrentUserService;
import kaasu_creator.service.IncomeService;
import kaasu_creator.service.JobService;
import kaasu_creator.service.TimesheetService;
import kaasu_creator.util.Csv;

@Controller
public class IncomeController {

    private final IncomeService incomeService;
    private final TimesheetService timesheetService;
    private final JobService jobService;
    private final UserDao userDao;
    private final CurrentUserService currentUserService;

    public IncomeController(IncomeService incomeService, TimesheetService timesheetService,
                            JobService jobService, UserDao userDao,
                            CurrentUserService currentUserService) {
        this.incomeService = incomeService;
        this.timesheetService = timesheetService;
        this.jobService = jobService;
        this.userDao = userDao;
        this.currentUserService = currentUserService;
    }

    // How many work entries the history tab renders before pointing at the
    // CSV export for the rest.
    static final int HISTORY_LIMIT = 100;

    private Long getUserId(Authentication authentication) {
        return currentUserService.requireUserId(authentication);
    }

    // ── GET /income ────────────────────────────────────────────────────────────
    @GetMapping("/income")
    public String showIncome(
            Authentication authentication,
            Model model,
            @RequestParam(required = false) String tab,
            @RequestParam(required = false) Long selectedJobId,
            @RequestParam(required = false) Long editIncome,
            @RequestParam(required = false) Long editJob) {

        var userOptional = userDao.findByEmail(authentication.getName());
        if (userOptional.isEmpty()) {
            model.addAttribute("errorMessage", "User not found.");
            return "income";
        }

        Long userId = userOptional.get().getId();

        // Jobs with aggregated totals (single LEFT JOIN query)
        List<Job> jobs = jobService.getJobsWithSummary(userId);

        // History tab: the most recent entries only. Rendering every entry
        // ever logged grows the page without bound; the CSV export remains
        // the full history.
        List<TimesheetEntry> allEntries =
                timesheetService.getRecentEntriesByUser(userId, HISTORY_LIMIT);
        int entryCount = timesheetService.countEntriesByUser(userId);

        // Extra income (kept for the optional extra section)
        List<Income> extraIncomes = incomeService.getExtraIncomesByUser(userId);

        // Overall totals for summary bar
        BigDecimal totalEarned = timesheetService.getTotalEarned(userId);

        model.addAttribute("jobs", jobs);
        model.addAttribute("allEntries", allEntries);
        model.addAttribute("entryCount", entryCount);
        model.addAttribute("historyLimit", HISTORY_LIMIT);
        model.addAttribute("extraIncomes", extraIncomes);

        // ?editJob=<id> pre-fills the edit panel on the jobs tab with a job
        // the user owns; an unknown or foreign id shows no panel.
        model.addAttribute("editingJob",
                editJob == null ? null : jobService.getJobByIdAndUser(editJob, userId).orElse(null));

        // ?editIncome=<id> pre-fills the edit card on the extra tab with an
        // entry the user owns; an unknown or foreign id shows no card.
        model.addAttribute("editingIncome",
                editIncome == null ? null : incomeService.getIncome(editIncome, userId));
        model.addAttribute("totalEarned", totalEarned);
        model.addAttribute("selectedJobId", selectedJobId);

        // activeTab comes from flash (redirect) OR URL param OR default
        if (!model.containsAttribute("activeTab")) {
            model.addAttribute("activeTab", tab != null ? tab : "jobs");
        }

        return "income";
    }

    // ── POST /income/job/save ──────────────────────────────────────────────────
    @PostMapping("/income/job/save")
    public String saveJob(
            @RequestParam String jobName,
            @RequestParam BigDecimal hourlyWage,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        // A blank name renders an unnamed job and a negative wage turns every
        // logged hour into negative earnings — reject both up front.
        if (jobName == null || jobName.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please give the job a name.");
            redirectAttributes.addFlashAttribute("activeTab", "jobs");
            return "redirect:/income";
        }
        if (hourlyWage == null || hourlyWage.compareTo(BigDecimal.ZERO) < 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "Hourly wage can't be negative.");
            redirectAttributes.addFlashAttribute("activeTab", "jobs");
            return "redirect:/income";
        }

        try {
            Long userId = getUserId(authentication);
            Job job = new Job();
            job.setUserId(userId);
            job.setJobName(jobName.trim());
            job.setHourlyWage(hourlyWage);
            jobService.addJob(job);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Job '" + jobName.trim() + "' added successfully!");
            redirectAttributes.addFlashAttribute("activeTab", "jobs");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Error adding job: " + e.getMessage());
        }
        return "redirect:/income";
    }

    // ── POST /income/job/edit ──────────────────────────────────────────────────
    @PostMapping("/income/job/edit")
    public String editJob(
            @RequestParam Long jobId,
            @RequestParam String jobName,
            @RequestParam BigDecimal hourlyWage,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("activeTab", "jobs");

        // Same rules as adding a job: the edit panel is the add panel pre-filled.
        if (jobName == null || jobName.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please give the job a name.");
            return "redirect:/income?editJob=" + jobId;
        }
        if (hourlyWage == null || hourlyWage.compareTo(BigDecimal.ZERO) < 0) {
            redirectAttributes.addFlashAttribute("errorMessage", "Hourly wage can't be negative.");
            return "redirect:/income?editJob=" + jobId;
        }

        Long userId = getUserId(authentication);

        // Load first so the owner-scoped update can keep the job's notes;
        // the wage change flows into every timesheet total built on it.
        var jobOpt = jobService.getJobByIdAndUser(jobId, userId);
        if (jobOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Job not found.");
            return "redirect:/income";
        }
        Job job = jobOpt.get();
        job.setJobName(jobName.trim());
        job.setHourlyWage(hourlyWage);
        if (jobService.updateJob(job) > 0) {
            redirectAttributes.addFlashAttribute("successMessage",
                    "Job '" + jobName.trim() + "' updated.");
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Job not found.");
        }
        return "redirect:/income";
    }

    // ── POST /income/job/delete ────────────────────────────────────────────────
    @PostMapping("/income/job/delete")
    public String deleteJob(
            @RequestParam Long jobId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            Long userId = getUserId(authentication);
            int deleted = jobService.deleteJob(jobId, userId);
            if (deleted > 0) {
                redirectAttributes.addFlashAttribute("successMessage", "Job deleted.");
            } else {
                redirectAttributes.addFlashAttribute("errorMessage", "Job not found.");
            }
            redirectAttributes.addFlashAttribute("activeTab", "jobs");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Error deleting job: " + e.getMessage());
        }
        return "redirect:/income";
    }

    // ── POST /income/work/save ─────────────────────────────────────────────────
    @PostMapping("/income/work/save")
    public String saveWorkEntry(
            @RequestParam Long jobId,
            @RequestParam String workDate,
            @RequestParam BigDecimal hoursWorked,
            @RequestParam(required = false) String notes,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        // Zero/negative hours turn into zero or negative earnings and anything
        // over 24 can't fit in a day — mirror the timesheet page's row checks.
        if (hoursWorked == null || hoursWorked.compareTo(BigDecimal.ZERO) <= 0
                || hoursWorked.compareTo(new BigDecimal("24")) > 0) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Hours worked must be between 0 and 24.");
            redirectAttributes.addFlashAttribute("activeTab", "log");
            return "redirect:/income";
        }

        try {
            Long userId = getUserId(authentication);

            // Verify job belongs to this user
            var jobOpt = jobService.getJobByIdAndUser(jobId, userId);
            if (jobOpt.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", "Job not found.");
                redirectAttributes.addFlashAttribute("activeTab", "log");
                return "redirect:/income";
            }

            TimesheetEntry entry = new TimesheetEntry();
            entry.setUserId(userId);
            entry.setJobId(jobId);
            entry.setWorkDate(Date.valueOf(workDate));
            entry.setHoursWorked(hoursWorked);
            entry.setNotes(notes != null ? notes.trim() : null);

            timesheetService.save(entry);

            BigDecimal wage     = jobOpt.get().getHourlyWage();
            BigDecimal earnings = hoursWorked.multiply(wage);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Work entry saved! Earned: $" + earnings.setScale(2, java.math.RoundingMode.HALF_UP));
            redirectAttributes.addFlashAttribute("activeTab", "history");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Error saving entry: " + e.getMessage());
            redirectAttributes.addFlashAttribute("activeTab", "log");
        }
        return "redirect:/income";
    }

    // ── POST /income/work/delete ───────────────────────────────────────────────
    @PostMapping("/income/work/delete")
    public String deleteWorkEntry(
            @RequestParam Long entryId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            Long userId = getUserId(authentication);
            int deleted = timesheetService.deleteEntry(entryId, userId);
            if (deleted > 0) {
                redirectAttributes.addFlashAttribute("successMessage", "Entry deleted.");
            } else {
                redirectAttributes.addFlashAttribute("errorMessage", "Entry not found.");
            }
            redirectAttributes.addFlashAttribute("activeTab", "history");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Error deleting entry: " + e.getMessage());
        }
        return "redirect:/income";
    }

    // ── GET /income/export (extra income) ──────────────────────────────────────
    /**
     * CSV download of the extra-income entries, matching the budget and
     * timesheet exports: every field goes through {@link Csv}, so a source
     * name cannot break a row or smuggle in a spreadsheet formula.
     */
    @GetMapping("/income/export")
    public ResponseEntity<String> exportExtraIncome(Authentication authentication) {
        Long userId = getUserId(authentication);
        StringBuilder csv = new StringBuilder(Csv.row("Source", "Amount", "Date", "Notes"));
        for (Income income : incomeService.getExtraIncomesByUser(userId)) {
            csv.append(Csv.row(income.getSource(), income.getAmount(),
                    income.getIncomeDate(), income.getNotes()));
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"extra-income.csv\"")
                .body(csv.toString());
    }

    // ── POST /income/delete (extra income) ─────────────────────────────────────
    @PostMapping("/income/delete")
    public String deleteIncomeEntry(
            @RequestParam Long incomeId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("activeTab", "extra");
        try {
            Long userId = getUserId(authentication);
            int deleted = incomeService.deleteIncome(incomeId, userId);
            if (deleted > 0) {
                redirectAttributes.addFlashAttribute("successMessage", "Income entry deleted.");
            } else {
                redirectAttributes.addFlashAttribute("errorMessage", "Income entry not found.");
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Error deleting income entry: " + e.getMessage());
        }
        return "redirect:/income";
    }

    // ── POST /income/edit (extra income) ───────────────────────────────────────
    @PostMapping("/income/edit")
    public String editIncomeEntry(
            @RequestParam Long incomeId,
            @RequestParam String sourceName,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) String notes,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("activeTab", "extra");
        Long userId = getUserId(authentication);

        // Same rules as adding: the edit card is the add form pre-filled.
        if (sourceName == null || sourceName.isBlank()
                || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "A source and an amount above zero are required.");
            return "redirect:/income?editIncome=" + incomeId;
        }
        String note = (notes == null || notes.isBlank()) ? null : notes.trim();

        int updated = incomeService.updateIncome(incomeId, userId,
                sourceName.trim(), amount, note);
        if (updated > 0) {
            redirectAttributes.addFlashAttribute("successMessage", "Income entry updated.");
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Income entry not found.");
        }
        return "redirect:/income";
    }

    // ── POST /income/save (extra income) ──────────────────────────────────────
    @PostMapping("/income/save")
    public String saveIncomeEntries(
            @RequestParam(value = "sourceName", required = false) List<String> sourceNames,
            @RequestParam(value = "amount",     required = false) List<BigDecimal> amounts,
            @RequestParam(value = "notes",      required = false) List<String> notes,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        redirectAttributes.addFlashAttribute("activeTab", "extra");

        if (sourceNames == null || sourceNames.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Please add at least one extra income row before saving.");
            return "redirect:/income";
        }

        try {
            Long userId = getUserId(authentication);
            List<Income> toSave = new ArrayList<>();

            for (int i = 0; i < sourceNames.size(); i++) {
                String source = sourceNames.get(i);
                BigDecimal amount = (amounts != null && amounts.size() > i) ? amounts.get(i) : null;
                if (source == null || source.isBlank() || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                // Notes are optional; a blank note is stored as null so the
                // list and export render a clean empty cell instead of "  ".
                String note = (notes != null && notes.size() > i) ? notes.get(i) : null;
                if (note != null && note.isBlank()) {
                    note = null;
                }
                toSave.add(new Income(null, userId, "EXTRA", source.trim(), amount,
                        new Date(System.currentTimeMillis()), note == null ? null : note.trim()));
            }

            if (toSave.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", "No valid rows to save.");
                return "redirect:/income";
            }

            toSave.forEach(incomeService::addIncome);
            redirectAttributes.addFlashAttribute("successMessage", "Extra income saved!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Error saving extra income: " + e.getMessage());
        }
        return "redirect:/income";
    }
}
