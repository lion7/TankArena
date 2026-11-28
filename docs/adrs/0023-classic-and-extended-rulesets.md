# ADR 0023: Two Rulesets — Classic and Extended ("Next Kombat")

- **Status:** Accepted (2026-10-19). Extended is shown to players as **Tank Arena: Next Kombat**
  (named 2026-10-21; the initials spell TANK).

## Context

The rewrite has two jobs that pull in different directions:

- be a faithful reproduction of the original, checkable side by side against DOSBox
  ([ADR 0010](0010-port-the-original-rules.md), [ADR 0013](0013-original-presentation.md));
- grow beyond it: networked play, four players, gamepads, mouse controls, Android, a friendlier menu,
  replays.

Building two games would double the work and let them drift. Sprinkling modern changes through the
faithful code would erode the reference.

## Decision

One game core with a **ruleset**, `Ruleset.CLASSIC` or `Ruleset.EXTENDED` (`:game-sim`):

| | Classic | Extended |
|---|---|---|
| Rules | Exactly the original, quirks included | Classic plus named rule flags |
| Players | 1 or 2 on one screen | 1–4 on one screen in two teams, and network games |
| Screen | 640 × 480, the original's window layout | Fills the window, wider view, 2 × 2 split for four |
| Menus | The original's, in 320 × 200 | The original's look (panel, bitmap fonts) at window size; keys, mouse, pad, touch |
| Controls | The original's keys, modes and joysticks | Keyboard and mouse, twin-stick gamepads, touch |

- **Choosing** (since 2026-10-25): every start is Extended, or Classic with `--classic`. Classic
  is played with the keyboard only, so its way in and out is a key too: Ctrl+Shift+M at the main
  menu (Classic's or Extended's home) switches, and only a keyboard can do it. Classic's menu stays
  the original's ([parity.md](../parity.md#intentional-deviations)). Before, a screen at the first
  start asked, the choice was kept, and both main menus had a "Switch to" entry.
- **Settings apart** (since 2026-10-25): each ruleset has its own options, match rules included, so
  a change in one does not reach the other; only the volumes, gamma and the screenshot numbering are
  shared. Campaign records are kept per ruleset, the reached codes are shared
  ([ADR 0020](0020-user-data-as-json.md)).
- **Extended's menu** (`ui.compose.extended`): home with campaign (the reached codes with each
  mission's world, size and briefing), local game (first the choice: against each other or together
  against the computer, then who plays, then a map with rounds, laps and the losers tank, or a
  mission; after a game the list comes back with the same players, and against each other the
  rounds each side has won over every map count as a series: the losers tank goes by it; each map
  shows its record in the series, matches played and matches and rounds won per team, and each
  campaign mission its record kept across restarts, played, won and lost, alone and together apart;
  a mission played both ways shows the other way's record under its own), network game
  ([ADR 0024](0024-networking.md)), replays, map editor, settings on one page, help, quit. The
  controls setup and the mission texts have Extended's look; the tank selection keeps the original's
  arena on purpose (a tap on a vehicle moves player one's frame there, a second tap confirms).
- **Extended's look** (`RetroSkin.kt`, since 2026-10-24): the original's menus at window
  resolution: the panel pattern, a black box in a brighter band, the 8×16 and 5×5 fonts, the
  selected entry white in a frame, the page fading in. A legacy pixel is a whole number of window
  pixels (`retroPixel`: about 400 rows, the big font at least 16 dp high on a phone). Everything a
  key does can also be tapped or clicked: rows, `<` `>` beside a setting, Back and the page's
  actions along the bottom; the mouse pointer selects what it is over; lists scroll by dragging;
  text fields are real ones, so the soft keyboard works. In a game the leave and pause questions have
  buttons (a touch screen has no Enter), and the touch controller has NEXT for the next vehicle.
- **Replays:** every recorded match, newest first, with mission, mode, result, length, date and rules;
  naming and deleting; a viewer with pause, ¼× to 8× speed and a free camera (moved by keys or
  dragging, zoomed ¼× to 4× by the wheel or Page Up/Down).
- **Extended's presentation** (each a setting, on by default): the picture fills the window; on a
  wide window the virtual screen grows to up to 1280 legacy pixels across, so the map windows show
  more of the map; **smooth motion** draws vehicles, shots and cameras between the 33 steps a second,
  one step (30 ms) late, snapping on jumps (`StepInterpolation`); turrets turn between steps too.
- **Rule changes are flags** of `RuleFlags`, each named and documented, never ad-hoc `if`s. Classic has
  every flag off. Extended has eight:
  - `stackedComputerVehiclesSurvive`: computer vehicles that overlap at the start do not destroy each
    other;
  - `oneVehiclePerPlayer`: in player vs player each player gets one vehicle, not one per pad;
  - `teams`: up to four players as two teams ([ADR 0027](0027-four-players-two-teams.md));
  - `pointerMarker`: the rocket marker follows the mouse ([ADR 0029](0029-extended-controls.md)).
  - `shortRockets`: a rocket gives up after 1200 px (about 8 s) instead of 3300 px (about 24 s);
  - `sheltersStopRockets`: a vehicle on a shelter tile takes no damage from a rocket;
  - `smoothTurret`: a turret vehicle's turret turns smoothly, at the original's speed, towards the
    exact way the mouse or second stick points, and the main gun, flamer and mortar fire that way. The
    angle is an integer, 1024 to a turn (64 per original direction, so Classic's 16 map onto it
    exactly). Snapshots carry it as `turretAngle`, and the renderer draws the nearest of the 16 turret
    frames, rotated by the rest (at most ±11.25°) about the tile's centre.
  - `smoothHull`: a player's hull turns smoothly too, the same way, towards the exact way a stick
    steers with direct steering (`driveAngle`), and drives and is pushed along that exact angle. Its
    picture and mask are the nearest of the 16, drawn rotated by the rest. The computer's vehicles,
    whose steering thinks in the 16 directions, turn hull and turret by whole directions.
- **A rules version per ruleset:** `GAME_RULES_VERSION` (Classic) and `EXTENDED_RULES_VERSION`. A
  Classic change bumps both; an Extended-only change bumps only Extended. Recordings store the
  ruleset (older ones read as Classic).

## Consequences

- Parity work, the DOSBox comparison and the recordings target Classic.
- Network play, four players, mouse and twin-stick controls and the replay viewer exist only in
  Extended; Classic stays a museum piece that is easy to verify.
- Extended's keys help is made from the current settings; the original's `KEYS.HLP` describes
  Classic.
