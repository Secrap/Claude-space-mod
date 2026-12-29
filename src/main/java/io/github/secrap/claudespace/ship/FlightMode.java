package io.github.secrap.claudespace.ship;

public enum FlightMode {
    /** No thrust at all; the ship rests under Sable's gravity. */
    PARKED,
    FLYING,
    LANDING,
    /** Station keeping: after G in orbit, or when the pilot leaves the seat in flight. */
    HOLD;

    public static FlightMode byName(String name) {
        for (FlightMode mode : values()) {
            if (mode.name().equals(name)) {
                return mode;
            }
        }
        return PARKED;
    }
}
