package io.github.donquixote.codeblockarcs;

import io.github.donquixote.codeblockarcs.CodeBlockArcsHighlighter.Outline;
import io.github.donquixote.codeblockarcs.CodeBlockArcsHighlighter.Piece;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Geometry of single curve outlines (no editor needed): every piece stays within the curve's height, the pieces
 * follow each other downwards, and they meet tangentially (see "Tangential joints" in spec/curve-shapes.md).
 */
public class CodeBlockArcsShapesTest {

    private static final float EPS = 0.01f;

    /** Pieces in order, each within y0..y1, each starting where the previous one ends (same point, vertical tangent). */
    private static void assertContinuous(Outline outline, float y0, float y1) {
        List<Piece> pieces = outline.pieces();
        assertEquals(y0, pieces.get(0).a(), EPS);
        assertEquals(y1, pieces.get(pieces.size() - 1).b(), EPS);
        for (int i = 0; i < pieces.size(); i++) {
            Piece p = pieces.get(i);
            assertTrue("piece " + i + " runs downwards: " + p, p.b() >= p.a() - EPS);
            if (i > 0) {
                Piece q = pieces.get(i - 1);
                assertEquals("piece " + i + " starts where piece " + (i - 1) + " ends", q.b(), p.a(), EPS);
                assertEquals("same x at the joint of pieces " + (i - 1) + " and " + i, q.xAt(q.b()), p.xAt(p.a()), EPS);
            }
        }
        // the vertical line is where the turns are vertical: at their circle's leftmost point
        for (Piece p : pieces) {
            if (p.vertical()) {
                assertEquals(outline.left(), p.x(), EPS);
            } else {
                assertEquals("a turn's leftmost point is on the vertical line", outline.left(), p.cx() - p.r(), EPS);
            }
        }
    }

    @Test
    public void testXYWithinHeight() {
        // counter arc at x 100 on top, the block's x 90 at the bottom, 40 px of height: two quarters fit
        Outline o = CodeBlockArcsHighlighter.outlineXY(100, 0, 90, 40, 0);
        assertContinuous(o, 0, 40);
        assertEquals(100, CodeBlockArcsHighlighter.startX(o), EPS);
        assertEquals(90, CodeBlockArcsHighlighter.endX(o), EPS);
    }

    @Test
    public void testXYEndsFurtherApartThanTheHeight() {
        // the top end 80 px right of the bottom end with only 20 px of height: before, the top turn got a radius
        // larger than the height and the curve ran back up; now the turns share the height and the top end is
        // reached by a horizontal piece (drawn by the caller from startX to xTop)
        Outline o = CodeBlockArcsHighlighter.outlineXY(180, 0, 100, 20, 0);
        assertContinuous(o, 0, 20);
        assertEquals(100, CodeBlockArcsHighlighter.endX(o), EPS);
        assertTrue(CodeBlockArcsHighlighter.startX(o) < 180);
        for (Piece p : o.pieces()) {
            assertTrue("radius within the height: " + p, p.r() <= 20 + EPS);
        }
        // and mirrored: the bottom end further right
        Outline m = CodeBlockArcsHighlighter.outlineXY(100, 0, 180, 20, 0);
        assertContinuous(m, 0, 20);
        assertEquals(100, CodeBlockArcsHighlighter.startX(m), EPS);
        assertTrue(CodeBlockArcsHighlighter.endX(m) < 180);
    }

    @Test
    public void testMultiRadiusNotCappedAtOneLine() {
        // a group whose last opening is 100 px above its end, plenty of room to the left: the radius is half that
        // room (50), not one line (17); the last opening's quarter circle (radius 50, from y 100) ends where the
        // closing turn starts (y 150), so it flows into it
        Outline o = CodeBlockArcsHighlighter.outlineMulti(200, 0, 200, 200, 100, 0);
        assertContinuous(o, 0, 200);
        assertEquals(150, o.left(), EPS);
        assertEquals(150, o.pieces().get(2).a(), EPS);
        // the nesting limit still wins
        Outline limited = CodeBlockArcsHighlighter.outlineMulti(200, 0, 200, 200, 100, 180);
        assertContinuous(limited, 0, 200);
        assertEquals(180, limited.left(), EPS);
    }
}
