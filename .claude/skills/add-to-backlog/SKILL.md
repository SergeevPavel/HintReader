---
name: add-to-backlog
description: Add a new item to docs/BACKLOG.md — a finding, bug, idea or deferred task that is not part of the current milestone. Use when the PM says "put it in the backlog", when a QA finding is moved to the backlog, or when Claude proposes a new idea.
argument-hint: "[short description of the item]"
---

# Add an item to the backlog

The backlog is `docs/BACKLOG.md`: an index table plus one `## B-<n> · <title>` section per
item, all with the same fields. Add an item in both places, in one edit pass.

## Steps

1. **Read only the head of `docs/BACKLOG.md`** (intro + index table). Do not read other items
   unless the new one relates to them.
2. **Check for duplicates** in the index. If an existing item covers it, update that item
   (extend Problem/Proposal, add to Origin) instead of creating a new one, and tell the PM.
3. **Pick the ID:** the **Next free ID** stated in the backlog head, then raise that line by
   one. IDs are never reused, even for items removed after their milestone.
4. **Choose the fields:**
   - **Title:** short, outcome-phrased ("Open large books faster", not "Pagination perf").
   - **Type:** `feature` · `improvement` · `bug` · `tech debt`.
   - **Status:** `open` if the PM asked for it or agreed; `proposed` if it is Claude's idea
     and the PM has not agreed yet.
   - **Priority / Milestone:** `—` (the PM sets them when a milestone is planned).
   - **Origin:** where it came from and the date (today, absolute): e.g.
     `M2 QA finding F3, 2026-12-02`, `PM request, 2026-12-02`,
     `Claude, during M2 T4, 2026-12-02` (+ `(agreed by the PM, <date>)` when agreed).
5. **Write the section** at the end of the file, following this template exactly:

   ```markdown
   ## B-<n> · <Title>

   - **Status:** <status> · **Type:** <type> · **Priority:** — · **Milestone:** —
   - **Origin:** <origin>, <YYYY-MM-DD>

   **Problem.** What is wrong or missing, from the reader's point of view; concrete evidence
   (book, page, measurement) when there is any.

   **Proposal.** The suggested approach, briefly. Note which earlier decision it revisits, if any.

   **Done when.** A checkable acceptance criterion (a scenario on the tablet, a test, a number).
   ```

   Wrap lines at ~95 characters like the rest of the file.
6. **Add the index row** at the end of the index table:
   `| B-<n> | <Title> | <type> | <status> | — |` — title and status must match the section.
7. **Link the source:** if the item comes from a QA finding, set that finding's status in
   `docs/milestones/M<n>-QA.md` to `→ backlog [B-<n>](../BACKLOG.md#b-<n>--<title-slug>)`
   (slug: lowercase, spaces → `-`, `·` and punctuation dropped, so `B-1 · Open large books faster`
   → `#b-1--open-large-books-faster`). If it comes from a PM decision, add a row to the
   milestone's decisions log.
8. **Commit** with the change that motivated it, or alone as `Backlog: add B-<n> <title>`.
9. **Report** to the PM in one line: ID, title, status (say if it is `proposed` and needs
   their agreement).

## Changing an existing item

Status changes (`open` → `planned`, etc.) update both the section's Status line and the
index row; `planned` also sets the Milestone field (`M<n>`). Items are not deleted while work
on them can still happen: use `done` or `won't do`. When a milestone is completed, its `done`
items are removed from the backlog (see CLAUDE.md, milestone lifecycle).
