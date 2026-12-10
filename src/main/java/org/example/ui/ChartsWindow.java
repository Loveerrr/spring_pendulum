package org.example.ui;

import org.example.ui.components.RollingChartPanel;
import org.example.model.ModelCommands;
import org.example.model.ModelListener;
import org.example.model.SpringPendulumState;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class ChartsWindow extends JFrame implements ModelListener {

    private final ModelCommands controller;
    private final RollingChartPanel lengthChart;
    private final RollingChartPanel angleChart;

    public ChartsWindow(ModelCommands controller, int instanceNumber) {
        super("Графики колебаний #" + instanceNumber);
        this.controller = controller;

        lengthChart = new RollingChartPanel("Длина пружины R(t), м", new Color(70, 130, 220), 250);
        angleChart = new RollingChartPanel("Угол отклонения φ(t), град", new Color(220, 90, 110), 250);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new GridLayout(2, 1, 6, 6));
        add(lengthChart);
        add(angleChart);

        controller.addListener(this);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                controller.removeListener(ChartsWindow.this);
            }
        });

        setSize(500, 440);
        setLocationByPlatform(true);
    }

    @Override
    public void onStateUpdated(SpringPendulumState state) {
        lengthChart.addPoint(state.time(), state.r());
        angleChart.addPoint(state.time(), Math.toDegrees(state.phi()));
    }
}