# Changelog

All notable changes to this project are documented here. The format is based
on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
aims to follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added
* Job editing in place (`?editJob=<id>` + `POST /income/job/edit`): an edit
  panel on the jobs tab, shown only for a job the user owns, keeps the job's
  notes and states that a wage change recomputes already-logged earnings
* Six-month trend strip on Spending Insights: clickable bars for the viewed
  month and the five before it, sized relative to the window's biggest month
* Work-history cap: the history tab shows the 100 most recent entries
  through a bounded query, the summary stat counts all of them, and a note
  points at the CSV export for the full history

### Changed
* The budget page now flashes `successMessage`/`errorMessage` like every
  other page, instead of its own `success`/`error`

* Extra-income entry editing in place (`?editIncome=<id>` + `POST /income/edit`):
  each entry links to a pre-filled edit card on the extra tab, shown only for
  an entry the user owns, with the same validation as adding and an
  owner-scoped update; notes can be edited or cleared
* Month-aware budget export: `/budget/export?month=YYYY-MM` exports the same
  rows the filtered page shows under `expenses-<YYYY-MM>.csv`, and the page's
  export link carries the active filter
* Real-data render tests: the income, goal, insights, and budget pages now
  render in tests with seeded rows, exercising the row loops and pre-filled
  cards that empty-state smoke tests never reach
* Expense editing in place (`?edit=<id>` + `POST /budget/edit`): each table
  row links to a pre-filled edit card shown only for an expense the user
  owns, with the same validation and category normalization as adding, an
  owner-scoped update, and the month filter preserved on the way in
* Notes on extra-income entries: an optional field on the add form, shown
  under the source in the entry list and exported as a fourth CSV column;
  blank notes are stored as null
* Month arrows on the budget page's filter: step one month back or forward,
  with the forward arrow clamped at the current month like the insights page

### Fixed
* The expense table 500ed for any user with expenses: the date cell called
  `#temporals.format` on a `java.sql.Timestamp`, which `#temporals` does not
  accept; it now uses `#dates`. Broken since the initial commit and masked
  because the render smoke test seeded no expenses
* The expense delete button was dead: its `onclick` relied on `[[...]]`
  inlining, which never runs inside attribute values, and the JS-built form
  it meant to submit carried no CSRF token; it is now a real per-row form

* Goal deletion (`POST /goal/delete`): an owner-scoped delete with a
  confirm-guarded button on each goal card; the goal's roadmap rows cascade
  with it, and a zero row count flashes "Goal not found" without revealing
  whether the goal exists
* Extra Income tab on the income page: the first UI for the extra-income
  backend (`/income/save`, the `extraIncomes` model, dashboard totals), with
  an add form, the entry list, owner-scoped entry deletion
  (`POST /income/delete`), and a CSV export (`/income/export`)
* Month filter on the budget page (`?month=YYYY-MM`): a native month picker
  narrows the expense table, total, and analysis card to one calendar month
  through the same half-open window the insights page uses
* Profile account summary: member-since (hidden for legacy rows without
  `created_at`), total spent, work earnings, and goal count
* Month navigation on the Spending Insights page (`/insights?month=YYYY-MM`):
  previous/next arrows and a jump-to-current link browse past months, with
  month-aware labels and empty states; unparseable values fall back to the
  current month and future months are clamped to it
* CSV export of the monthly category breakdown (`/insights/export?month=YYYY-MM`),
  one row per category plus a month-total row, login-required like the other exports
* Spending Insights page (`/insights`, linked from the navbar and dashboard):
  current-month spending by category as pure-CSS bars, month-over-month total
  with an up/down indicator (guarded when last month is $0), a top-category
  callout, this month's expense count, and a friendly empty state
* CSV export of expenses (`/budget/export`) and the timesheet (`/timesheet/export`),
  quoted per RFC 4180 so commas and quotes in titles or notes can't break rows
* Server-side validation on expense add (positive amount, non-blank title), income
  job save (non-blank name, non-negative wage), and timesheet rows (max 24h/day)
* Bean validation constraints on the Income, Expense, Goal, and User models
* `CurrentUserService` to resolve the authenticated user (id or full user) in one place
* `GeminiRoadmapService` with configurable model, endpoint, and HTTP timeouts
* `FinancialCalculatorService` holding the savings-goal, compound-interest, and budget-ratio math
* Spring Boot Actuator health endpoint (`/actuator/health`) for deploy checks
* GitHub Actions CI and CodeQL security scanning workflows
* Dependabot configuration for Maven and GitHub Actions updates
* JaCoCo test coverage reporting
* Unit, web-layer, and data-layer (`@JdbcTest` against H2) tests covering the
  service, controller, and DAO/repository layers
* Project documentation: README, CONTRIBUTING, SECURITY policy, and issue / PR templates

### Changed
* The DAOs select explicit column lists matching their row mappers instead of
  `SELECT *`, and the copy-pasted `@SuppressWarnings("unchecked")` annotations
  (which masked nothing) are gone
* The navbar is a shared Thymeleaf fragment (it had drifted across ten copies) and now
  links Timesheet and Goals from every page
* Extracted the Gemini API call and the financial calculators out of their controllers into services
* Consolidated the duplicated current-user lookup across all controllers into `CurrentUserService`
* Default error responses no longer expose messages or stack traces
* Logging defaults lowered to `INFO`

### Fixed
* Expense categories are normalized server-side to the set the form offers:
  the `<select>` only constrains the browser, so a crafted POST could store a
  blank, oversized, or formula-looking category that polluted the insights
  grouping; unknown values now land in `Other`
* CSV exports neutralize spreadsheet formula prefixes (`=`, `+`, `@`, and
  non-numeric `-`) with a leading apostrophe, so a title like `=HYPERLINK(...)`
  renders as text instead of executing when the file opens in Excel or Sheets
* The dashboard's Total Income (and balance) now includes timesheet earnings;
  it previously summed only extra-income entries, so money earned from logged
  work hours never appeared
* Editing a job that doesn't exist (or isn't yours) reports "Job not found."
  instead of flashing "Job updated successfully." when the owner-scoped update
  matched no rows
* Goal creation persists its weekly roadmap again: the goal insert discarded the
  generated id, so every roadmap row hit the NOT NULL goal_id constraint and
  creating a goal 500'd after the goal row was already written (and no roadmap
  was ever saved); the save now returns the generated key
* Logging work from the income page rejects zero/negative hours and rows over
  24h/day, matching the timesheet page's row checks (negative hours silently
  produced negative earnings in the totals)
* Adding savings to a goal rejects zero/negative amounts, and goal creation
  rejects blank names, with friendly errors
* Three more malformed timesheet money expressions that only failed once a user had
  jobs or summaries (Thymeleaf parses lazily, so the empty-page fix missed them)
* The registration confirmation and the expense-delete rejection flashes were set by
  controllers but never rendered by their target pages; both are now visible
* Goal progress is computed in the controller with a zero-target guard, so a legacy
  zero-target goal row can no longer take down the goals page
* The timesheet page failed with a 500 on every request due to a malformed Thymeleaf expression
* GET /goal/view failed with a 500 because the goal-detail template was missing; the weekly
  roadmap now has a page, linked from each goal card and the navbar
* Goal creation rejects zero/negative targets (which broke the goals page's progress math)
  and malformed deadlines with friendly errors instead of 500s
* Ownership checks on goal view / add-savings, expense deletion, and job deletion (IDOR)
* Timesheet entries remain visible in history after their job is deleted (LEFT JOIN)
* Null-safe parsing of Gemini responses and of a goal's deadline
* Removed hardcoded database credentials in favor of environment variables

### Security
* The Gemini API key now travels in the `x-goog-api-key` header instead of the
  request URL: transport errors embed the URL in their message, which the
  roadmap page renders, so a network hiccup could print the key to any
  logged-in user; failed calls are also wrapped in a sanitized error
* Re-enabled CSRF protection; all POST forms use `th:action` and carry a token
* Scrubbed a leaked database password from the source tree
* Added a private vulnerability reporting policy
* Regression tests for route authorization and CSRF enforcement
