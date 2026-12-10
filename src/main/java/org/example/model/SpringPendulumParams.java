package org.example.model;

public record SpringPendulumParams(
        double mass,
        double stiffness,
        double restLength,
        double gravity,
        double damping,
        double maxStretch
) {
    public static SpringPendulumParams defaults() {
        return new SpringPendulumParams(1.0, 20.0, 1.0, 9.81, 0.0, 2.0);
    }
}