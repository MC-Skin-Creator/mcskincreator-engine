/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.List;

import fr.clixmods.mcsc.engine.Colors;
import fr.clixmods.mcsc.engine.Model;

/**
 * What is seen of a layer or a stack, measured on its texels: what colour, with
 * how much grain, and how much of the character it covers. It is all the draw
 * knows of an item - no name, no label to keep up to date: an item added
 * tomorrow is measured like the others.
 *
 * <p>A texel is "seen" on the outer layer when it is opaque there, on the base
 * layer otherwise. The top and bottom of the boxes do not count.
 *
 * @param hue       mean hue in degrees, each texel weighing its own colour (a grey has no vote)
 * @param chroma    mean colour, from 0 (grey, black, white) to 1
 * @param unity     from 1, a single hue, down to 0, the rainbow
 * @param vivid     share of the texels in a near-pure colour
 * @param lightness mean lightness, 0 to 1
 * @param spread    standard deviation of the lightness: a flat colour is at 0
 * @param grain     mean gap in lightness between neighbours: what tells a plain T-shirt from ornate armour
 * @param torso     share of the torso covered
 * @param legs      share of the legs covered, the barer of the two
 * @param texels    number of texels seen
 * @param faceBase  which of the 64 texels of the face the base layer covers, one bit each
 * @param faceOver  the same on the outer layer
 */
public record Look(double hue, double chroma, double unity, double vivid, double lightness, double spread, double grain,
            double torso, double legs, int texels, long faceBase, long faceOver) {

    private static final List<String> SIDES = List.of("front", "right", "left", "back");

    /** past this, a texel screams */
    private static final double PURE = 0.65;

    /** measures an RGBA buffer of {@link fr.clixmods.mcsc.engine.Composition#BYTES} values */
    public static Look of(int[] rgba) {
        double x = 0, y = 0, chroma = 0, sum = 0, squares = 0, steps = 0;
        int n = 0, pairs = 0, pure = 0;
        double torso = 0, legs = 1;
        for (String part : Model.PART_IDS) {
            int seen = 0, total = 0;
            for (String face : SIDES) {
                Model.Rect base = Model.faceRect(part, face, "base", false);
                Model.Rect over = Model.faceRect(part, face, "over", false);
                for (int j = 0; j < base.h(); j++) {
                    double before = -1;
                    for (int i = 0; i < base.w(); i++) {
                        total++;
                        int p = at(over, i, j);
                        if (!opaque(rgba, p)) {
                            p = at(base, i, j);
                        }
                        if (!opaque(rgba, p)) {
                            before = -1;
                            continue;
                        }
                        seen++;
                        double[] c = Colors.rgbToHsl(rgba[p], rgba[p + 1], rgba[p + 2]);
                        double strength = c[1] * (1 - Math.abs(2 * c[2] - 1));
                        x += Math.cos(c[0] * 2 * Math.PI) * strength;
                        y += Math.sin(c[0] * 2 * Math.PI) * strength;
                        chroma += strength;
                        pure += strength > PURE ? 1 : 0;
                        sum += c[2];
                        squares += c[2] * c[2];
                        n++;
                        if (before >= 0) {
                            steps += Math.abs(c[2] - before);
                            pairs++;
                        }
                        before = c[2];
                    }
                }
            }
            double covered = (double) seen / total;
            if ("body".equals(part)) {
                torso = covered;
            } else if (part.startsWith("leg")) {
                legs = Math.min(legs, covered);
            }
        }
        double mean = n == 0 ? 0 : sum / n;
        return new Look((Math.toDegrees(Math.atan2(y, x)) + 360) % 360, n == 0 ? 0 : chroma / n,
                chroma == 0 ? 1 : Math.hypot(x, y) / chroma, n == 0 ? 0 : (double) pure / n, mean,
                n == 0 ? 0 : Math.sqrt(Math.max(0, squares / n - mean * mean)), pairs == 0 ? 0 : steps / pairs,
                torso, legs, n, face(rgba, "base"), face(rgba, "over"));
    }

    private static int at(Model.Rect r, int i, int j) {
        return ((r.y() + j) * Model.SIZE + r.x() + i) * 4;
    }

    private static boolean opaque(int[] rgba, int p) {
        return rgba[p + 3] >= 128;
    }

    private static long face(int[] rgba, String layer) {
        Model.Rect r = Model.faceRect("head", "front", layer, false);
        long bits = 0;
        for (int i = 0; i < 64; i++) {
            if (opaque(rgba, at(r, i % 8, i / 8))) {
                bits |= 1L << i;
            }
        }
        return bits;
    }

    /** how many texels of the face it takes, out of 64 */
    int faceTexels() {
        return Long.bitCount(faceBase | faceOver);
    }

    /** sits on the top of the face and along its edges, clear of the line of the eyes */
    boolean crowns() {
        long middle = 0, low = -1L << 32;
        for (int y = 1; y < 8; y++) {
            middle |= 0b00011000L << (8 * y);
        }
        long mine = faceBase | faceOver;
        return (mine & (middle | low & ~(0x8181818181818181L))) == 0;
    }

    /** the share of what it takes of the face that disappears under layers stacked above */
    public double hiddenBy(List<Look> above) {
        long base = 0, over = 0;
        for (Look l : above) {
            base |= l.faceBase;
            over |= l.faceOver;
        }
        long mine = faceBase | faceOver;
        long covered = (over & mine) | (base & faceBase & ~faceOver);
        return mine == 0 ? 0 : (double) Long.bitCount(covered) / Long.bitCount(mine);
    }

    /** the angle between two hues, 0 to 180 */
    static double hueGap(double a, double b) {
        double d = Math.abs(a - b) % 360;
        return d > 180 ? 360 - d : d;
    }

    private boolean leather() {
        return hue >= 8 && hue <= 48 && lightness < 0.5 && chroma < 0.3;
    }

    /** what goes with everything: grey, black, white, leather and wood, the blue of jeans */
    boolean neutral() {
        return chroma < 0.12 || leather() || (hue >= 200 && hue <= 255 && lightness < 0.6 && chroma < 0.5);
    }

    /** a cloth that can be dyed: not a grey, nor a leather, which would come out green or purple */
    boolean dyeable() {
        return chroma >= 0.14 && !leather();
    }

    /** whether the two can be worn together: one is neutral, or their hues touch */
    boolean goesWith(Look other) {
        if (neutral()) {
            return true;
        }
        return other.neutral() ? chroma < 0.4 : chroma < 0.6 && hueGap(hue, other.hue) <= 30;
    }

    /** a plain cloth the colour of that skin: the character would look naked */
    public boolean looksBareOn(Tint skin) {
        boolean sameHue = chroma < 0.1 && skin.chroma() < 0.1 || hueGap(hue, skin.hue()) <= 18;
        return texels > 0 && spread < 0.12 && sameHue
                && Math.abs(chroma - skin.chroma()) <= 0.25 && Math.abs(lightness - skin.light()) <= 0.2;
    }

    /** the mean colour, the way a colour key has one */
    public Tint tint() {
        double room = 1 - Math.abs(2 * lightness - 1);
        return new Tint(hue, room < 0.02 ? 0 : Math.min(1, chroma / room), lightness);
    }
}
