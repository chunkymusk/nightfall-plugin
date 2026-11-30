package dev.nightfall.anim;

/**
 * Movable group of model parts. Joints form a hierarchy: moving a joint also moves everything
 * attached to it, so the jaw follows the head and a held prop follows the right arm.
 */
public enum Joint {
    BODY(null),
    HEAD(BODY),
    JAW(HEAD),
    LEFT_ARM(BODY),
    RIGHT_ARM(BODY),
    /** Something held in the right hand. */
    PROP(RIGHT_ARM),
    LEFT_LEG(BODY),
    RIGHT_LEG(BODY),
    /** Free appendages such as tendrils. */
    LEFT_EXTRA(BODY),
    RIGHT_EXTRA(BODY);

    private final Joint parent;

    Joint(Joint parent) {
        this.parent = parent;
    }

    /** The joint this one is attached to, or {@code null} for the body. */
    public Joint parent() {
        return parent;
    }
}
