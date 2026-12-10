package org.example.model;

public record SpringPendulumState(
        double time,
        double r,
        double vr,
        double phi,
        double omega,
        double x,
        double y,
        double speed,
        double kineticEnergy,
        double potentialEnergy,
        double totalEnergy
) {}