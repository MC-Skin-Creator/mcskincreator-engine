/* MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE) */
package fr.clixmods.mcsc.engine.random;

import java.util.List;

import fr.clixmods.mcsc.engine.PresetLayer;

/**
 * A stack the catalogue offers ready-made: a whole character, or an outfit
 * without the body that wears it.
 *
 * <p>The draw is made of these and never of single items: a skin, eyes and a
 * mouth drawn for each other, a top and trousers an author wanted together.
 *
 * <p>A character exists once per style, and the originals are in
 * {@link RandomSkins#CLASSIC}. A <b>twin</b> bears the original's id followed by
 * "-" and the suffix of its style, and has the same layers in the same order;
 * that is how the two are told to be the same one.
 *
 * @param id       unique within its list
 * @param style    the style it is drawn in
 * @param creature true for a character known not to be a person - a creature of
 *                 the game. Its skin and hair then stay its own. A character
 *                 without hair, or whose skin has no human colour, is taken for a
 *                 creature whatever this says; meaningless for an outfit
 * @param layers   bottom of the stack first; only their item and their colours are read
 */
public record Ensemble(String id, String style, boolean creature, List<PresetLayer> layers) {

    public Ensemble {
        layers = layers == null ? List.of() : List.copyOf(layers);
    }
}
