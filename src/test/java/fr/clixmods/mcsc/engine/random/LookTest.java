/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import fr.clixmods.mcsc.engine.Composition;
import fr.clixmods.mcsc.engine.random.Closet.Paint;

/** what the draw sees of a buffer, and the colours it reasons in */
class LookTest {

    private static Look box(String part, String color, boolean ornate) {
        return Look.of(new Paint().box(part, 0, 12, color, ornate).rgba);
    }

    @Test
    void nothing_is_seen_of_an_empty_buffer() {
        Look none = Look.of(new int[Composition.BYTES]);
        assertThat(none.texels()).isZero();
        assertThat(none.torso()).isZero();
        assertThat(none.legs()).isZero();
        assertThat(none.neutral()).isTrue();
        assertThat(none.looksBareOn(Tint.of("#e0ac86"))).isFalse();
    }

    @Test
    void a_plain_box_gives_its_colour_and_what_it_covers() {
        Look red = box("body", "#c23b1e", false);
        assertThat(red.tint().hex()).isEqualTo("#c23b1e");
        assertThat(red.torso()).isEqualTo(1);
        assertThat(red.legs()).isZero();
        assertThat(red.grain()).isZero();
        assertThat(red.unity()).isCloseTo(1, within(1e-9));
        assertThat(box("body", "#c23b1e", true).grain()).isCloseTo(0.12, within(0.01));
        assertThat(box("legR", "#c23b1e", false).legs()).as("one leg bare").isZero();
    }

    @Test
    void the_outer_layer_is_seen_before_the_base_one() {
        Paint p = new Paint().box("body", 0, 12, "#c23b1e", false);
        for (String face : List.of("front", "back")) {
            p.rect("body", face, "over", 0, 0, 8, 12, "#1f4e79");
        }
        for (String face : List.of("right", "left")) {
            p.rect("body", face, "over", 0, 0, 4, 12, "#1f4e79");
        }
        assertThat(Look.of(p.rgba).tint().hex()).isEqualTo("#1f4e79");
    }

    @Test
    void grey_leather_and_jeans_go_with_everything() {
        for (String c : List.of("#808080", "#111111", "#6b4a2f", "#35507a")) {
            assertThat(box("body", c, false).neutral()).as(c).isTrue();
        }
        for (String c : List.of("#c23b1e", "#57a86c", "#cf5a96")) {
            assertThat(box("body", c, false).neutral()).as(c).isFalse();
        }
    }

    @Test
    void cloth_the_colour_of_the_skin_looks_bare() {
        Tint skin = Tint.of("#e0ac86");
        assertThat(box("body", "#dba47c", false).looksBareOn(skin)).isTrue();
        assertThat(box("body", "#dba47c", false).looksBareOn(Tint.of("#5a3a2a"))).as("on a dark skin").isFalse();
        assertThat(box("body", "#1f4e79", false).looksBareOn(skin)).isFalse();
    }

    @Test
    void eyes_are_hidden_by_what_is_drawn_over_them() {
        Look eyes = Look.of(new Paint().rect("head", "front", "base", 1, 4, 2, 1, "#ffffff").rect("head", "front", "base", 5, 4, 2, 1, "#ffffff").rgba);
        Look patch = Look.of(new Paint().rect("head", "front", "over", 0, 3, 4, 3, "#111111").rgba);
        Look fringe = Look.of(new Paint().rect("head", "front", "over", 0, 0, 8, 3, "#111111").rgba);
        assertThat(eyes.faceTexels()).isEqualTo(4);
        assertThat(eyes.hiddenBy(List.of())).isZero();
        assertThat(eyes.hiddenBy(List.of(fringe))).isZero();
        assertThat(eyes.hiddenBy(List.of(fringe, patch))).isEqualTo(0.5);
    }

    @Test
    void horns_crown_a_face_and_a_mask_does_not() {
        assertThat(Look.of(new Paint().rect("head", "front", "over", 0, 0, 2, 2, "#d8c8a0").rgba).crowns()).isTrue();
        assertThat(Look.of(new Paint().rect("head", "front", "over", 0, 3, 8, 2, "#d8c8a0").rgba).crowns()).isFalse();
    }

    @Test
    void a_tint_reads_and_writes_the_same_colour() {
        for (String c : List.of("#000000", "#ffffff", "#808080", "#c23b1e", "#2ba3a8")) {
            assertThat(Tint.of(c).hex()).isEqualTo(c);
        }
        assertThat(Tint.of("#ffffff").chroma()).isZero();
        assertThat(Tint.of("#c23b1e").with(2, -1)).isEqualTo(new Tint(Tint.of("#c23b1e").hue(), 1, 0));
        SplittableRandom rng = new SplittableRandom(4);
        for (int i = 0; i < 200; i++) {
            Tint near = Tint.of("#c23b1e").jitter(rng);
            assertThat(Look.hueGap(near.hue(), Tint.of("#c23b1e").hue())).isLessThanOrEqualTo(8);
            assertThat(near.light()).isCloseTo(Tint.of("#c23b1e").light(), within(0.041));
        }
        assertThat(Look.hueGap(350, 10)).isEqualTo(20);
    }
}
