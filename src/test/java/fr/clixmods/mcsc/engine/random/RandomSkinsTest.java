/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import fr.clixmods.mcsc.engine.PresetLayer;
import fr.clixmods.mcsc.engine.Project;
import fr.clixmods.mcsc.engine.ProjectLayer;
import fr.clixmods.mcsc.engine.TextureEngine;

/**
 * What every draw promises, on a made-up catalogue and at fixed seeds. How good
 * they look on the real one is judged in MCSkinCreator, by RandomProjectServiceTest.
 */
class RandomSkinsTest {

    private static final int DRAWS = 400;
    private static final Set<String> CLOTHES = Set.of("top", "pant", "shoe", "back");

    private final Closet closet = Closet.full();

    private static List<List<PresetLayer>> draws(Closet closet, String style) {
        RandomSkins skins = closet.skins();
        return IntStream.range(0, DRAWS).mapToObj(seed -> skins.draw(new SplittableRandom(seed), style)).toList();
    }

    private static List<String> ids(List<PresetLayer> layers) {
        return layers.stream().map(PresetLayer::id).toList();
    }

    /** the only layer of a category: "eyes-ann" is what Ann's eyes are called */
    private static String only(List<PresetLayer> layers, String cat) {
        List<String> found = layers.stream().filter(l -> cat.equals(l.cat())).map(PresetLayer::id).toList();
        assertThat(found).as("%s in %s", cat, ids(layers)).hasSize(1);
        return found.get(0).substring(cat.length() + 1);
    }

    private static boolean wears(List<PresetLayer> layers, String id) {
        return ids(layers).contains(id);
    }

    @Test
    void the_same_seed_draws_the_same_skin() {
        assertThat(draws(closet, RandomSkins.CLASSIC)).isEqualTo(draws(Closet.full(), RandomSkins.CLASSIC));
        assertThat(new HashSet<>(draws(closet, RandomSkins.CLASSIC)).size()).isGreaterThan(DRAWS * 9 / 10);
    }

    @Test
    void a_catalogue_with_nothing_to_cross_draws_an_empty_stack() {
        Closet naked = new Closet();
        naked.person("ann", "#e0ac86", "#5c3a22", false);
        for (RandomSkins skins : List.of(new Closet().skins(), naked.skins())) {
            assertThat(skins.isEmpty(RandomSkins.CLASSIC)).isTrue();
            assertThat(skins.draw(new SplittableRandom(1), RandomSkins.CLASSIC)).isEmpty();
        }
        assertThat(closet.skins().isEmpty(RandomSkins.CLASSIC)).isFalse();
    }

    @Test
    void a_face_comes_whole_from_one_character() {
        Set<String> faces = new HashSet<>(), hair = new HashSet<>();
        for (List<PresetLayer> d : draws(closet, RandomSkins.CLASSIC)) {
            String who = only(d, "skin");
            faces.add(who);
            assertThat(only(d, "eyes")).isEqualTo(who);
            if (!"imp".equals(who)) {
                assertThat(only(d, "mouth")).isEqualTo(who);
                hair.add(who + " with the hair of " + only(d, "hair"));
            }
        }
        assertThat(faces).containsExactlyInAnyOrder("ann", "bob", "cid", "imp");
        assertThat(hair).as("any hair on any person").hasSize(9);
    }

    @Test
    void layers_are_stacked_from_the_skin_up_to_the_hat() {
        for (List<PresetLayer> d : draws(closet, RandomSkins.CLASSIC)) {
            List<String> cats = d.stream().map(PresetLayer::cat).toList();
            assertThat(cats.get(0)).isEqualTo("skin");
            assertThat(cats.stream().filter(CLOTHES::contains).mapToInt(cats::lastIndexOf).max().orElseThrow())
                    .as("clothes under the face: %s", cats).isLessThan(cats.indexOf("eyes"));
        }
    }

    @Test
    void everyone_is_dressed_and_nobody_is_blinded() {
        TextureEngine engine = new TextureEngine(closet);
        for (List<PresetLayer> d : draws(closet, RandomSkins.CLASSIC)) {
            List<ProjectLayer> clothes = d.stream().filter(l -> CLOTHES.contains(l.cat())).map(ProjectLayer.class::cast).toList();
            Look look = Look.of(engine.texture(new Project(false, clothes)));
            assertThat(look.torso()).as("%s", ids(d)).isEqualTo(1);
            assertThat(look.legs()).as("%s", ids(d)).isEqualTo(1);
            assertThat(wears(d, "hat-guard")).as("a helmet over the eyes: %s", ids(d)).isFalse();
        }
    }

    @Test
    void outfits_are_crossed_and_sometimes_left_whole() {
        int whole = 0, painted = 0;
        for (List<PresetLayer> d : draws(closet, RandomSkins.CLASSIC)) {
            whole += only(d, "top").equals(only(d, "pant")) && only(d, "top").equals(only(d, "shoe")) ? 1 : 0;
            painted += d.stream().anyMatch(l -> "top".equals(l.cat()) && !l.colors().isEmpty()) ? 1 : 0;
        }
        assertThat(whole).isBetween(DRAWS / 10, DRAWS * 9 / 10);
        assertThat(painted).isBetween(DRAWS / 10, DRAWS * 9 / 10);
    }

    @Test
    void a_beast_lends_its_horns_with_its_tail_and_keeps_its_skin() {
        int lent = 0;
        for (List<PresetLayer> d : draws(closet, RandomSkins.CLASSIC)) {
            assertThat(wears(d, "horns-imp")).as("%s", ids(d)).isEqualTo(wears(d, "tail-imp"));
            if ("imp".equals(only(d, "skin"))) {
                assertThat(wears(d, "horns-imp")).isTrue();
                assertThat(d.get(0).colors()).as("its own skin").isEmpty();
            } else if (wears(d, "horns-imp")) {
                lent++;
            }
        }
        assertThat(lent).isPositive();
    }

    /** nothing in the pixels of a zombie with hair says it is not somebody */
    @Test
    void a_character_said_to_be_a_creature_never_lends_its_hair() {
        closet.person("zed", "#d8a07a", "#3b2518", true);
        int seen = 0;
        for (List<PresetLayer> d : draws(closet, RandomSkins.CLASSIC)) {
            assertThat(wears(d, "hair-zed")).as("%s", ids(d)).isEqualTo(wears(d, "skin-zed"));
            seen += wears(d, "skin-zed") ? 1 : 0;
        }
        assertThat(seen).isPositive();
    }

    @Test
    void a_draw_stays_in_its_style() {
        for (List<PresetLayer> d : draws(closet, Closet.FLAT)) {
            assertThat(d).as("%s", ids(d)).allMatch(l -> l.id().endsWith("-fl") != Set.of("eyes", "mouth").contains(l.cat()));
        }
        for (List<PresetLayer> d : draws(closet, RandomSkins.CLASSIC)) {
            assertThat(ids(d)).noneMatch(id -> id.endsWith("-fl"));
        }
        assertThat(draws(closet, "no-such-style")).isEqualTo(draws(closet, RandomSkins.CLASSIC));
    }

    @Test
    void a_twin_with_other_layers_is_not_a_twin() {
        Ensemble red = closet.outfits.get(1);
        assertThat(red.id()).isEqualTo("red-fl");
        closet.outfits.set(1, new Ensemble(red.id(), red.style(), false, red.layers().subList(0, 2)));
        for (List<PresetLayer> d : draws(closet, Closet.FLAT)) {
            assertThat(ids(d)).noneMatch(id -> id.contains("-red"));
        }
    }

    /** a key an item does not have would colour nothing, and an adjustment out of bounds be refused */
    @Test
    void a_draw_only_moves_what_its_items_let_it() {
        for (String style : List.of(RandomSkins.CLASSIC, Closet.FLAT)) {
            for (List<PresetLayer> d : draws(closet, style)) {
                for (PresetLayer l : d) {
                    List<String> keys = closet.preset(l.cat(), l.id()).orElseThrow().colors().stream().map(k -> k.name()).toList();
                    assertThat(keys).as("%s", l).containsAll(l.colors().keySet());
                    assertThat(l.colors().values()).as("%s", l).allMatch(c -> c.matches("#[0-9a-f]{6}"));
                    assertThat(l.adjustments().hue()).isBetween(-180.0, 180.0);
                    assertThat(l.adjustments().saturation()).isBetween(0.0, 2.0);
                    assertThat(l.adjustments().lightness()).isBetween(-1.0, 1.0);
                }
            }
        }
    }

    /** the colours an ensemble gives an item are the ones it is drawn in */
    @Test
    void a_piece_keeps_the_colours_of_its_ensemble() {
        Closet c = new Closet();
        PresetLayer cape = c.item("back", "back-one", "#8e1f33", "lining",
                new Closet.Paint().rect("body", "back", "over", 0, 0, 8, 12, "#8e1f33"));
        PresetLayer green = new PresetLayer(cape.cat(), cape.id(), Map.of("lining", "#2f7d3a"), true, 1, null);
        c.person("ann", "#e0ac86", "#5c3a22", false);
        c.outfit("one", "#a3452c", "#3f7fc0", false, green);
        c.outfit("two", "#7d63a8", "#8f96a5", true, green);
        for (List<PresetLayer> d : draws(c, RandomSkins.CLASSIC)) {
            d.stream().filter(l -> "back".equals(l.cat())).forEach(l -> assertThat(l.colors()).containsEntry("lining", "#2f7d3a"));
        }
    }

    @Test
    void the_wardrobe_reads_each_original_once_and_no_twin() {
        closet.skins();
        assertThat(closet.reads.values()).allMatch(n -> n == 1);
        assertThat(closet.reads.keySet()).noneMatch(k -> k.endsWith("-fl")).hasSize(4 * 4 + 6 * 3 + 1);
    }
}
