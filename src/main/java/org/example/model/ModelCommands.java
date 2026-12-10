package org.example.model;

public interface ModelCommands {
    void start();
    void pause();
    void reset();
    void stop();

    void setParams(SpringPendulumParams params);
    void setInitialConditions(double r0, double phi0Rad, double vr0, double omega0);

    SpringPendulumParams getParams();
    SpringPendulumState getCurrentState();
    boolean isRunning();

    void addListener(ModelListener listener);
    void removeListener(ModelListener listener);
}