package org.example.model;

import java.awt.*;
import java.util.function.ToDoubleFunction;

public enum TrendParameter {
    R("Длина R (м)", new Color(65, 125, 220), SpringPendulumState::r),
    PHI("Угол φ (град)", new Color(220, 85, 110), s -> Math.toDegrees(s.phi())),
    SPEED("Скорость v (м/с)", new Color(55, 165, 105), SpringPendulumState::speed),
    EK("Энергия Ek (Дж)", new Color(230, 140, 40), SpringPendulumState::kineticEnergy),
    EP("Энергия Ep (Дж)", new Color(150, 90, 200), SpringPendulumState::potentialEnergy),
    ETOTAL("Полная E (Дж)", new Color(50, 50, 50), SpringPendulumState::totalEnergy);

    private final String title;
    private final Color color;
    private final ToDoubleFunction<SpringPendulumState> extractor;

    TrendParameter(String title, Color color, ToDoubleFunction<SpringPendulumState> extractor) {
        this.title = title;
        this.color = color;
        this.extractor = extractor;
    }

    public String getTitle() {
        return title;
    }

    public Color getColor() {
        return color;
    }

    public double extract(SpringPendulumState state) {
        return extractor.applyAsDouble(state);
    }
}