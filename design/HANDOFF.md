# Workout Tracker: design handoff

A personal gym tracker for logging exercises, sets, reps and weight, and spotting personal records. It is dark, minimal, and has one neon accent.

`screens/` holds the 21 screens as static HTML mockups, each a 390×844 phone frame. Open `screens/Main.dc.html` in a browser and click through: the links between screens work. **The mockups are the source of truth for layout, spacing and copy.** This file covers what the mockups can't show.

The tech stack is open. Pick one that suits a mobile-first app, such as a PWA (React + Vite) or Expo / React Native.

---

## Product rules (must follow)

1. **No rest tracking.** There are no rest timers and no rest fields anywhere. This is deliberate.
2. **Personal record (PR) for an exercise.** One rule decides the best set:
   - The heaviest weight wins.
   - At the same weight, more reps wins.
   - On a full tie, the earlier record stays (a tie is not a new PR).
   - Bodyweight exercises such as Pull-up: most reps wins.
   - Timed exercises such as Plank: longest time wins.
3. **The live workout shows "Current PR"** above the sets table (for example `Current PR 70 kg × 5 · Wed 2 Dec`), not "last time". The "Previous" column in the sets table shows what was done in that set last session.
4. **Estimated 1RM** uses the Epley formula, `weight × (1 + reps / 30)`, rounded. It appears only on the Exercise history screen, as a tile and an 8-session chart. It never decides a PR.
5. **A workout summary has two versions:**
   - At least one new PR: show the "N new PRs" card, listing each PR with its old best.
   - No new PRs: no PR card at all.
6. **Units** are kg or lb, set in Settings. The default weight step is 2.5 kg.

## Design tokens

| Token | Value |
|---|---|
| background | `#0B0B0C` |
| surface (cards, sheets) | `#151517` |
| surface-2 (inputs, icon chips) | `#1E1E21` |
| border | `#26262A` (stronger: `#3A3A40`) |
| text | `#F4F4F5` |
| text-secondary | `#D4D4D8` / `#A1A1AA` |
| text-muted | `#8E8E96` |
| danger | `#FF8A80` |
| accent (lime) | `#C8F031`, with text `#0B0B0C` on top |

Make the accent one variable. Settings → Accent colour also offers `#7DD3FC`, `#FF8A4C` and `#F4F4F5`.

- **Fonts:** Space Grotesk 500/600 for headings and every number (weights, reps, timers, stats); Inter 400/500/600 for everything else.
- **Radius:** cards 20–24px, buttons 16px, small controls 12–14px, bottom sheets 28px on the top corners.
- **Touch targets:** at least 44px; primary buttons are 56px tall.
- **Icons:** 2px stroke line icons, 20px (Lucide matches).

## Shared components

- **Tab bar:** Today / History / Progress, 84px tall, with a top border. The active tab uses the accent colour.
- **Bottom sheet:** dims the screen behind it with `rgba(0,0,0,.62)`; tapping the dim area closes it. It has a 36×5 grabber. It's used for exercise options, leave workout, add note, delete routine and rep range.
- **Set row** (live workout): columns Set # / Previous / kg / Reps / Done.
  - A done row has its check filled with the accent.
  - The active row has an accent set number and editable kg/reps inputs with accent outlines.
- **Primary button:** filled with the accent. **Secondary button:** surface-2 with a border. **Destructive action:** danger-coloured text, or a filled danger button inside confirmations.

## Screens

| File | Screen | Notes |
|---|---|---|
| Main | Today | Week strip, today's routine card (Start / Other workout), streak, recent workouts |
| StartWorkout | Start a workout | Empty workout, or pick a routine |
| Workout | Live workout | Timer, Current PR, sets table, Add set, up next |
| Picker | Add exercise | Search, muscle filter chips (scrollbar hidden), recent and A–Z lists |
| SheetExerciseOptions | Sheet | Replace, reorder, note, view history, remove |
| SheetLeaveWorkout | Sheet | Keep logging / Finish & save / Discard |
| Summary, Summary-NoPR | Workout summary | With or without new PRs |
| SheetAddNote | Sheet | Free-text note plus quick-add chips |
| HistoryHome | History | Workouts by month; toggle to Exercises |
| WorkoutDetail | Past workout | Sets per exercise; PR sets outlined |
| Exercises | Exercise list | A–Z with each exercise's current PR |
| History | Exercise history | Best set, est. 1RM and chart, session count, past sessions |
| Progress | Progress | Week/Month/Year; volume chart; workouts; average time; sets by muscle |
| Routine | Edit routine | Sets stepper, rep range, add exercise, delete |
| SheetRepRange, SheetDeleteRoutine | Sheets | Rep-range presets plus min/max; delete confirmation |
| Settings | Settings | Units, weight step, weekly schedule, week start, export/import CSV, accent |
| TodayEmpty, HistoryEmpty, ProgressEmpty | Empty states | First run, before any data |

## Suggested data model

- `Exercise { id, name, equipment, muscle, kind: weighted | bodyweight | timed }`
- `Routine { id, name, items: [{ exerciseId, sets, repMin, repMax }] }`
- `Workout { id, routineId?, startedAt, endedAt?, note?, entries: [{ exerciseId, sets: [{ weight?, reps?, seconds?, done }] }] }`
- Derive PRs, estimated 1RM, volume (`Σ weight × reps` of done sets) and streaks from the workouts; don't store them.
- Keep data local-first, for example IndexedDB/SQLite. Export/import is CSV.

---

## Prompt to give Claude Code

> Build my workout tracker app from the design in `design/`. Read `design/HANDOFF.md` first. It holds the product rules, the design tokens and the screen list. Then use the HTML mockups in `design/screens/` as the visual source of truth, matching layout, spacing and copy. Use [your stack]. Start with the data model and the PR logic, with unit tests for the PR rule, then build the screens in this order: Today → Live workout → Summary → History → Progress → Routines → Settings.
