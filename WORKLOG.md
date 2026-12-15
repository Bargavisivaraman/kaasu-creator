# Worklog

## 2026-12-14

Ten commits, again straight off the TODO list. Suite grew from 209 to 224
tests, all green.

* feat: edit an extra-income entry in place (07e2e04)
* test: pin the income update's owner scoping and notes handling (e07ff66)
* test: cover the income edit endpoint's outcomes (b0207ce)
* feat: export the filtered month from the budget page (94b57be)
* feat: honor the month param in the budget export endpoint (ef37b6c)
* test: pin the export's month rows, filename, and garbage fallback (91ada14)
* test: render the income, goal, and insights pages with real rows (1d61d16)
* docs: reflect editing, notes, and month-aware exports in the features list (ed81be3)
* docs: record the income editing, month-aware export, and render tests
* docs: this entry and a refreshed TODO list

Note on 94b57be/ef37b6c: the export feature was meant to land as one commit,
but only the template link made it into the first one (a scripted edit
silently skipped the controller half); ef37b6c is the endpoint, committed as
a follow-up rather than rewriting pushed history. The real-data render tests
found no new bugs this time — the other pages' loops are healthy.

## 2026-12-11

Ten commits, working straight off the TODO list. Suite grew from 196 to 209
tests, all green.

* feat: capture notes on extra-income entries (fb69005)
* test: pin notes trimming, blank-to-null, and the optional notes param (9943637)
* feat: include notes in the extra-income CSV export (33f1ef8)
* feat: edit an expense in place (429beb2)
* fix: repair the expense table's date cell and delete button (8929af4)
* test: cover expense editing end to end and render the table with data (128be75)
* feat: step through months with arrows on the budget filter (7ae0d8d)
* test: pin the month arrows' targets and the forward clamp (9c6d3c3)
* docs: record the expense editing, notes, arrows, and table fixes (95ea2e8)
* docs: this entry and a refreshed TODO list

The day's find: the new render test (the first to seed a real expense row)
exposed that the budget page has 500ed since April for any user with
expenses (`#temporals` on a `Timestamp`), and that the delete button never
worked (`[[...]]` inlining in an attribute, plus a CSRF-less JS form). Both
fixed in 8929af4.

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
