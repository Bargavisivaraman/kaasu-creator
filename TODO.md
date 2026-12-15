# TODO

Ideas for upcoming sessions, grounded in the current code:

- [x] Edit an expense in place (2026-12-11).
- [x] Month navigation arrows on the budget page (2026-12-11).
- [ ] Edit a goal's name, target, and deadline; regenerating the roadmap on
      a target change needs a decision (keep completed weeks or reset).
- [x] Notes field for extra-income entries, including the CSV export
      (2026-12-11).
- [ ] Insights: a 6-month spending trend strip (sumBetween already supports
      arbitrary windows).
- [x] Edit an extra-income entry (2026-12-14).
- [x] Render tests that seed real rows for the other pages (2026-12-14);
      they found no new bugs — the remaining loops are healthy.
- [x] Month-aware budget export (2026-12-14).
- [ ] Edit a job's name and hourly wage: jobs are add-only today, and a wage
      typo skews every timesheet total built on it.
- [ ] Flash messages on the budget page use "success"/"error" while the rest
      of the app uses "successMessage"/"errorMessage"; unify so the shared
      fragment can render all of them.
- [ ] Paginate or cap the timesheet history tab: it renders every entry ever
      logged in one table.
- [ ] Rotate the leaked Supabase password and delete the old kiran-owned
      repo copy (owner action, outside this codebase).
