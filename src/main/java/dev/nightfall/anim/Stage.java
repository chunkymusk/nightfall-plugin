package dev.nightfall.anim;

/** Where a figure stands relative to the viewer's camera, in blocks at a fit of 1. */
public final class Stage {

    /** Eye-to-origin distance once the figure has arrived. */
    public static final double REST_DISTANCE = 1.7;
    /** The face centre sits slightly below the middle of the screen. */
    public static final double SCREEN_UP = -0.05;

    private Stage() {
    }
}
