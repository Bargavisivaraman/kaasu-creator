# Worklog

## 2026-12-09

Ten commits, suite at 196 tests, all green.

1. `a2b41b6` test: restore the income-entry deletion coverage (removed by an unexplained revert `233d74d` on 12-08; tests pass against the shipped code)
2. `c2d97ba` test: verify the extra-income CSV rows, header, and formula hardening
3. `7ed6066` test: require login for the extra-income CSV export
4. `9a69f62` feat: filter the budget page by calendar month
5. `c7744c2` test: pin window boundaries and fallback of the budget month filter
6. `f8bfe93` feat: show member-since and an account summary on the profile page
7. `74cd387` test: cover the profile summary and the legacy created_at guard
8. `046a423` docs: record goal deletion, the extra-income UI, and the month filter in CHANGELOG
9. `2aa2cab` docs: bring the README feature list up to date with the week's additions
10. this entry, plus TODO.md ideas for next time

Context: 12-06 and 12-08 landed goal deletion, the Extra Income tab (the
first UI for a backend that existed with no template), entry deletion, and
the extra-income export; today closed their test and docs gaps and added the
budget month filter and profile summary.
