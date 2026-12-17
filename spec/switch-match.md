# Switch and match

The fan (one arc per case / arm), the per-group drawing, greying of cases.

## Switch / match as one arc per case (in the plugin, 2026-12-14)

The prototype's fan (see "Switch / match rethought" in prototype.md), default of the setting "Switch and
Match" (`CodeBlockArcsSettings.switchArcs`: `cases` / `groups`; the second is the drawing with one arc per case group
/ arm, `caseJoints` its sub-option; one of them may be removed after trying the fan in the IDE). Adapters mark the
outer block of a switch / match with `ArcsBlock.withCases(SWITCH / MATCH)`; its inner block (`caseGroups`, directly
inside) is then not drawn itself: `CodeBlockArcsHighlighter.fan` draws both, called from `curves()` for the outer
block, and sets the inner block's per-group lefts / radii for the blocks inside (the arc to the next group's first
case, or the outer arc). Ends: switch: every label line (`openLines`, or the group's tag line); match: each arm's
first value. Overlapping arcs, all with the same nesting limit (`outline` per end). Neutral parts: one PLAIN path
(the outer block's state). The turn into each case: `Line.GROW` (`paintGrowing`: per flattened segment, width
PLAIN_LINE → DOT / DOT_ACTIVE, opacity PLAIN_ALPHA(_ACTIVE) → 1, color from `Curve.from` to the case's; where it
still runs on a longer arc's vertical line, `Curve.trunkX`, only the missing opacity). States: the group's state;
in the caret's group with several label lines `Detail.opens`; match: the arm's. A head over several lines
(`switch (` … `)`): adapters report it as the outer block's `Head`; `buildModel` keeps it as `Block.fanHead` (always,
not with `headArcs`; `Block.heads` stays null, so the per-group drawing has no head arc); `fan` draws the head's arc
and its counter arc (`headFits` / `headCenterY`: same radius in both turns, diagonal tangential joint) and starts the
case arcs after it (`fromCounter`). Tests: `CodeBlockArcsFanTest` (`CodeBlockArcsHighlighterTest` pins `groups`);
render: `CodeBlockArcsRenderTest.testRenderSwitch` / `testRenderSwitchHeads` (one file per test method: the fixture
reuses the editor, whose painters keep the first file's state). A match arm with values on several lines:
`armS` (the inverse S from the first value to the last value's line, record `ArmS`; `armFits`), the arm's arc ends
at its counter arc; drawn as `Line.GROWN` (solid, the growing line's end width and full opacity, the arm's color);
`testRenderMatch`. Greying of cases (both drawings): setting `CodeBlockArcsSettings.caseGrey` (`excluded`, default /
`never`), `excludedText` / `caseText` (per label line of a group / arm; a match's values are labels, "=>" goes with
the result); adapters report where a group's content ends (`ArcsBlock.branchEnds`: after its `break;` /
`return ...;`, or an arm's comma), so that is greyed too; test hook `describeGreyed`.

## Plan for porting the fan from the prototype (done)

**Plan for porting the switch / match fan to the plugin** (user decisions 2026-12-14; all done 2026-12-14, see
"Switch / match as one arc per case"; tried in the IDE 2026-12-15: fine):
1. Done (2026-12-14, `CodeBlockArcsShapesTest`): the two geometry fixes from the prototype: `outlineMulti` without the one-line cap (radius = half
   the room below the last opening; long groups get big curves, a visible difference, intended) and the `outlineXY`
   guard (ends further apart than the height: the turns share the height, a horizontal piece covers the rest).
2. Done: both drawings, chosen by a setting (radio buttons, each with a line on what it does): one arc per case / arm
   (the fan, default) and one arc per case group / arm (the current drawing; `caseJoints` stays as its sub-option).
   One of them may be removed later, after trying the fan in the IDE; say so in AGENTS.md.
3. Done: the fan without sub-settings: overlapping arcs (shared trunk), always the thin outer arc to `}`. The turn into
   each case is a solid line "growing thicker and stronger": from the neutral parts' style (`Line.PLAIN`: 1px, 30%,
   40% with the caret inside; the switch's color) to the dots' width (1.5 / 2.5px), full opacity and the case's
   color; where it leaves the shared vertical line, it only adds the missing opacity. States as in the prototype.
4. Done: multi-line heads: with the fan always an own head arc + counter arc (not controlled by `headArcs`); the per-group
   drawing keeps its heads as now. Maybe later: the S curve instead of the heart for functions / conditions too
   (check a parameter list much longer than the body, and a body that is just `{}`).
5. Done: match arms with values on several lines: always the inverse S, also with only two value lines; it continues
   with the growing line's end width / opacity.
6. Done: PHP (switch, match) and JavaScript / TypeScript (switch), same rules; the setting is shared by all languages.
7. Not ported: rivers, side rivers, one arc per case to the group's end (prototype only).
8. Tests with fixtures covering the prototype's "Switch and match" sample (also in the untracked
   `examples/php/switch-and-match.php`); change notes in the unreleased 0.3.0 entry.
9. Done: greying in case groups / match arms (prototype setting `caseGrey`): both modes as a setting (radio buttons), for
   both drawings; default: a case / match value greyed when excluded, the code under it unless reached by falling
   through, `=>` greyed only with the result. Also fix: an excluded group's `break;` /
   `return ...;` and an arm's comma are greyed with it.
