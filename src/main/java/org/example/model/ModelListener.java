package org.example.model;

public interface ModelListener {
    void onStateUpdated(SpringPendulumState state);

    default void onModelEvent(ModelEvent event, SpringPendulumState state) {}
}