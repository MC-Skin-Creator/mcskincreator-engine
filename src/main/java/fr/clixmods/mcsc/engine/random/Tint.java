/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.random.RandomGenerator;

import fr.clixmods.mcsc.engine.Colors;

/**
 * A colour as hue (degrees), saturation and lightness (0 to 1): the shape the
 * engine recolours in, so the one the draw reasons in.
 */
public record Tint(double hue, double sat, double light) {

    public static Tint of(String hex) {
        int[] c = Colors.parse(hex);
        double[] t = Colors.rgbToHsl(c[0], c[1], c[2]);
        return new Tint(t[0] * 360, t[1], t[2]);
    }

    /** "#rrggbb", lower case */
    public String hex() {
        int[] c = Colors.hslToRgb(hue / 360, sat, light);
        return String.format("#%02x%02x%02x", c[0], c[1], c[2]);
    }

    /** how much colour the eye gets: a saturated black or white shows none */
    public double chroma() {
        return sat * (1 - Math.abs(2 * light - 1));
    }

    Tint with(double newSat, double newLight) {
        return new Tint(hue, clamp(newSat, 0, 1), clamp(newLight, 0, 1));
    }

    /** the same within a hair's breadth: two draws of one palette do not come out identical */
    Tint jitter(RandomGenerator rng) {
        return new Tint((hue + (rng.nextDouble() - 0.5) * 16 + 360) % 360, sat, light).with(sat * (0.9 + rng.nextDouble() * 0.2),
                light + (rng.nextDouble() - 0.5) * 0.08);
    }

    /** Math.clamp is Java 21, and the jar is Java 17 */
    static double clamp(double value, double min, double max) {
        return Math.min(max, Math.max(value, min));
    }
}
