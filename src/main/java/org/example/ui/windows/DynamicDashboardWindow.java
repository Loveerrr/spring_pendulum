package org.example.ui.windows;

import org.example.ui.components.RollingChartPanel;
import org.example.model.ModelCommands;
import org.example.model.ModelListener;
import org.example.model.SpringPendulumState;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToDoubleFunction;

public class DynamicDashboardWindow extends JFrame implements ModelListener {

    private record SensorItem(RollingChartPanel chart, ToDoubleFunction<SpringPendulumState> extractor) {}

    private enum MetricOption {
        LENGTH("Длина R(t), м", new Color(70, 130, 220), SpringPendulumState::r),
        ANGLE("Угол φ(t), град", new Color(220, 90, 110), s -> Math.toDegrees(s.phi())),
        SPEED("Скорость v(t), м/с", new Color(60, 170, 110), SpringPendulumState::speed),
        EK("Кинетическая энергия Ek, Дж", new Color(230, 140, 40), SpringPendulumState::kineticEnergy),
        EP("Потенциальная энергия Ep, Дж", new Color(150, 90, 200), SpringPendulumState::potentialEnergy),
        ETOTAL("Полная энергия E, Дж", new Color(50, 50, 50), SpringPendulumState::totalEnergy);

        final String label;
        final Color color;
        final ToDoubleFunction<SpringPendulumState> extractor;

        MetricOption(String label, Color color, ToDoubleFunction<SpringPendulumState> extractor) {
            this.label = label;
            this.color = color;
            this.extractor = extractor;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ModelCommands controller;
    private final JPanel gridPanel = new JPanel(new GridLayout(0, 2, 8, 8));
    private final List<SensorItem> activeSensors = new CopyOnWriteArrayList<>();

    public DynamicDashboardWindow(ModelCommands controller, int instanceNumber) {
        super("Динамическая панель датчиков #" + instanceNumber);
        this.controller = controller;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(6, 6));

        JComboBox<MetricOption> combo = new JComboBox<>(MetricOption.values());
        JButton addBtn = new JButton("+ Добавить датчик");
        addBtn.addActionListener(e -> addSensor((MetricOption) combo.getSelectedItem()));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.add(new JLabel("Параметр:"));
        toolbar.add(combo);
        toolbar.add(addBtn);

        gridPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        JScrollPane scrollPane = new JScrollPane(gridPanel);

        // Автоматическая компоновка: число столбцов зависит от ширины окна
        scrollPane.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int cols = Math.max(1, scrollPane.getViewport().getWidth() / 320);
                gridPanel.setLayout(new GridLayout(0, cols, 8, 8));
                gridPanel.revalidate();
            }
        });

        add(toolbar, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);

        // Добавим 2 датчика по умолчанию
        addSensor(MetricOption.LENGTH);
        addSensor(MetricOption.SPEED);

        controller.addListener(this);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                controller.removeListener(DynamicDashboardWindow.this);
            }
        });

        setSize(720, 480);
        setLocationByPlatform(true);
    }

    private void addSensor(MetricOption option) {
        if (option == null) return;

        RollingChartPanel chart = (option == MetricOption.LENGTH)
                ? new RollingChartPanel(
                        option.label,
                        option.color,
                        200,
                        controller.getParams().maxStretch(),
                        tv -> SwingUtilities.invokeLater(() -> setTitle(
                                String.format("Динамическая панель датчиков (R > R_max при t=%.2f с)", tv.time())))
                )
                : new RollingChartPanel(option.label, option.color, 200);
        SensorItem item = new SensorItem(chart, option.extractor);
        activeSensors.add(item);

        JPanel card = new JPanel(new BorderLayout());
        card.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));

        JButton removeBtn = new JButton("×");
        removeBtn.setMargin(new Insets(1, 6, 1, 6));
        removeBtn.addActionListener(e -> {
            activeSensors.remove(item);
            gridPanel.remove(card);
            gridPanel.revalidate();
            gridPanel.repaint();
        });

        JPanel header = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 2));
        header.add(removeBtn);

        card.add(header, BorderLayout.NORTH);
        card.add(chart, BorderLayout.CENTER);

        gridPanel.add(card);
        gridPanel.revalidate();
        gridPanel.repaint();
    }

    @Override
    public void onStateUpdated(SpringPendulumState state) {
        for (SensorItem item : activeSensors) {
            item.chart().addPoint(state.time(), item.extractor().applyAsDouble(state));
        }
    }
}