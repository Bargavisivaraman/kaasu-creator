# TODO

Ideas for upcoming sessions, grounded in the current code:

- [x] Edit an expense in place (2026-12-11).
- [x] Month navigation arrows on the budget page (2026-12-11).
- [ ] Edit a goal's name, target, and deadline; regenerating the roadmap on
      a target change needs a decision (keep completed weeks or reset).
- [x] Notes field for extra-income entries, including the CSV export
      (2026-12-11).
- [x] Insights 6-month trend strip (2026-12-21).
- [x] Edit an extra-income entry (2026-12-14).
- [x] Render tests that seed real rows for the other pages (2026-12-14);
      they found no new bugs — the remaining loops are healthy.
- [x] Month-aware budget export (2026-12-14).
- [x] Edit a job's name and hourly wage (2026-12-21).
- [x] Unify the budget page's flash attribute names (2026-12-21).
- [x] Cap the timesheet history tab at the 100 most recent (2026-12-21).
- [ ] Extract the shared flash-message block into the nav fragment (or its
      own) now that the budget page uses the same attribute names; login and
      register still use bare "success"/"error" and would need the same
      rename first.
- [ ] Edit a timesheet entry's date and hours: entries are add/delete only,
      and the expense/income/job edit cards are a ready pattern.
- [ ] A "This month" quick link on the budget page month filter, mirroring
      insights' jump-to-current.
- [ ] Rotate the leaked Supabase password and delete the old kiran-owned
      repo copy (owner action, outside this codebase).
