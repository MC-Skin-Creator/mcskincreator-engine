/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

import fr.clixmods.mcsc.engine.PresetLayer;
import fr.clixmods.mcsc.engine.PresetSource;
import fr.clixmods.mcsc.engine.random.Wardrobe.Outfit;
import fr.clixmods.mcsc.engine.random.Wardrobe.Person;
import fr.clixmods.mcsc.engine.random.Wardrobe.Piece;

/**
 * Skins drawn at random, out of the characters and the outfits of a catalogue.
 *
 * <p>A draw starts from a face and an outfit, which hold together as they are,
 * then moves away from them. How far is the daring of the draw, from 0 to 1:
 * tame, it changes the hair and the trousers; unleashed, it crosses the pieces of
 * five outfits, adds wings and horns and dyes the hair. What keeps the whole
 * wearable is the palette: the more is mixed, the more is painted in the same
 * three colours.
 *
 * <p>The same seed over the same catalogue draws the same skin, on the site and in
 * the mod alike - for one version of this library: any change to the draw, to a
 * threshold or to the order of its questions, moves every seed.
 *
 * <p>An instance belongs to one reading of the catalogue, which it measures once,
 * when it is built; a catalogue that changed asks for a new one. It is safe to
 * draw from several threads when the source can be read from several.
 */
public final class RandomSkins {

    /** the style of the originals */
    public static final String CLASSIC = "classic";

    /** past this share of the eyes hidden, a face no longer reads */
    public static final double EYES_HIDDEN = 0.3;

    private static final double CREATURE = 0.13;
    private static final double EVERYDAY = 0.5;

    /** what stays on the arm or at the waist: too small to carry an outfit's colour */
    private static final int DETAIL = 90;

    private final Wardrobe wardrobe;

    /**
     * Measures everything the originals name, one {@link PresetSource#pixels} per
     * layer. On a full catalogue it takes a fraction of a second with the pixels in
     * memory, and up to two with a file to decode for each: never on a thread that
     * draws a screen. Nothing of the pixels is kept, so a source that caches what it
     * reads would hold a thousand buffers for nothing.
     *
     * @param characters whole characters, in every style
     * @param outfits    the clothes without the body, in every style
     */
    public RandomSkins(PresetSource source, List<Ensemble> characters, List<Ensemble> outfits) {
        this.wardrobe = new Wardrobe(source, characters, outfits);
    }

    /** whether that style has too little to cross: {@link #draw} then answers an empty stack */
    public boolean isEmpty(String style) {
        return wardrobe.contents(style).isEmpty();
    }

    /**
     * A skin drawn at random, bottom of the stack first. It stays in the style asked
     * for, but for the items that style does not have, which all share; a style the
     * catalogue does not know is taken for the classic one.
     */
    public List<PresetLayer> draw(RandomGenerator rng, String style) {
        Wardrobe.Contents w = wardrobe.contents(style);
        if (w.isEmpty()) {
            return List.of();
        }
        Draw draw = new Draw(rng, w, style);
        draw.compose();
        String known = draw.person.skin().twins().containsKey(style) ? style : CLASSIC;
        return draw.stack().stream().map(d -> d.layer(known)).toList();
    }

    /** a draw under way: the character, what they wear, and the daring that decides the rest */
    private final class Draw {

        private final RandomGenerator rng;
        private final Wardrobe.Contents w;
        private final String style;
        private final List<Outfit> outfits;
        private final double daring;
        private final boolean painted;
        private Palette palette;

        private final Person person;
        private final Draft skin;
        private final List<Draft> head;
        private final List<Draft> traits = new ArrayList<>();
        private final List<Draft> headwear = new ArrayList<>();
        private List<Draft> clothes = List.of();

        Draw(RandomGenerator rng, Wardrobe.Contents w, String style) {
            this.rng = rng;
            this.w = w;
            this.style = style;
            this.outfits = w.outfits();
            this.daring = rng.nextDouble();
            this.painted = dares(0.35, 1);
            this.person = pick(!w.creatures().isEmpty() && rng.nextDouble() < CREATURE ? w.creatures() : w.people());
            this.skin = new Draft(person.skin());
            this.head = drafts(person.head());
        }

        /** a chance that grows with the daring */
        private boolean dares(double calm, double wild) {
            return rng.nextDouble() < calm + (wild - calm) * daring;
        }

        void compose() {
            if (!person.creature()) {
                changeSkin();
                if (dares(0.5, 0.75)) {
                    changeHair();
                }
                if (dares(-0.1, 0.45)) {
                    borrowTrait();
                }
            }
            dress();
            palette = Palette.draw(rng, worn().stream().filter(d -> !d.paintable() && !d.piece.look().neutral())
                    .map(d -> d.piece.look()).max(Comparator.comparingInt(Look::texels)).orElse(null));
            if (painted) {
                paintClothes();
            }
            if (dares(0.15, 0.7) || irisLost()) {
                changeEyes();
            }
            if (!person.creature()) {
                colorHair();
            }
        }

        private List<Draft> worn() {
            List<Draft> out = new ArrayList<>(clothes);
            out.addAll(headwear);
            return out;
        }

        /** bottom to top: hair falls over the clothes, a hat covers the hair */
        List<Draft> stack() {
            List<Draft> out = new ArrayList<>(List.of(skin));
            out.addAll(clothes);
            out.addAll(head);
            out.addAll(traits);
            out.addAll(headwear);
            return out;
        }

        /* -------------------------------------------------------------- */
        /* The character                                                   */
        /* -------------------------------------------------------------- */

        /**
         * Somebody else's complexion or, more rarely, the skin of an elf or a
         * demon. The mouth and the cheeks follow: painted for a fair skin, they
         * would be stains on a dark one.
         */
        private void changeSkin() {
            boolean unreal = dares(-0.12, 0.16);
            if (!skin.paintable() || skin.key() == null || !unreal && !dares(0.15, 0.35)) {
                return;
            }
            Tint own = skin.tint();
            Tint other = unreal ? pick(Palette.UNREAL).jitter(rng) : pick(w.people()).skin().look().tint();
            skin.paint(other, null);
            double darker = Math.round((Tint.of(skin.colors.get(skin.key())).light() - own.light()) * 100) / 100.0;
            head.stream().filter(d -> Set.of("mouth", "facedet").contains(d.cat()) && !hairy(d)).forEach(d -> d.lum = darker);
        }

        /** somebody else's hair; its colour is decided later, with the clothes' */
        private void changeHair() {
            Piece own = person.hair();
            List<Piece> fitting = w.people().stream().map(Person::hair)
                    .filter(h -> !h.id().equals(own.id()) && hidden(List.of(h.look())) <= EYES_HIDDEN).toList();
            if (!fitting.isEmpty()) {
                Draft other = new Draft(pick(fitting));
                head.replaceAll(d -> d.piece == own ? other : d);
            }
        }

        /** ears or horns, and the tail or the wings that go with them */
        private void borrowTrait() {
            if (!w.traits().isEmpty()) {
                traits.addAll(drafts(pick(w.traits())));
            }
        }

        /** a brown iris on the brown skin just given: only the white of the eye would be left */
        private boolean irisLost() {
            return !skin.colors.isEmpty() && head.stream().filter(d -> "eyes".equals(d.cat()))
                    .anyMatch(d -> d.piece.keys().containsKey("iris") && near(d.piece.keys().get("iris"), skinTint()));
        }

        private void changeEyes() {
            Tint skin = skinTint();
            Tint natural = pickAmong(Palette.EYES, t -> !near(t, skin)).orElseThrow().jitter(rng);
            Tint bright = palette.accent().with(0.75, 0.5);
            Tint iris = dares(-0.2, 0.7) && Look.hueGap(bright.hue(), skin.hue()) > 25 ? bright : natural;
            head.stream().filter(d -> "eyes".equals(d.cat())).forEach(d -> d.piece.keys().keySet().stream()
                    .filter(k -> k.startsWith("iris")).forEach(k -> d.colors.put(k, iris.hex())));
        }

        /**
         * The hair keeps the colour of the face it came with, takes a natural one, or
         * the one that wakes the outfit up. Eyebrows, beard and borrowed ears follow.
         */
        private void colorHair() {
            Draft hair = head.stream().filter(d -> "hair".equals(d.cat())).findFirst().orElseThrow();
            Tint own = new Draft(person.hair()).tint();
            boolean dyed = dares(-0.15, 0.75);
            List<Tint> choices = new ArrayList<>();
            if (dyed) {
                choices.addAll(List.of(palette.accent(), palette.main(), palette.second()));
                choices.removeIf(t -> t.chroma() < 0.15);
            } else if (dares(0.3, 0.5)) {
                choices.add(pick(Palette.HAIR).jitter(rng));
            }
            choices.add(own);
            Tint tone = skinTint();
            // hair the colour of the skin reads as a bald head
            Tint color = choices.stream().filter(t -> !near(t, tone)).findFirst().orElse(own);
            if (color != own || hair.piece != person.hair()) {
                hair.paint(color.with(Math.min(color.sat(), 0.7), color.light()), palette.accent());
                calm(hair, Math.max(0.12, color.chroma()));
            }
            head.stream().filter(this::hairy).forEach(d -> d.paint(color.with(color.sat(), color.light() - 0.05), null));
            traits.forEach(d -> d.paint(color, null));
        }

        private boolean hairy(Draft d) {
            return "facedet".equals(d.cat()) && (d.piece.keys().containsKey("hair") || d.piece.keys().containsKey("brow"));
        }

        private Tint skinTint() {
            String key = skin.key();
            return key != null && skin.colors.containsKey(key) ? Tint.of(skin.colors.get(key)) : person.skin().look().tint();
        }

        /* -------------------------------------------------------------- */
        /* The clothes                                                     */
        /* -------------------------------------------------------------- */

        private void dress() {
            // plain outfits are fewer: drawn from one pile, they would be lost under
            // the armours and the dresses
            List<Outfit> set = rng.nextDouble() < EVERYDAY ? w.everyday() : w.elaborate();
            Tint bare = skinTint();
            Outfit outfit = pickAmong(set, o -> hidden(o.clothes().stream().map(Piece::look).toList()) <= EYES_HIDDEN
                    && !o.upper().looksBareOn(bare) && !o.lower().looksBareOn(bare)
                    && o.clothes().stream().noneMatch(p -> bare(p, p.look()))).orElseGet(() -> pick(set));
            clothes = drafts(outfit.clothes());
            if (outfit.hasOwnTop() && outfit.hasOwnBottom() && dares(0.45, 0.85)) {
                changeBottom(outfit);
            }
            if (dares(0.05, 0.55)) {
                swap("shoe", outfit);
            }
            if (clothes.stream().noneMatch(d -> "jacket".equals(d.cat())) && dares(0.05, 0.6)) {
                add("jacket", outfit);
            }
            if (clothes.stream().noneMatch(d -> "arm".equals(d.cat())) && dares(0, 0.35)) {
                add("arm", outfit);
            }
            if (!traits.isEmpty()) {
                List<Draft> tail = traits.stream().filter(d -> "back".equals(d.cat())).toList();
                clothes.addAll(tail);
                traits.removeAll(tail);
            } else if (person.creature()) {
                clothes.addAll(drafts(person.tail()));
            } else if (dares(-0.1, 0.55)) {
                add("back", outfit);
            }
            // a creature already has its horns, its ears or its hat
            if (!person.creature()) {
                headwear.addAll(drafts(outfit.headwear()));
                if (headwear.isEmpty() && dares(0.2, 0.55)) {
                    hat(outfit).ifPresent(headwear::add);
                }
                headwear.removeIf(h -> hidden(List.of(h.piece.look())) > EYES_HIDDEN);
            }
        }

        /** a large piece one would take for skin, as it is or painted */
        private boolean bare(Piece p, Look look) {
            return p.look().texels() >= DETAIL && look.looksBareOn(skinTint());
        }

        /** the trousers and the shoes of another outfit */
        private void changeBottom(Outfit outfit) {
            pickAmong(outfits, o -> o != outfit && o.hasOwnBottom() && sameHand(o, outfit)
                    && (painted || o.lower().goesWith(outfit.upper())) && !o.lower().looksBareOn(skinTint())).ifPresent(o -> {
                List<Draft> out = drafts(o.clothes().stream().filter(p -> Wardrobe.LOWER.contains(p.cat())).toList());
                clothes.stream().filter(d -> Wardrobe.UPPER.contains(d.cat())).forEach(out::add);
                clothes = out;
            });
        }

        /** flat jeans under a coat of mail shaded texel by texel show at once */
        private static boolean sameHand(Outfit a, Outfit b) {
            return Math.abs(a.look().grain() - b.look().grain()) < 0.025 && Math.abs(a.look().spread() - b.look().spread()) < 0.08;
        }

        private Optional<Draft> another(String cat, Outfit outfit) {
            List<Piece> all = outfits.stream().filter(o -> o != outfit && Math.abs(o.look().grain() - outfit.look().grain()) < 0.04)
                    .flatMap(o -> o.clothes().stream()).filter(p -> cat.equals(p.cat())).toList();
            return pickAmong(all, p -> hidden(List.of(p.look())) <= 0 && !bare(p, p.look()) && suits(p, outfit)).map(Draft::new);
        }

        private void swap(String cat, Outfit outfit) {
            if (clothes.stream().filter(d -> cat.equals(d.cat())).count() == 1) {
                another(cat, outfit).ifPresent(other -> clothes.replaceAll(d -> cat.equals(d.cat()) ? other : d));
            }
        }

        private void add(String cat, Outfit outfit) {
            another(cat, outfit).ifPresent(clothes::add);
        }

        /** a hat, a headband or glasses from another outfit; a hood only goes with its own */
        private Optional<Draft> hat(Outfit outfit) {
            List<Piece> all = outfits.stream().filter(o -> Math.abs(o.look().grain() - outfit.look().grain()) < 0.04)
                    .flatMap(o -> o.headwear().stream()).toList();
            return pickAmong(all, h -> h.look().faceTexels() >= 8 && h.look().faceTexels() <= 34 && suits(h, outfit)).map(Draft::new);
        }

        /** a piece from elsewhere matches by itself, or will be painted with the rest */
        private boolean suits(Piece p, Outfit outfit) {
            return p.look().neutral() || (painted ? new Draft(p).paintable() : Look.hueGap(p.look().hue(), outfit.look().hue()) <= 30);
        }

        /* -------------------------------------------------------------- */
        /* The colours                                                     */
        /* -------------------------------------------------------------- */

        /**
         * Paints the outfit in the palette. Pieces of one colour are a group and stay
         * one; the largest takes the colour that dominates, the next the one beside
         * it, the details the one that wakes them up. A neutral group often keeps its
         * own: it is what lets the others breathe.
         */
        private void paintClothes() {
            List<List<Draft>> groups = new ArrayList<>();
            worn().stream().filter(Draft::paintable).sorted(Comparator.comparingInt((Draft d) -> -d.piece.look().texels())).forEach(d ->
                    groups.stream().filter(g -> alike(g.get(0), d)).findFirst().orElseGet(() -> {
                        List<Draft> g = new ArrayList<>();
                        groups.add(g);
                        return g;
                    }).add(d));
            List<Tint> colors = List.of(palette.main(), palette.second(), palette.accent());
            List<Tint> left = new ArrayList<>(colors);
            left.removeIf(t -> near(t, skinTint()));
            for (List<Draft> g : groups) {
                int texels = g.stream().mapToInt(d -> d.piece.look().texels()).sum();
                boolean neutral = g.get(0).piece.look().neutral();
                if (neutral && !dares(0.2, 0.75)) {
                    continue;
                }
                Tint first = g.get(0).tint();
                Tint color = texels < DETAIL ? palette.accent() : !left.isEmpty() ? left.remove(0)
                        : colors.stream().min(Comparator.comparingDouble(t -> Math.abs(t.light() - first.light()))).orElseThrow();
                g.forEach(d -> {
                    d.paint(color.with(color.sat(), color.light() + (d.tint().light() - first.light()) * 0.6), palette.accent());
                    calm(d, Math.max(0.12, color.chroma()));
                });
                if (g.stream().anyMatch(d -> bare(d.piece, wardrobe.look(List.of(d), CLASSIC)))) {
                    g.forEach(Draft::wash);
                }
            }
            if (wardrobe.look(clothes.stream().filter(d -> Wardrobe.UPPER.contains(d.cat())).toList(), CLASSIC).looksBareOn(skinTint())) {
                clothes.forEach(Draft::wash);
            }
        }

        /**
         * A pale key whose texels were not pale pushes them to fluorescent: it is
         * brought down to the colour that was wanted. Measured in the style asked
         * for, whose keys do not have the classic colours.
         */
        private void calm(Draft d, double chroma) {
            double own = wardrobe.look(List.of(new Draft(d.piece)), style).vivid();
            for (int i = 0; i < 6; i++) {
                Look shown = wardrobe.look(List.of(d), style);
                if (shown.chroma() <= chroma * 1.15 && shown.vivid() <= Math.max(0.02, own)) {
                    return;
                }
                d.soften(0.75);
            }
            // nothing helps: it keeps the colours its author gave it
            d.wash();
        }

        private static boolean alike(Draft a, Draft b) {
            Look x = a.piece.look(), y = b.piece.look();
            return x.neutral() == y.neutral() && Math.abs(x.lightness() - y.lightness()) < 0.2
                    && (x.neutral() || Look.hueGap(x.hue(), y.hue()) <= 25);
        }

        private static boolean near(Tint a, Tint b) {
            return Math.abs(a.light() - b.light()) < 0.15 && Math.abs(a.chroma() - b.chroma()) < 0.3 && Look.hueGap(a.hue(), b.hue()) < 25;
        }

        /* -------------------------------------------------------------- */

        private double hidden(List<Look> above) {
            return person.eyes().stream().mapToDouble(e -> e.hiddenBy(above)).max().orElse(0);
        }

        private <T> T pick(List<T> list) {
            return list.get(rng.nextInt(list.size()));
        }

        private <T> Optional<T> pickAmong(List<T> list, Predicate<T> fits) {
            List<T> fitting = list.stream().filter(fits).toList();
            return fitting.isEmpty() ? Optional.empty() : Optional.of(pick(fitting));
        }
    }

    private static List<Draft> drafts(List<Piece> pieces) {
        List<Draft> out = new ArrayList<>();
        pieces.forEach(p -> out.add(new Draft(p)));
        return out;
    }
}
