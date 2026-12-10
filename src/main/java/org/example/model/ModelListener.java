package org.example.model;

public interface ModelListener {
    void onStateUpdated(SpringPendulumState state);

    default void onModelEvent(String eventName, SpringPendulumState state) {}
}