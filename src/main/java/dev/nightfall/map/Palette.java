package dev.nightfall.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A weighted mix of blocks, for weathered surfaces. */
public final class Palette {

    private final List<String> blocks;

    private Palette(List<String> blocks) {
        this.blocks = blocks;
    }

    /** @param entries blocks, each optionally prefixed with a weight and a space: "5 stone" */
    public static Palette of(String... entries) {
        List<String> blocks = new ArrayList<>();
        for (String entry : entries) {
            int space = entry.indexOf(' ');
            int weight = space < 0 ? 1 : Integer.parseInt(entry.substring(0, space));
            String block = entry.substring(space + 1);
            for (int i = 0; i < weight; i++) {
                blocks.add(block);
            }
        }
        return new Palette(List.copyOf(blocks));
    }

    String pick(Random random) {
        return blocks.get(random.nextInt(blocks.size()));
    }
}
