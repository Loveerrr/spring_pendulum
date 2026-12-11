package org.example.model;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SpringPendulumController implements ModelCommands {

    private static final double DT = 0.005; // шаг интегрирования
    private static final int TICK_MS = 20;  // период обновления GUI

    private volatile SpringPendulumParams params = SpringPendulumParams.defaults();
    private volatile boolean running = false;

    // начальные условия для кнопки сброса
    private double initR = 1.5;
    private double initPhi = Math.toRadians(30);
    private double initVr = 0.0;
    private double initOmega = 0.0;

    // текущие переменные состояния
    private double time = 0.0;
    private double r = initR;
    private double vr = initVr;
    private double phi = initPhi;
    private double omega = initOmega;

    private boolean stretchAlertActive = false;

    private final List<ModelListener> listeners = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread t = new Thread(runnable, "SpringPendulum-Model-Thread");
        t.setDaemon(true);
        return t;
    });

    public SpringPendulumController() {
        executor.scheduleAtFixedRate(this::simulationTick, 0, TICK_MS, TimeUnit.MILLISECONDS);
    }

    private synchronized void simulationTick() {
        if (!running) {
            return;
        }

        int subSteps = (int) Math.round((TICK_MS / 1000.0) / DT);
        for (int i = 0; i < subSteps; i++) {
            stepRK4(DT);
            time += DT;
        }

        SpringPendulumState snapshot = buildState();
        notifyStateUpdated(snapshot);
        checkEvents(snapshot);
    }

    // 1 шаг интегрирования методом Рунге-Кутты 4-го порядка
    private void stepRK4(double dt) {
        double[] s = {r, vr, phi, omega};

        double[] k1 = derivatives(s);
        double[] k2 = derivatives(add(s, k1, dt * 0.5));
        double[] k3 = derivatives(add(s, k2, dt * 0.5));
        double[] k4 = derivatives(add(s, k3, dt));

        r     += (dt / 6.0) * (k1[0] + 2 * k2[0] + 2 * k3[0] + k4[0]);
        vr    += (dt / 6.0) * (k1[1] + 2 * k2[1] + 2 * k3[1] + k4[1]);
        phi   += (dt / 6.0) * (k1[2] + 2 * k2[2] + 2 * k3[2] + k4[2]);
        omega += (dt / 6.0) * (k1[3] + 2 * k2[3] + 2 * k3[3] + k4[3]);

        // защита от вырождения длины пружины в ноль
        if (r < 0.05) {
            r = 0.05;
            if (vr < 0) vr = 0;
        }
    }

    private double[] derivatives(double[] s) {
        double curR = Math.max(s[0], 0.05);
        double curVr = s[1];
        double curPhi = s[2];
        double curOmega = s[3];

        SpringPendulumParams p = this.params;

        double dr = curVr;
        double dvr = curR * curOmega * curOmega
                + p.gravity() * Math.cos(curPhi)
                - (p.stiffness() / p.mass()) * (curR - p.restLength())
                - (p.damping() / p.mass()) * curVr;

        double dphi = curOmega;
        double domega = -(p.gravity() * Math.sin(curPhi) + 2.0 * curVr * curOmega) / curR
                - (p.damping() / p.mass()) * curOmega;

        return new double[]{dr, dvr, dphi, domega};
    }

    private double[] add(double[] s, double[] k, double scale) {
        return new double[]{
                s[0] + k[0] * scale,
                s[1] + k[1] * scale,
                s[2] + k[2] * scale,
                s[3] + k[3] * scale
        };
    }

    private SpringPendulumState buildState() {
        SpringPendulumParams p = this.params;
        double x = r * Math.sin(phi);
        double y = -r * Math.cos(phi);

        double v2 = vr * vr + (r * omega) * (r * omega);
        double speed = Math.sqrt(v2);

        double ek = 0.5 * p.mass() * v2;
        double ep = p.mass() * p.gravity() * y + 0.5 * p.stiffness() * Math.pow(r - p.restLength(), 2);

        return new SpringPendulumState(time, r, vr, phi, omega, x, y, speed, ek, ep, ek + ep);
    }

    private void checkEvents(SpringPendulumState state) {
        boolean exceeded = state.r() > params.maxStretch();
        if (exceeded && !stretchAlertActive) {
            stretchAlertActive = true;
            notifyEvent(ModelEvent.MAX_STRETCH_EXCEEDED, state);
        } else if (!exceeded && stretchAlertActive) {
            stretchAlertActive = false;
            notifyEvent(ModelEvent.STRETCH_NORMALIZED, state);
        }
    }

    private void notifyStateUpdated(SpringPendulumState state) {
        for (ModelListener listener : listeners) {
            listener.onStateUpdated(state);
        }
    }

    private void notifyEvent(ModelEvent event, SpringPendulumState state) {
        for (ModelListener listener : listeners) {
            listener.onModelEvent(event, state);
        }
    }

    @Override
    public synchronized void start() {
        running = true;
    }

    @Override
    public synchronized void pause() {
        running = false;
    }

    @Override
    public synchronized void reset() {
        running = false;
        time = 0.0;
        r = initR;
        vr = initVr;
        phi = initPhi;
        omega = initOmega;
        stretchAlertActive = false;
        SpringPendulumState snapshot = buildState();
        notifyStateUpdated(snapshot);
        checkEvents(snapshot);
    }

    @Override
    public void stop() {
        running = false;
        executor.shutdownNow();
    }

    @Override
    public synchronized void setParams(SpringPendulumParams params) {
        this.params = params;
        SpringPendulumState snapshot = buildState();
        notifyStateUpdated(snapshot);
        checkEvents(snapshot);
    }

    @Override
    public synchronized void setInitialConditions(double r0, double phi0Rad, double vr0, double omega0) {
        this.initR = r0;
        this.initPhi = phi0Rad;
        this.initVr = vr0;
        this.initOmega = omega0;
        reset();
    }

    @Override
    public SpringPendulumParams getParams() {
        return params;
    }

    @Override
    public synchronized SpringPendulumState getCurrentState() {
        return buildState();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public void addListener(ModelListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
            listener.onStateUpdated(getCurrentState());
        }
    }

    @Override
    public void removeListener(ModelListener listener) {
        listeners.remove(listener);
    }
}