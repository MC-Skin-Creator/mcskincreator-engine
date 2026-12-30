/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * Three colours that go together: the one that dominates, the one beside it and
 * the one that wakes them up. It is the only part of the draw picked by hand,
 * because taste cannot be measured; it names no catalogue item.
 */
record Palette(Tint main, Tint second, Tint accent) {

    private static Palette of(String main, String second, String accent) {
        return new Palette(Tint.of(main), Tint.of(second), Tint.of(accent));
    }

    private static final List<Palette> ALL = List.of(
            of("#2f5d3a", "#6b4a2f", "#d9a441"), of("#1f4e79", "#e8e2d0", "#e8703f"), of("#a3452c", "#4a3228", "#e0a33a"),
            of("#7d63a8", "#e4dcea", "#e0b24a"), of("#3b2a63", "#2ba3a8", "#ea6aa6"), of("#8e1f33", "#26232b", "#e9dcc5"),
            of("#d99c24", "#2b2320", "#f3ead2"), of("#57a88c", "#efece0", "#c9654f"), of("#232a4a", "#4b5a8c", "#edc85f"),
            of("#cf8296", "#6b3f52", "#f4e6df"), of("#4a2a7a", "#221b36", "#d0a63c"), of("#b98a52", "#7a4a2e", "#3a8a8a"),
            of("#8fbdd8", "#eef3f6", "#35507a"), of("#c23b1e", "#2a1c1e", "#f0a040"), of("#82985a", "#ece5cf", "#5a4636"),
            of("#22304f", "#b5322e", "#f2ead8"), of("#d96a52", "#2f5f6f", "#f2d6b4"), of("#8a5a3c", "#4f7ea3", "#ead9b8"),
            of("#0f5c4c", "#1b2426", "#d4af37"), of("#3a2d4f", "#6a4c93", "#9ccf3c"), of("#ddd6ca", "#8f96a5", "#b3475a"),
            of("#5a2a4f", "#c8932c", "#efe3d0"), of("#5b6b7a", "#2a3038", "#e0803a"), of("#e09650", "#a8425a", "#4d2a4a"),
            of("#24242b", "#4a4a55", "#cf2f4a"), of("#26262c", "#ded9d0", "#38a99a"), of("#e08aae", "#74b7d6", "#fbeccb"),
            of("#3d6fa8", "#d9b98a", "#a83a32"), of("#6d7f4e", "#3c4a5c", "#d98a3c"), of("#a86a9a", "#3f5a52", "#ecd9a0"));

    static final List<Tint> HAIR = tints("#1d1714", "#3b2518", "#5c3a22", "#7d4f2c", "#9c5a2a", "#b5532a", "#c98f4a", "#e0bd78",
            "#ece0c4", "#9a9a9e", "#6e2a20");
    static final List<Tint> EYES = tints("#5b3a22", "#3f7fc0", "#4a8a4c", "#8a6a34", "#6f8796", "#b5832e", "#2f9a96", "#7a5ab0");
    /** the skin of an elf, a demon, a goblin or a ghost */
    static final List<Tint> UNREAL = tints("#7fa86a", "#7f9fc4", "#a58ac0", "#b5534a", "#8fb8ae", "#a9adb8");

    private static List<Tint> tints(String... hex) {
        return List.of(hex).stream().map(Tint::of).toList();
    }

    /**
     * A palette at random, give or take a hair; one time in three the second
     * colour takes over from the first. Around a piece that cannot be painted, a
     * palette its hue already belongs to.
     */
    static Palette draw(RandomGenerator rng, Look anchor) {
        List<Palette> near = ALL.stream().filter(p -> anchor == null || Stream.of(p.main, p.second, p.accent)
                .anyMatch(t -> t.chroma() > 0.15 && Look.hueGap(t.hue(), anchor.hue()) <= 20)).toList();
        List<Palette> from = near.isEmpty() ? ALL : near;
        Palette p = from.get(rng.nextInt(from.size()));
        Palette q = rng.nextInt(3) == 0 ? new Palette(p.second, p.main, p.accent) : p;
        return new Palette(q.main.jitter(rng), q.second.jitter(rng), q.accent.jitter(rng));
    }
}
