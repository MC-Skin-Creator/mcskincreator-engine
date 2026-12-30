/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import fr.clixmods.mcsc.engine.ColorKey;
import fr.clixmods.mcsc.engine.Colors;
import fr.clixmods.mcsc.engine.Composition;
import fr.clixmods.mcsc.engine.Model;
import fr.clixmods.mcsc.engine.Preset;
import fr.clixmods.mcsc.engine.PresetLayer;
import fr.clixmods.mcsc.engine.PresetSource;

/**
 * A made-up catalogue, small enough to be read: a few people, a horned beast and
 * their clothes, drawn as plain boxes. The real one never enters this repository.
 *
 * <p>An id ends with the character or the outfit it was made for, "eyes-ann", so a
 * test can tell where each layer of a draw comes from. Every item but the eyes and
 * the mouths has a twin in the style {@link #FLAT}.
 */
final class Closet implements PresetSource {

    static final String FLAT = "flat";

    final List<Ensemble> characters = new ArrayList<>();
    final List<Ensemble> outfits = new ArrayList<>();
    final Map<String, Integer> reads = new HashMap<>();

    private final Map<String, Preset> presets = new HashMap<>();
    private final Map<String, int[]> pixels = new HashMap<>();

    /** three people, a beast and six outfits, one of which hides the eyes under its helmet */
    static Closet full() {
        Closet c = new Closet();
        c.person("ann", "#e0ac86", "#5c3a22", false);
        c.person("bob", "#8d5a3a", "#1d1714", false);
        c.person("cid", "#f0c8a8", "#c98f4a", false);
        c.beast("imp", "#4a8a4c");
        c.outfit("red", "#a3452c", "#3f7fc0", false);
        c.outfit("green", "#2f7d3a", "#6b4a2f", false);
        c.outfit("blue", "#1f4e99", "#4b5a5c", false);
        c.outfit("knight", "#7d63a8", "#8f96a5", true);
        c.outfit("mage", "#8e1f33", "#26232b", true);
        c.outfit("guard", "#0f5c4c", "#4a3228", true,
                c.item("hat", "hat-guard", "#0f5c4c", "main", new Paint().rect("head", "front", "over", 0, 0, 8, 6, "#0f5c4c")));
        return c;
    }

    RandomSkins skins() {
        return new RandomSkins(this, characters, outfits);
    }

    void person(String who, String tone, String hair, boolean creature) {
        character(who, creature, List.of(
                item("skin", "skin-" + who, tone, "tone", new Paint().body(tone)),
                item("eyes", "eyes-" + who, "#ffffff", "iris", eyes()),
                item("mouth", "mouth-" + who, "#8a4a3a", "lips", new Paint().rect("head", "front", "base", 3, 6, 2, 1, "#8a4a3a")),
                item("hair", "hair-" + who, hair, "hair", new Paint().rect("head", "front", "base", 0, 0, 8, 2, hair)
                        .rect("head", "back", "base", 0, 0, 8, 8, hair))));
    }

    /** a skin no person has, horns above the eyes and a tail */
    void beast(String who, String tone) {
        character(who, false, List.of(
                item("skin", "skin-" + who, tone, "tone", new Paint().body(tone)),
                item("eyes", "eyes-" + who, "#ffffff", "iris", eyes()),
                item("headacc", "horns-" + who, "#d8c8a0", "main", new Paint().rect("head", "front", "over", 0, 0, 2, 2, "#d8c8a0")
                        .rect("head", "front", "over", 6, 0, 2, 2, "#d8c8a0")),
                item("back", "tail-" + who, tone, "main", new Paint().rect("body", "back", "over", 3, 8, 2, 4, tone))));
    }

    void character(String id, boolean creature, List<PresetLayer> layers) {
        add(characters, id, creature, layers);
    }

    /** a top, trousers and shoes; ornate, their shades change at every texel */
    void outfit(String id, String top, String trousers, boolean ornate, PresetLayer... more) {
        List<PresetLayer> layers = new ArrayList<>(List.of(
                item("pant", "pant-" + id, trousers, "main", new Paint().box("legR", 0, 10, trousers, ornate).box("legL", 0, 10, trousers, ornate)),
                item("shoe", "shoe-" + id, "#33302e", "main", new Paint().box("legR", 10, 2, "#33302e", false).box("legL", 10, 2, "#33302e", false)),
                item("top", "top-" + id, top, "main", new Paint().box("body", 0, 12, top, ornate).box("armR", 0, 5, top, ornate).box("armL", 0, 5, top, ornate))));
        layers.addAll(List.of(more));
        add(outfits, id, false, layers);
    }

    private void add(List<Ensemble> to, String id, boolean creature, List<PresetLayer> layers) {
        to.add(new Ensemble(id, RandomSkins.CLASSIC, creature, layers));
        to.add(new Ensemble(id + "-fl", FLAT, creature, layers.stream().map(this::twin).toList()));
    }

    private PresetLayer twin(PresetLayer l) {
        if ("eyes".equals(l.cat()) || "mouth".equals(l.cat())) {
            return l;
        }
        Preset own = presets.get(l.cat() + "/" + l.id());
        return put(new Preset(l.cat(), l.id() + "-fl", own.colors(), false, null, null), pixels.get(l.cat() + "/" + l.id()));
    }

    PresetLayer item(String cat, String id, String color, String key, Paint paint) {
        return put(new Preset(cat, id, List.of(new ColorKey(key, color)), false, null, null), paint.rgba);
    }

    private PresetLayer put(Preset preset, int[] rgba) {
        presets.put(preset.cat() + "/" + preset.id(), preset);
        pixels.put(preset.cat() + "/" + preset.id(), rgba);
        return new PresetLayer(preset.cat(), preset.id(), Map.of(), true, 1, null);
    }

    private static Paint eyes() {
        return new Paint().rect("head", "front", "base", 1, 4, 2, 1, "#ffffff").rect("head", "front", "base", 5, 4, 2, 1, "#ffffff");
    }

    @Override
    public Optional<Preset> preset(String cat, String id) {
        return Optional.ofNullable(presets.get(cat + "/" + id));
    }

    @Override
    public Optional<int[]> pixels(Preset preset, boolean slim) {
        String key = preset.cat() + "/" + preset.id();
        synchronized (reads) {
            reads.merge(key, 1, Integer::sum);
        }
        return Optional.ofNullable(pixels.get(key));
    }

    /** a 64x64 buffer drawn face by face */
    static final class Paint {

        final int[] rgba = new int[Composition.BYTES];

        Paint rect(String part, String face, String layer, int x, int y, int w, int h, String color) {
            return rect(part, face, layer, x, y, w, h, color, false);
        }

        private Paint rect(String part, String face, String layer, int x, int y, int w, int h, String color, boolean ornate) {
            Model.Rect r = Model.faceRect(part, face, layer, false);
            int[] c = Colors.parse(color);
            for (int j = y; j < y + h; j++) {
                for (int i = x; i < x + w; i++) {
                    int[] shade = Colors.hsl(c[0], c[1], c[2], 255, 0, 1, !ornate ? 0 : (i + j) % 2 == 0 ? 0.06 : -0.06);
                    System.arraycopy(shade, 0, rgba, ((r.y() + j) * Model.SIZE + r.x() + i) * 4, 4);
                }
            }
            return this;
        }

        /** some rows of a part, on its four sides */
        Paint box(String part, int y, int h, String color, boolean ornate) {
            for (String face : List.of("front", "right", "left", "back")) {
                rect(part, face, "base", 0, y, Model.faceRect(part, face, "base", false).w(), h, color, ornate);
            }
            return this;
        }

        Paint body(String color) {
            Model.PART_IDS.forEach(p -> box(p, 0, Model.faceRect(p, "front", "base", false).h(), color, false));
            return this;
        }
    }
}
