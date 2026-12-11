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
- [ ] Edit an extra-income entry: entries now carry notes worth correcting,
      and the expense edit card is a ready pattern to mirror.
- [ ] Render tests that seed real rows for the other pages (income tabs,
      goals, insights): the budget one caught two April-old bugs that the
      empty-state smoke test never could.
- [ ] Month filter on the insights export link: the page is month-aware but
      the budget export always exports all time.
- [ ] Rotate the leaked Supabase password and delete the old kiran-owned
      repo copy (owner action, outside this codebase).
