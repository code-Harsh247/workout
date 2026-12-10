# Today screen: calendar + body weight (new)

Two additions to the **Today** screen of the workout tracker, plus one pop-up. Dark UI, one lime accent.

`screens/` has static 390×844 HTML mockups. They are the source of truth for layout and copy. Links to screens not in this pack (Workout, Settings and so on) won't open.

| File | What it is |
|---|---|
| `Main.dc.html` | Today with the calendar and the body weight card |
| `TodayEmpty.dc.html` | Today for a new user, before any data |
| `SheetLogWeight.dc.html` | "Log body weight" bottom sheet, opened by the + on the weight card |

Order on Today, top to bottom: header → today's plan card → workout calendar → body weight card. The tab bar stays at the bottom.

## Workout calendar

A month grid, Monday first, with previous/next month buttons. Each day is in exactly one state:

| State | Look | Rule |
|---|---|---|
| Workout | filled accent circle, dark number | at least one finished workout that day. Tap opens that workout. |
| Today | accent ring, white number | today's date |
| Planned | thin grey outline | a future day on the weekly schedule (Settings → Weekly schedule) |
| Rest | tinted circle, muted number | **the default.** Any day with no workout is a rest day, set automatically. This covers past days with nothing logged and future days not on the schedule. |

- The user never marks rest days by hand.
- A workout on an unscheduled day still shows as Workout.
- Days outside the month are blank.
- A legend (Workout / Planned / Rest) and the week streak sit under the grid.
- Empty state: no marks and no schedule yet, with a hint to plan the week.

## Body weight card

- Shows the latest weight, a 8-week trend line, and the change over that range (for example `−1.4 kg · last 8 weeks`).
- The change text is neutral, with no good/bad colour, because the goal may be cutting or bulking.
- The line chart is one accent line with a soft fill and a dot on the latest entry. It has no axes.
- The round **+** button opens **Log body weight**.

## Log body weight sheet

- A big numeric field flanked by − and + buttons that step by 0.1 kg (0.1 lb if the user's unit is lb).
- Shows the date (defaults to today) and the last logged value.
- **Save weight** saves the entry and returns to Today. Tapping the dimmed area closes the sheet without saving.
- Units follow Settings (kg or lb).

## Data

- `BodyWeight { date, value }`. Store in kg and convert for display. One entry per day: logging again on the same day replaces the earlier value.
- Calendar states are derived from `Workout` records plus the weekly schedule. Don't store rest days.
- The weight trend uses the last 8 weeks of entries. The change is latest minus the oldest entry in that window.

## Tokens used

background `#0B0B0C` · card `#151517` (border `#1E1E21`) · tinted `#1E1E21` / `#26262A` · outline `#3A3A40` · text `#F4F4F5` · secondary `#A1A1AA` · muted `#8E8E96` · accent `#C8F031` with `#0B0B0C` text on top.
Space Grotesk for numbers and headings, Inter for the rest. Touch targets are at least 44px wide, and calendar day cells are 44×36.
