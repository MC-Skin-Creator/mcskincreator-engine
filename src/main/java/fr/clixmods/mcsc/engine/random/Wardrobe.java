/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import fr.clixmods.mcsc.engine.Composition;
import fr.clixmods.mcsc.engine.PresetLayer;
import fr.clixmods.mcsc.engine.PresetSource;
import fr.clixmods.mcsc.engine.TextureEngine;

/**
 * What the draw picks from: the catalogue's characters and outfits, taken apart
 * into faces and sets of clothes that can be crossed.
 *
 * <p>The sorting is done on the pixels ({@link Look}), so there is no list to
 * keep when the catalogue grows. Every item an ensemble names is read once here,
 * which is a thousand of them on the real catalogue: a caller builds it away
 * from whatever must not wait.
 */
final class Wardrobe {

    static final Set<String> FACE = Set.of("eyes", "mouth", "facedet");
    static final Set<String> UPPER = Set.of("top", "jacket", "arm", "back");
    static final Set<String> LOWER = Set.of("pant", "low", "shoe");
    static final Set<String> HEADWEAR = Set.of("hat", "headacc");

    /** an original, and its twins layer for layer in the other styles */
    private record Original(boolean creature, List<PresetLayer> layers, Map<String, List<PresetLayer>> twins) { }

    /** a layer of an ensemble, and the colours its keys have in it */
    record Piece(String cat, Look look, PresetLayer layer, Map<String, PresetLayer> twins, Map<String, Tint> keys) {

        String id() {
            return layer.id();
        }

        /** the layer in a style */
        PresetLayer in(String style) {
            return twins.getOrDefault(style, layer);
        }
    }

    /**
     * A whole face: the skin, and what its author put on the head, in the
     * original order. A creature also keeps its horns, its ears or its hat, and
     * on its back its wings or its tail: that is what it is known by.
     */
    record Person(Piece skin, List<Piece> head, List<Piece> tail, boolean creature) {

        List<Look> eyes() {
            return head.stream().filter(p -> "eyes".equals(p.cat())).map(Piece::look).toList();
        }

        /** the hair, which a person always has */
        Piece hair() {
            return head.stream().filter(p -> "hair".equals(p.cat())).findFirst().orElseThrow();
        }
    }

    /**
     * An outfit: its clothes bottom to top, what it puts on the head, and how it
     * looks as a whole, above the waist and below it.
     */
    record Outfit(List<Piece> clothes, List<Piece> headwear, Look look, Look upper, Look lower) {

        /** a top that does not come down as a dress: it can be given other trousers */
        boolean hasOwnTop() {
            return upper.torso() >= 0.8 && upper.legs() <= 0.26;
        }

        /** trousers that do not go up as overalls */
        boolean hasOwnBottom() {
            return lower.legs() >= 0.8 && lower.torso() <= 0.35;
        }

        /** an everyday outfit: a top, trousers, few details */
        boolean everyday() {
            return hasOwnTop() && hasOwnBottom() && look.grain() < 0.065;
        }
    }

    /**
     * What one style has to draw from; an ensemble without a twin in that style is
     * left out. A trait is what a creature has that a person has not, and can lend
     * them: ears or horns, with the tail or the wings of the same beast.
     */
    record Contents(List<Person> people, List<Person> creatures, List<Outfit> everyday, List<Outfit> elaborate,
            List<List<Piece>> traits) {

        boolean isEmpty() {
            return people.isEmpty() || everyday.isEmpty() || elaborate.isEmpty();
        }

        List<Outfit> outfits() {
            List<Outfit> all = new ArrayList<>(everyday);
            all.addAll(elaborate);
            return all;
        }

        /** what a style keeps of a classic wardrobe */
        Contents in(String style) {
            return new Contents(people.stream().filter(p -> p.skin().twins().containsKey(style)).toList(),
                    creatures.stream().filter(p -> p.skin().twins().containsKey(style)).toList(),
                    everyday.stream().filter(o -> o.clothes().get(0).twins().containsKey(style)).toList(),
                    elaborate.stream().filter(o -> o.clothes().get(0).twins().containsKey(style)).toList(),
                    traits.stream().filter(t -> t.get(0).twins().containsKey(style)).toList());
        }
    }

    private final PresetSource source;
    private final TextureEngine engine;
    private final Map<String, Contents> byStyle = new HashMap<>();

    Wardrobe(PresetSource source, List<Ensemble> characters, List<Ensemble> outfits) {
        this.source = source;
        this.engine = new TextureEngine(source);
        List<Person> people = new ArrayList<>(), creatures = new ArrayList<>();
        for (Original o : originals(characters)) {
            Person p = person(o);
            if (p != null) {
                (p.creature() ? creatures : people).add(p);
            }
        }
        List<Outfit> everyday = new ArrayList<>(), elaborate = new ArrayList<>();
        for (Original o : originals(outfits)) {
            Outfit worn = outfit(o);
            if (worn != null) {
                (worn.everyday() ? everyday : elaborate).add(worn);
            }
        }
        Contents classic = new Contents(people, creatures, everyday, elaborate,
                creatures.stream().map(Wardrobe::trait).filter(t -> !t.isEmpty()).toList());
        byStyle.put(RandomSkins.CLASSIC, classic);
        characters.forEach(c -> byStyle.computeIfAbsent(c.style(), classic::in));
    }

    /** a style's wardrobe; the classic one when the catalogue does not know that style */
    Contents contents(String style) {
        return byStyle.getOrDefault(style, byStyle.get(RandomSkins.CLASSIC));
    }

    /* ------------------------------------------------------------------ */
    /* Sorting                                                             */
    /* ------------------------------------------------------------------ */

    /** ears or horns sit on the top of the face and along its edges: a mask or a headband is neither */
    private static List<Piece> trait(Person p) {
        List<Piece> ears = p.head().stream().filter(x -> "headacc".equals(x.cat()))
                .filter(x -> x.look().faceTexels() > 0 && x.look().crowns()).toList();
        if (ears.size() != 1) {
            return List.of();
        }
        List<Piece> out = new ArrayList<>(ears);
        out.addAll(p.tail());
        return out;
    }

    /**
     * The originals, each with its twins. Only the original is measured: a
     * gradient or a flat colour would throw the thresholds off.
     */
    private static List<Original> originals(List<Ensemble> list) {
        Map<String, Original> classics = new LinkedHashMap<>();
        for (Ensemble e : list) {
            if (RandomSkins.CLASSIC.equals(e.style())) {
                classics.put(e.id(), new Original(e.creature(), e.layers(), new HashMap<>()));
            }
        }
        for (Ensemble e : list) {
            Original o = classics.get(e.id().substring(0, Math.max(0, e.id().lastIndexOf('-'))));
            if (!RandomSkins.CLASSIC.equals(e.style()) && o != null && e.layers().size() == o.layers().size()) {
                o.twins().put(e.style(), e.layers());
            }
        }
        return List.copyOf(classics.values());
    }

    private int[] pixels(PresetLayer layer) {
        return engine.buildPreset(layer.cat(), layer.id(), layer.colors(), false);
    }

    /** what a stack of pieces looks like in a style, painted as the draw painted them */
    Look look(List<Draft> drafts, String style) {
        return stacked(drafts.stream().map(d -> {
            PresetLayer layer = d.layer(style);
            return Composition.adjustBuffer(pixels(layer), layer.adjustments());
        }).toList());
    }

    private Piece piece(Original o, int i, int[] pixels) {
        Map<String, PresetLayer> twins = new HashMap<>();
        o.twins().forEach((style, layers) -> twins.put(style, layers.get(i)));
        PresetLayer layer = o.layers().get(i);
        Map<String, Tint> keys = new LinkedHashMap<>();
        source.preset(layer.cat(), layer.id()).ifPresent(p -> p.colors().forEach(c ->
                keys.put(c.name(), Tint.of(layer.colors().getOrDefault(c.name(), c.defaultHex())))));
        return new Piece(layer.cat(), Look.of(pixels), layer, twins, keys);
    }

    /** a character's face, or null when it has none that would do elsewhere */
    private Person person(Original o) {
        Piece skin = null;
        List<Piece> head = new ArrayList<>(), tail = new ArrayList<>();
        for (int i = 0; i < o.layers().size(); i++) {
            PresetLayer layer = o.layers().get(i);
            if ("skin".equals(layer.cat())) {
                skin = piece(o, i, pixels(layer));
            } else if ("hair".equals(layer.cat()) || FACE.contains(layer.cat()) || HEADWEAR.contains(layer.cat())) {
                head.add(piece(o, i, pixels(layer)));
            } else if ("back".equals(layer.cat())) {
                tail.add(piece(o, i, pixels(layer)));
            }
        }
        if (skin == null || head.stream().noneMatch(p -> "eyes".equals(p.cat()))) {
            return null;
        }
        List<Piece> hair = head.stream().filter(p -> "hair".equals(p.cat())).toList();
        Look tone = skin.look();
        boolean flesh = tone.hue() >= 8 && tone.hue() <= 56 && tone.chroma() >= 0.08
                && tone.lightness() > 0.14 && tone.lightness() < 0.97 && tone.spread() < 0.05;
        if (hair.isEmpty() || !flesh || o.creature()) {
            return new Person(skin, head, tail, true);
        }
        // a skin leaning to olive or bright orange, fluorescent hair, a face made up all
        // over: right on their own character, wrong under other clothes
        boolean natural = tone.hue() <= 47 && tone.chroma() <= 0.55 && hair.size() == 1 && hair.get(0).look().chroma() <= 0.7
                && faceTexels(head, "mouth") <= 8 && faceTexels(head, "facedet") <= 20;
        return natural ? new Person(skin, head.stream().filter(p -> !HEADWEAR.contains(p.cat())).toList(), List.of(), false) : null;
    }

    private static int faceTexels(List<Piece> head, String cat) {
        return head.stream().filter(p -> cat.equals(p.cat())).mapToInt(p -> p.look().faceTexels()).sum();
    }

    /** an outfit that really dresses, or null: a cap alone or a swimsuit is not one */
    private Outfit outfit(Original o) {
        List<Piece> clothes = new ArrayList<>(), headwear = new ArrayList<>();
        List<int[]> all = new ArrayList<>(), upper = new ArrayList<>(), lower = new ArrayList<>();
        for (int i = 0; i < o.layers().size(); i++) {
            String cat = o.layers().get(i).cat();
            int[] px = pixels(o.layers().get(i));
            if (HEADWEAR.contains(cat)) {
                headwear.add(piece(o, i, px));
            } else if (UPPER.contains(cat) || LOWER.contains(cat)) {
                clothes.add(piece(o, i, px));
                all.add(px);
                (UPPER.contains(cat) ? upper : lower).add(px);
            }
        }
        Look look = stacked(all);
        // past this it is a flat pure colour (#ffff00): nothing goes with it
        boolean dressed = look.torso() >= 0.8 && look.legs() >= 0.45 && look.chroma() < 0.8;
        return dressed ? new Outfit(clothes, headwear, look, stacked(upper), stacked(lower)) : null;
    }

    private static Look stacked(List<int[]> buffers) {
        return Look.of(Composition.composite(buffers.stream().map(b -> new Composition.ComposedLayer(true, 1, b)).toList()));
    }
}
