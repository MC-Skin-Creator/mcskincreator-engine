/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import fr.clixmods.mcsc.engine.Composition;
import fr.clixmods.mcsc.engine.PresetLayer;
import fr.clixmods.mcsc.engine.random.Wardrobe.Piece;

/**
 * A piece that was drawn, and what the draw changes to its colours. A piece with
 * a colour key is painted through it: that is the swatch the user finds in the
 * inspector, and the only way to give a grey a colour. The others can only have
 * their hue turned.
 */
final class Draft {

    /** the key that carries a piece's colour, in the order it is looked for */
    private static final List<String> BODY = List.of("main", "cloth", "cap", "wing", "shell", "hair", "brow", "tone", "ear", "fur", "accent");
    /** what underlines: trims, bands, patterns. Metal, leather, wood or bone keep their own */
    private static final Set<String> TRIM = Set.of("accent", "trim", "stripe", "pattern", "line", "mark", "panel", "band", "ribbon",
            "cuff", "lace", "cord", "patch", "tip", "fluff");

    final Piece piece;
    final Map<String, String> colors = new LinkedHashMap<>();
    int hue;
    double sat = 1;
    double lum;

    Draft(Piece piece) {
        this.piece = piece;
    }

    String cat() {
        return piece.cat();
    }

    /** the layer it becomes in a style: the ensemble's own colours, then the draw's */
    PresetLayer layer(String style) {
        PresetLayer from = piece.in(style);
        Map<String, String> all = new LinkedHashMap<>(from.colors());
        all.putAll(colors);
        return new PresetLayer(from.cat(), from.id(), all, true, 1, new Composition.Adjustments(hue, sat, lum));
    }

    /** the key to paint, or null when the piece has none */
    String key() {
        return BODY.stream().filter(piece.keys()::containsKey).findFirst().orElse(null);
    }

    /** the colour it is seen in: its key's, or else the mean of its texels */
    Tint tint() {
        String key = key();
        return key == null ? piece.look().tint() : piece.keys().get(key);
    }

    /**
     * Can it be given another colour? Not when its only key does not say what is
     * seen: a black belt with a gold buckle would turn as a whole, buckle
     * included. Not a motley piece either, whose hues would each turn their own way.
     */
    boolean paintable() {
        Look look = piece.look();
        if (piece.keys().size() > 1 && key() != null) {
            return true;
        }
        if (look.chroma() > 0.1 && look.unity() < 0.7) {
            return false;
        }
        if (key() == null) {
            return look.dyeable();
        }
        Tint own = tint();
        return own.chroma() < 0.1 ? look.chroma() < own.chroma() + 0.05 : look.chroma() < 0.1 || Look.hueGap(own.hue(), look.hue()) <= 35;
    }

    /**
     * Gives it a colour, and another to its trims. The lightness only moves as far
     * from its own as its shading can take: past that the shades are crushed into
     * black or white, and the drawing is gone.
     */
    void paint(Tint want, Tint trim) {
        if (!paintable()) {
            return;
        }
        Tint from = tint();
        Tint to = reach(from, want);
        String key = key();
        if (key == null) {
            hue = (int) Math.round((to.hue() - from.hue() + 540) % 360 - 180);
            sat = Math.round(Math.min(1.5, to.sat() / from.sat()) * 100) / 100.0;
            lum = Math.round((to.light() - from.light()) * 100) / 100.0;
            return;
        }
        colors.put(key, to.hex());
        if (trim != null) {
            piece.keys().forEach((k, own) -> {
                if (!k.equals(key) && TRIM.contains(k)) {
                    colors.put(k, reach(own, trim).hex());
                }
            });
        }
    }

    private Tint reach(Tint from, Tint want) {
        double room = piece.look().spread() < 0.12 ? 0.5 : 0.24;
        // a near-grey only carries a hint of colour: forced, its least grey texels would scream
        double strength = from.sat() > 0.02 ? Math.min(want.sat(), from.sat() * 2.5) : want.sat();
        return want.with(strength, Tint.clamp(want.light(), from.light() - room, from.light() + room));
    }

    /** the same hue, less vivid */
    void soften(double by) {
        if (key() == null) {
            sat = Math.round(sat * by * 100) / 100.0;
        }
        colors.replaceAll((k, hex) -> {
            Tint t = Tint.of(hex);
            return t.with(t.sat() * by, t.light()).hex();
        });
    }

    /** gives the piece its own colours back */
    void wash() {
        colors.clear();
        hue = 0;
        sat = 1;
        lum = 0;
    }
}
