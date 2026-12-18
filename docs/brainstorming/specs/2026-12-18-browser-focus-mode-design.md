# Focus mode for the browser's "In progress" page

## Intent

The browser page is used on a laptop or tablet next to the knitting: look over, find the row on the chart, count it,
look back. The normal page shows the whole project (header, overall progress, previous and next steps, the current
step), and the grid shares the column with all of it. Focus mode shows only the current step, as large as the window
allows, and lets you count without reaching for the mouse.

## Goals

- A **Focus** button on the current step's panel opens focus mode.
- Focus mode shows only the current step: project and step name, its details, its counts and its + / − buttons, and
  for a pattern step its grid, fitted to the window's width and height (cells may grow past the normal 40px, up to 3×).
- The row being knitted is outlined on the grid and moves as rows are counted.
- Space or → counts one up (a row, a round, or marks a special step done), ← counts one down (undo). Key repeat is
  ignored, so holding a key counts once.
- The screen is kept on while focus mode is open, where the browser allows it.
- When a step finishes, focus mode shows the next one (it always shows the current step from the phone).
- Esc or the ✕ in the corner closes it. Focus mode survives a reload (stored in the browser's localStorage).
- Taps on the phone or watch keep showing up, as the page already polls every 2 seconds.

## Non-goals

- No browser fullscreen API: F11 stays the user's choice, so the browser's controls remain reachable.
- No focus mode in the project editor or the projects list.
- No outline of the current row outside focus mode.

## Constraints

- The phone serves the page over plain http on the local network. The Screen Wake Lock API needs a secure context, so
  there it is unavailable unless Chrome's `chrome://flags/#unsafely-treat-insecure-origin-as-secure` lists the phone's
  address. Focus mode uses the API when it exists and otherwise does nothing about the screen.
- Plain HTML, CSS and JS in `app/src/main/assets/web`, like the rest of the page; no libraries.

## Approaches

1. **A separate rendering of the counter state (chosen).** `render` draws a focus view instead of the project card
   when focus mode is on; `patternGrid` gains options to fit a box and outline the current row. Small, reuses the
   counts, buttons and grid drawing, and stays in sync through the existing poll.
2. CSS only: hide the header, card and step lists with a body class. Cheap, but the grid would still be sized to the
   column's width only, not to the window's height, and its row could not be outlined.
3. A separate page (e.g. `focus.html`). Duplicates the PIN, polling and drawing code for no gain.

## Decisions (Claude's calls)

- The outline is dark (espresso) with a light edge, so it can't be mistaken for the red guide lines.
- −1 sits on the left and +1 on the right, both large; on steps without a grid the count sits large in the middle.
- The ✕ and the keyboard are the only ways out; the header with the navigation is hidden in focus mode.
