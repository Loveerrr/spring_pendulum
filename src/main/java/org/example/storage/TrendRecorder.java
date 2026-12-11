package org.example.storage;

import org.example.model.TimedValue;
import org.example.model.ModelCommands;
import org.example.model.SpringPendulumState;
import org.example.model.TrendParameter;

import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class TrendRecorder {

    private final ModelCommands controller;
    private final Map<TrendParameter, List<TimedValue>> data = new EnumMap<>(TrendParameter.class);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Trend-Recorder-Thread");
        t.setDaemon(true);
        return t;
    });

    private ScheduledFuture<?> currentTask;
    private Set<TrendParameter> activeParameters = EnumSet.noneOf(TrendParameter.class);
    private Runnable onDataUpdated;

    public TrendRecorder(ModelCommands controller) {
        this.controller = controller;
    }

    public void setOnDataUpdated(Runnable onDataUpdated) {
        this.onDataUpdated = onDataUpdated;
    }

    public synchronized void startRecording(Set<TrendParameter> parameters, int intervalMs) {
        stopRecording();
        this.activeParameters = EnumSet.copyOf(parameters);
        for (TrendParameter p : activeParameters) {
            data.computeIfAbsent(p, k -> new ArrayList<>());
        }
        currentTask = scheduler.scheduleAtFixedRate(this::pollModel, 0, Math.max(20, intervalMs), TimeUnit.MILLISECONDS);
    }

    public synchronized void stopRecording() {
        if (currentTask != null) {
            currentTask.cancel(false);
            currentTask = null;
        }
    }

    public synchronized boolean isRecording() {
        return currentTask != null && !currentTask.isCancelled();
    }

    public synchronized void clear() {
        data.clear();
        if (onDataUpdated != null) onDataUpdated.run();
    }

    public synchronized void loadData(Map<TrendParameter, List<TimedValue>> loaded) {
        stopRecording();
        data.clear();
        for (Map.Entry<TrendParameter, List<TimedValue>> entry : loaded.entrySet()) {
            data.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        if (onDataUpdated != null) onDataUpdated.run();
    }

    private synchronized void pollModel() {
        SpringPendulumState state = controller.getCurrentState();
        double t = state.time();
        boolean added = false;

        for (TrendParameter param : activeParameters) {
            List<TimedValue> series = data.computeIfAbsent(param, k -> new ArrayList<>());
            if (!series.isEmpty() && t <= series.get(series.size() - 1).time()) {
                continue;
            }
            series.add(new TimedValue(t, param.extract(state)));
            added = true;
        }
        if (added && onDataUpdated != null) {
            onDataUpdated.run();
        }
    }

    // возвращает копию трендов для выбранного набора параметров и времени
    public synchronized Map<TrendParameter, List<TimedValue>> getSnapshot(
            Set<TrendParameter> filterParams, double fromTime, double toTime) {
        Map<TrendParameter, List<TimedValue>> result = new EnumMap<>(TrendParameter.class);
        for (TrendParameter param : filterParams) {
            List<TimedValue> series = data.get(param);
            if (series == null || series.isEmpty()) continue;

            List<TimedValue> filtered = new ArrayList<>();
            for (TimedValue tv : series) {
                if (tv.time() >= fromTime && tv.time() <= toTime) {
                    filtered.add(tv);
                }
            }
            if (!filtered.isEmpty()) {
                result.put(param, filtered);
            }
        }
        return result;
    }

    public synchronized Map<TrendParameter, List<TimedValue>> getAllDataCopy() {
        Map<TrendParameter, List<TimedValue>> copy = new EnumMap<>(TrendParameter.class);
        for (Map.Entry<TrendParameter, List<TimedValue>> e : data.entrySet()) {
            copy.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        return copy;
    }

    public synchronized double getMaxRecordedTime() {
        double max = 0.0;
        for (List<TimedValue> series : data.values()) {
            if (!series.isEmpty()) {
                max = Math.max(max, series.get(series.size() - 1).time());
            }
        }
        return max;
    }

    public void shutdown() {
        stopRecording();
        scheduler.shutdownNow();
    }
}