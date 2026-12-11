package org.example.ui.windows;

import org.example.model.ModelCommands;
import org.example.model.ModelListener;
import org.example.model.SpringPendulumState;
import org.example.ui.components.RollingChartPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class ChartsWindow extends JFrame implements ModelListener {

    private final ModelCommands controller;
    private final RollingChartPanel lengthChart;
    private final RollingChartPanel angleChart;
    private final JLabel thresholdLabel = new JLabel("Порог R_max не превышен");

    public ChartsWindow(ModelCommands controller, int instanceNumber) {
        super("Графики колебаний #" + instanceNumber);
        this.controller = controller;

        double maxStretch = controller.getParams().maxStretch();
        lengthChart = new RollingChartPanel(
                "Длина пружины R(t), м",
                new Color(70, 130, 220),
                250,
                maxStretch,
                tv -> SwingUtilities.invokeLater(() -> {
                    thresholdLabel.setForeground(new Color(195, 35, 35));
                    thresholdLabel.setText(String.format(
                            "Порог R_max превышен при t = %.2f с (R = %.2f м)", tv.time(), tv.value()));
                })
        );
        angleChart = new RollingChartPanel("Угол отклонения φ(t), град", new Color(220, 90, 110), 250);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(6, 6));

        JPanel chartsPanel = new JPanel(new GridLayout(2, 1, 6, 6));
        chartsPanel.add(lengthChart);
        chartsPanel.add(angleChart);

        thresholdLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        thresholdLabel.setForeground(Color.DARK_GRAY);

        add(chartsPanel, BorderLayout.CENTER);
        add(thresholdLabel, BorderLayout.SOUTH);

        controller.addListener(this);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                controller.removeListener(ChartsWindow.this);
            }
        });

        setSize(520, 480);
        setLocationByPlatform(true);
    }

    @Override
    public void onStateUpdated(SpringPendulumState state) {
        lengthChart.addPoint(state.time(), state.r());
        angleChart.addPoint(state.time(), Math.toDegrees(state.phi()));
    }
}
