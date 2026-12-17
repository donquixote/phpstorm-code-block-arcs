# Prototype (`prototype/index.html`)

The browser mockup for trying visual variants before porting them; its settings, samples and the variants tried.

- `prototype/index.html` (defaults follow the decisions in spec/; settings stored under `codeBlockArcsPrototype2`):
  standalone browser mockup (canvas) of editor + gutter for trying visual variants before
  porting them (live settings, exported as JSON; edited sample and settings kept in localStorage). A select above the
  text box picks a sample (`SAMPLES`: main sample, overlapping arcs with good / poor code style, blocks that always
  run; edits kept per sample). Its tokenizer +
  brace matcher mimics `PhpBlocks` for braced syntax only (no alternative syntax; switch / match as outer + inner
  blocks, classes with the same rule as the plugin) and the engine's states
  / inference / matching. Samples whose name starts with "Twig" (shown under "Twig" in the select) use a Twig parser
  instead (`tokenizeTwig` / `parseTwig` / `twigCondition`, mimicking `TwigBlocks`: `x` / `endx` pairing also for
  unknown tags, else / elseif / `plural` as branch tags, kinds, conditions, `set`). Missing start / end tags get
  open arcs like in the plugin (`b.openStart` / `b.openEnd`, placeholder tags, `shapeOpen`; PHP: unclosed `{` at
  the end of the file, stray `}` at the top level; Twig: like `looseTags`); samples "Missing tags (while typing)"
  and "Twig: missing tags". Samples whose name starts with "JavaScript" (under "JavaScript") use `tokenizeJs` and the
  PHP parser with the flag `JS` set (mimicking `JsBlocks`: arrow functions and methods via `jsFunction`, identifiers
  as variables, `!a.b` negated, no braced-namespace rule; no regex literals, no destructuring assignments).
  Sample "JavaScript: nested closures" (2026-12-12): callbacks in callbacks, functions returning functions, a
  module wrapped in a function, promise chains, up to five levels.
  Samples "JavaScript: nested classes" (class as static field, class in a method, mixin) and setting
  "Class arcs (vs functions)" / "Class arcs: opacity" (defaults = the plugin's), the class background (`paintClassBackgrounds`,
  `findDocs`; color "Class background" per theme, setting "Class background"). Color settings show a hex field.
  Horizontal scrolling (2026-12-11): the canvas shows only the visible part (sticky in a content-wide `#inner`,
  native scrollbar); text area shifted by the scroll position, gutter fixed; the resize handle right of the editor
  makes the view narrow enough to scroll. Setting "Horizontal scrolling: arcs in the gutter": `stay` (what the plugin
  does now: the gutter painter draws at a fixed offset, so the gutter part of the arcs stays while the text-area part
  scrolls away), `scroll away` (the whole curves shifted in the gutter too, so the text-area part that scrolled out
  is redrawn in the gutter: the arcs move as one picture; clipped at the left edge of the arcs' area) or `re-fit to
  the visible area` (curves laid out in screen coordinates as if the hidden columns didn't exist: tag targets shifted
  left by the scroll, not past the text area's left edge; `curveShift` in `render`). User (2026-12-11): `scroll away`
  looks funny (arcs move into the gutter while their code disappears), `stay` is maybe still the best; `re-fit` only
  to look at, probably not for the plugin. Not decided.
  Multi-line parameter lists and conditions (2026-12-11; the heart is in the plugin, see its section): sample "Multi-line
  parameters and conditions", setting "Multi-line parameter list / condition" (functions, if / elseif, while / for /
  foreach): `one arc` (default, what the plugin does), `own arc + joint` (the head, keyword through `(`, and the body,
  `)` through `{`, are drawn as two arcs joined like `} else {`) or `own arcs meeting at 90° (heart)` (with `)` and
  `{` on one line: both arcs cut where their circles cross, each arriving at 45°, so they form a sideways heart whose
  point stays left of the code). Only drawing: the branch stays one branch (`tag.head` from `parse`; `drawCurves`
  draws each tag with a head as two parts, `vk` maps them to the real branch, both parts in its state), so
  exclusion / inference are unchanged; `(` and `)` join the matching highlights. No split when the body is on the `)`
  line (`) {}`). `heartX` / `shapeHeart` in `drawCurves`.
  Switch / match rethought (user idea 2026-12-13; user decision 2026-12-13: the per-case fan is the new default, not
  yet in the plugin): section "Switch / match", setting "Arcs": `one arc per case / arm, from switch / match`
  (default) or `one arc per case group / arm` (what the plugin does now): one dotted arc from the keyword's line to every case line (two labels on one line share one) or to every
  arm's first value. "One arc per case: shape": `overlapping arcs (shared trunk)` (default; the user's intent: every arc
  its own shape with the same nesting limit, so short ones are half circles and long ones share the top turn and
  the vertical line, drawn over each other: red / grey, then blue, then green on top, so a shared part is green if
  one of its arcs is, else blue if one is; tried first and rejected: one vertical trunk with branch-offs, all turns got the tiny radius of the first case)
  or `nested arcs` (all start at one point, last case outermost; squeezed when room is short).
  Only each arc's last turn (into its case; a half circle: its lower quarter) is conditional (dotted, the case's
  state); the start, top turn and vertical part are neutral like try / finally (non-conditional style, the switch's
  state; user decision), stroked as one path so overlaps don't add up, the outer arc too.
  Setting "One arc per case: the turn into the case" (user idea 2026-12-13, to compare; the transition from the thin
  line to the dots looked awkward): `dots (as conditional arcs)` or a solid line that starts like the neutral part
  (its width, opacity and the switch's color) and grows towards the case: `line growing thicker`, `… stronger` or `…
  thicker and stronger` (default, user decision 2026-12-14; to the dots' width / full opacity / the case's color,
  mixed along the way; `growLine`). It makes them look unlike if / else arcs, which may be fine: the cases don't wrap
  the conditional code. A match arm's S then continues as a solid line with the width and opacity the growing line
  ends with (`growEnds`). Where the turn leaves the shared vertical line (which goes on for longer arcs), the two
  strokes overlap for a few px and their opacities would add up (40% + 40% looks like 64%: the start looked stronger
  than the vertical line); there the growing line only adds the opacity that is missing (`trunkX` in `growLine`).
  Greying in case groups (user, 2026-12-14; it was: an excluded group's content greyed from its tag on, so its first
  case stayed black but further cases of the group, e.g. `case 'archived':` after a fall-through, were greyed with the
  code, since only the first case is the group's tag; the plugin does the same): setting "Greying out the cases of an
  excluded group" (`caseGrey`), for all drawings, also match arms with values on several lines: `cases never greyed,
  only the code between them` or `a case greyed when excluded (red), the code under it unless reached by falling
  through` (default, user decision 2026-12-14) (per case: its label greyed when its own state is excluded, also a
  group's first or only case; the code after case j greyed only when cases 0…j all are, so in the caret's group the
  code above the caret's case is greyed when the caret is on a later case's label).
  An excluded group's greyed content includes its `break;` / `return ...;` (user, 2026-12-14; it was left black,
  because the terminating statement is part of the next group's tag; `termEnd` on that tag). In the plugin too
  (`ArcsBlock.branchEnds`, 0.3.0). Likewise an arm's comma. Match arms (user,
  2026-12-14; `=>` was greyed in arms with values on several lines but not in one-line arms): the values are no code,
  only the result after `=>` is; a value line's greyed label runs on to the next value line, the last one through
  `=>`. So `cases never greyed`: values and `=>` stay, the result and its comma are greyed; `a case greyed when
  excluded`: an excluded value line is greyed with its comma; `=>` stays black while any value or the result can be
  reached (user), so it is greyed with the result, only when the whole arm is excluded.
  Rivers, tried and kept for comparison (not chosen): "Arcs" option `one arc per case / arm, flowing into rivers`
  (user idea 2026-12-13), model (user design,
  2026-12-13): per switch case group (fall-through) a virtual arc from its first `case` to its unconditional
  terminator (break / continue / return / throw / exit / die as a direct statement; the last group: its last
  statement), shaped like any arc (top turn, vertical part at `riverPos` 0.5 of the room between the fan's vertical
  line and the case keywords, bottom turn into the end line). The river = that arc from the first inflow on. Each
  case's inflow is a 90° counter turn that starts on the case line and ends tangent to the virtual arc at a point Q
  (rotated with the arc where Q is in its top turn); its radius follows from Q, (Q.y − case line) / (sin φ − cos φ),
  so it is small in the river's top turn (the first case right after `switch`: all parts below a line, user idea
  2026-12-13) and grows along the arc up to `riverInR` (16px; later cases: the S-curve). Of the Q the fan arc can
  reach, the one where min(inflow radius, fan's lower turn radius) is largest. The fan arcs flow left around the
  rivers and end at the angle the inflow needs (their lower turn), upper turn and vertical part sized to fit the
  height. If nothing fits: the river closer to the code (position 0.65, 0.8, 0.9). The end turn starts only below the last inflow, radius
  as large as the room allows. No outflows for break / return inside an if etc. (user decision: they crossed the if's
  arc). States like the old case-group arcs (group state, segments of the caret's group from `b.detail`). Blocks
  inside a group keep right of its river (so a river further left gives them room).
  Match: an arm whose values span several lines gets the same from its first value to the `=>` line (river at most a
  line left of the values, turns of a line at most; no children expected); arms on one line: a plain arc.
  Earlier tries (2026-12-13): river 8px left of the case keywords with 14px turns (too close to the code; children
  squeezed); arcs ending horizontal on the case line with an S-curve inflow, the river at a fixed x (the first case's
  arc had too big an upper radius and didn't connect, and its little room forced the river close to the code); 45°
  crossing of the case line with and without a straight part (looked bad / like jitter).
  Code: `riverGeom`, `riverShape`, `drawRivers` (next to `drawFan`).
  The radius limit (`radiusLimit`) applies to the fan, and blocks inside a case group get the radius of the arc
  passing them.
  States from the inner block (groups = detected fall-through): other groups red; in the caret's group: on a label
  that case green, the rest red; in the content after case j: later cases red, cases up to j blue (green if j is
  the group's first). "One arc per case: outer arc": the outer arc (thin line to `}`) as the fan's outermost arc,
  or none. A multi-line head (`switch (` … `)`): own arc to the `)` line, always joined to the case arcs by a
  counter arc (user, 2026-12-13; first: a heart where `) {`). The case arcs always start in the middle of the `{`
  line, where the counter arc ends; it starts at the `)` line, or where `) {` share a line, one full line above (above
  the `)`, user), less if the head's own arc would get under a line of height, at least half a line above. The head's
  own arc has the same radius in its upper and lower turn (user): its lower turn meets the counter arc tangentially
  wherever that is, so the joint may be diagonal (circles bending opposite ways: center distance = sum of the radii);
  the radius is the largest that the nesting limit and the height allow, by bisection; fallback: the horizontal joint.
  Match arms whose values span several lines (`one arc per case`, not with rivers; user 2026-12-13): the arm's arc ends
  at its first value, then an inverse S down to the `=>` line, the head's shape flipped vertically (counter arc from
  the first value line, diagonal tangential joint, an arc bulging left with one radius ending right at the `=>`
  line's text, no horizontal piece (user); its center is then right of the counter arc's, so the joint is on the
  drawn left half of its upper turn: centered at the arcs' common end x, left of the counter arc, it was on the right
  half and the arcs didn't join; `armS` in `drawFan`). After a head's counter arc, the case arcs start at its end
  and their lower turn ends at the switch's x as without a head (the connector covers the cases' indentation), so
  the lower turn may be bigger than the upper one (user); the upper turn keeps at least the counter arc's radius (at
  most half the height): with one line of height it was otherwise squeezed to ~4px next to the counter arc's 9px,
  which looked like a corner; then a horizontal piece leads on (`fromCounter`). The outer arc's connector to `}`
  starts where its arc ends (it was missing after a counter arc). Code: `b.fan` (states, in `render`), `drawFan` in `drawCurves`; sample
  "Switch and match".
  Screenshots without a desktop browser: `npm i playwright` +
  `npx playwright install --with-deps chromium` in a scratch directory, then load the file and screenshot `#c`. Settings "Joint" compare the `}`/`else` variants. Adapted from Twig Arcs' prototype
  (which also holds the rejected Twig-era variants: gutter columns, directional connectors, ...). Not part of the
  build. Quick parser check without a browser: stub `document`/`localStorage` and run the script with Node.
