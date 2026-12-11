package org.example.ui.windows;

import org.example.model.ModelCommands;
import org.example.model.ModelListener;
import org.example.model.SpringPendulumParams;
import org.example.model.SpringPendulumState;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class ControlWindow extends JFrame implements ModelListener {

    private final ModelCommands controller;
    private final JSpinner massSpinner;
    private final JSpinner stiffnessSpinner;
    private final JSpinner restLengthSpinner;
    private final JSpinner gravitySpinner;
    private final JSpinner dampingSpinner;
    private final JSpinner maxStretchSpinner;
    private final JSpinner initRSpinner;
    private final JSpinner initPhiSpinner;
    private final JSpinner initVrSpinner;
    private final JSpinner initOmegaSpinner;
    private final JLabel statusLabel = new JLabel("Состояние: пауза");

    public ControlWindow(ModelCommands controller, int instanceNumber) {
        super("Параметры модели #" + instanceNumber);
        this.controller = controller;
        SpringPendulumParams p = controller.getParams();

        massSpinner = new JSpinner(new SpinnerNumberModel(p.mass(), 0.1, 20.0, 0.1));
        stiffnessSpinner = new JSpinner(new SpinnerNumberModel(p.stiffness(), 1.0, 200.0, 1.0));
        restLengthSpinner = new JSpinner(new SpinnerNumberModel(p.restLength(), 0.2, 5.0, 0.1));
        gravitySpinner = new JSpinner(new SpinnerNumberModel(p.gravity(), 0.1, 50.0, 0.1));
        dampingSpinner = new JSpinner(new SpinnerNumberModel(p.damping(), 0.0, 5.0, 0.05));
        maxStretchSpinner = new JSpinner(new SpinnerNumberModel(p.maxStretch(), 0.5, 20.0, 0.1));
        initRSpinner = new JSpinner(new SpinnerNumberModel(1.5, 0.2, 10.0, 0.1));
        initPhiSpinner = new JSpinner(new SpinnerNumberModel(30.0, -170.0, 170.0, 5.0));
        initVrSpinner = new JSpinner(new SpinnerNumberModel(0.0, -20.0, 20.0, 0.1));
        initOmegaSpinner = new JSpinner(new SpinnerNumberModel(0.0, -20.0, 20.0, 0.1));

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        JPanel form = new JPanel(new GridLayout(10, 2, 6, 6));
        form.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        form.add(new JLabel("Масса m (кг):"));
        form.add(massSpinner);
        form.add(new JLabel("Жёсткость k (Н/м):"));
        form.add(stiffnessSpinner);
        form.add(new JLabel("Длина покоя R0 (м):"));
        form.add(restLengthSpinner);
        form.add(new JLabel("Ускорение g (м/с²):"));
        form.add(gravitySpinner);
        form.add(new JLabel("Затухание b:"));
        form.add(dampingSpinner);
        form.add(new JLabel("Порог события R_max (м):"));
        form.add(maxStretchSpinner);
        form.add(new JLabel("Начальная длина R (м):"));
        form.add(initRSpinner);
        form.add(new JLabel("Начальный угол φ (град):"));
        form.add(initPhiSpinner);
        form.add(new JLabel("Начальная радиальная скорость vr (м/с):"));
        form.add(initVrSpinner);
        form.add(new JLabel("Начальная угловая скорость ω (рад/с):"));
        form.add(initOmegaSpinner);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        JButton applyParamsBtn = new JButton("Применить параметры");
        applyParamsBtn.addActionListener(e -> applyParams());
        JButton applyInitBtn = new JButton("Задать начальные условия");
        applyInitBtn.addActionListener(e -> applyInitialConditions());
        buttons.add(applyParamsBtn);
        buttons.add(applyInitBtn);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        bottom.add(buttons, BorderLayout.NORTH);
        bottom.add(statusLabel, BorderLayout.SOUTH);

        add(form, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        controller.addListener(this);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                controller.removeListener(ControlWindow.this);
            }
        });

        setResizable(false);
        pack();
        setLocationByPlatform(true);
    }

    private void applyParams() {
        SpringPendulumParams updated = new SpringPendulumParams(
                ((Number) massSpinner.getValue()).doubleValue(),
                ((Number) stiffnessSpinner.getValue()).doubleValue(),
                ((Number) restLengthSpinner.getValue()).doubleValue(),
                ((Number) gravitySpinner.getValue()).doubleValue(),
                ((Number) dampingSpinner.getValue()).doubleValue(),
                ((Number) maxStretchSpinner.getValue()).doubleValue()
        );
        controller.setParams(updated);
    }

    private void applyInitialConditions() {
        controller.setInitialConditions(
                ((Number) initRSpinner.getValue()).doubleValue(),
                Math.toRadians(((Number) initPhiSpinner.getValue()).doubleValue()),
                ((Number) initVrSpinner.getValue()).doubleValue(),
                ((Number) initOmegaSpinner.getValue()).doubleValue()
        );
    }

    @Override
    public void onStateUpdated(SpringPendulumState state) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(
                String.format("t = %.2f с | E = %.3f Дж", state.time(), state.totalEnergy())));
    }
}