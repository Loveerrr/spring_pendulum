package org.example.ui.windows;

import org.example.ui.components.PendulumViewPanel;
import org.example.model.ModelCommands;
import org.example.model.ModelListener;
import org.example.model.SpringPendulumController;
import org.example.model.SpringPendulumState;
import tests.ModelTestSuite;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Supplier;

public class MainFrame extends JFrame implements ModelListener {

    private final ModelCommands controller;
    private final PendulumViewPanel mainPendulumPanel;
    private final JButton playPauseBtn = new JButton("▶ Старт");
    private final JLabel statusLabel = new JLabel("Готово к запуску (нажмите «Старт»)");
    private final JLabel eventLabel = new JLabel("События: нет");

    private ControlWindow controlWindow;
    private DynamicDashboardWindow dynamicWindow;
    private TrendsWindow trendsWindow;

    public MainFrame() {
        super("Пружинный маятник");
        this.controller = new SpringPendulumController();
        this.mainPendulumPanel = new PendulumViewPanel(520, 480, 2.5, 300);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        // 1. Верхняя панель: кнопки слева, индикатор событий по центру (не переносится)
        JPanel topBar = new JPanel(new BorderLayout(12, 0));
        topBar.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));

        JPanel buttonsGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));

        playPauseBtn.setPreferredSize(new Dimension(105, 34));
        playPauseBtn.setFocusPainted(false);
        playPauseBtn.addActionListener(e -> {
            if (controller.isRunning()) {
                controller.pause();
                updatePlayPauseButton(false);
            } else {
                controller.start();
                updatePlayPauseButton(true);
            }
        });

        JButton resetBtn = new JButton("↺ Сброс");
        resetBtn.setPreferredSize(new Dimension(100, 34));
        resetBtn.setFocusPainted(false);
        resetBtn.addActionListener(e -> {
            resetEventLabel();
            controller.reset();
            updatePlayPauseButton(false);
            mainPendulumPanel.clearTrail();
        });

        JButton clearTrailBtn = new JButton("Очистить след");
        clearTrailBtn.setPreferredSize(new Dimension(130, 34));
        clearTrailBtn.setFocusPainted(false);
        clearTrailBtn.addActionListener(e -> mainPendulumPanel.clearTrail());

        buttonsGroup.add(playPauseBtn);
        buttonsGroup.add(resetBtn);
        buttonsGroup.add(clearTrailBtn);

        resetEventLabel();
        eventLabel.setFont(new Font("SansSerif", Font.BOLD, 12));

        topBar.add(buttonsGroup, BorderLayout.WEST);
        topBar.add(eventLabel, BorderLayout.CENTER);

        // 2. Правая панель с уникальными инструментальными окнами
        JPanel sidePanel = new JPanel();
        sidePanel.setLayout(new BoxLayout(sidePanel, BoxLayout.Y_AXIS));
        sidePanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(0, 0, 0, 8),
                BorderFactory.createTitledBorder("Инструменты и окна")
        ));

        JButton openControlBtn = createSideButton("Параметры модели");
        JButton openDynamicBtn = createSideButton("Датчики и графики");
        JButton openTrendsBtn = createSideButton("Тренды (.bin / SQLite)");
        JButton runTestsBtn = createSideButton("Тестирование (4 теста)");

        openControlBtn.addActionListener(e -> controlWindow = toggleWindow(
                controlWindow, () -> new ControlWindow(controller, 1), () -> controlWindow = null));
        openDynamicBtn.addActionListener(e -> dynamicWindow = toggleWindow(
                dynamicWindow, () -> new DynamicDashboardWindow(controller, 1), () -> dynamicWindow = null));
        openTrendsBtn.addActionListener(e -> trendsWindow = toggleWindow(
                trendsWindow, () -> new TrendsWindow(controller, 1), () -> trendsWindow = null));
        runTestsBtn.addActionListener(e -> ModelTestSuite.runAndShowReport());

        sidePanel.add(Box.createVerticalStrut(6));
        sidePanel.add(openControlBtn);
        sidePanel.add(Box.createVerticalStrut(8));
        sidePanel.add(openDynamicBtn);
        sidePanel.add(Box.createVerticalStrut(8));
        sidePanel.add(openTrendsBtn);
        sidePanel.add(Box.createVerticalStrut(18));
        sidePanel.add(new JSeparator(SwingConstants.HORIZONTAL));
        sidePanel.add(Box.createVerticalStrut(12));
        sidePanel.add(runTestsBtn);
        sidePanel.add(Box.createVerticalGlue());

        // 3. Нижняя строка состояния
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));

        add(topBar, BorderLayout.NORTH);
        add(mainPendulumPanel, BorderLayout.CENTER);
        add(sidePanel, BorderLayout.EAST);
        add(statusLabel, BorderLayout.SOUTH);

        controller.addListener(this);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                controller.stop();
            }
        });

        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private void resetEventLabel() {
        eventLabel.setForeground(Color.DARK_GRAY);
        eventLabel.setText("События: нет");
    }

    private void updatePlayPauseButton(boolean running) {
        String target = running ? "⏸ Пауза" : "▶ Старт";
        if (!target.equals(playPauseBtn.getText())) {
            playPauseBtn.setText(target);
        }
    }

    /** Открывает окно, а при повторном клике сворачивает или разворачивает его. */
    private <T extends JFrame> T toggleWindow(T existing, Supplier<T> creator, Runnable clearRef) {
        if (existing == null || !existing.isDisplayable()) {
            T win = creator.get();
            win.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) {
                    clearRef.run();
                }
            });
            win.setVisible(true);
            return win;
        }
        if ((existing.getExtendedState() & Frame.ICONIFIED) != 0) {
            existing.setExtendedState(Frame.NORMAL);
            existing.toFront();
            existing.requestFocus();
        } else {
            existing.setExtendedState(Frame.ICONIFIED);
        }
        return existing;
    }

    private JButton createSideButton(String text) {
        JButton btn = new JButton(text);
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.setMaximumSize(new Dimension(200, 34));
        btn.setPreferredSize(new Dimension(190, 34));
        btn.setFocusPainted(false);
        return btn;
    }

    @Override
    public void onStateUpdated(SpringPendulumState state) {
        mainPendulumPanel.addState(state);
        boolean running = controller.isRunning();
        double damping = controller.getParams().damping();
        SwingUtilities.invokeLater(() -> {
            updatePlayPauseButton(running);
            statusLabel.setText(
                    String.format("t = %.2f с | R = %.2f м | φ = %.1f° | v = %.2f м/с | E = %.3f Дж | b = %.2f",
                            state.time(), state.r(), Math.toDegrees(state.phi()),
                            state.speed(), state.totalEnergy(), damping));
        });
    }

    @Override
    public void onModelEvent(String eventName, SpringPendulumState state) {
        SwingUtilities.invokeLater(() -> {
            if ("MAX_STRETCH_EXCEEDED".equals(eventName)) {
                eventLabel.setForeground(new Color(195, 35, 35));
                eventLabel.setText(String.format("⚠ Превышен порог R_max (при R = %.2f м)", state.r()));
            } else if ("STRETCH_NORMALIZED".equals(eventName)) {
                eventLabel.setForeground(new Color(30, 135, 65));
                eventLabel.setText(String.format("✓ Растяжение в норме (R = %.2f м)", state.r()));
            } else {
                eventLabel.setForeground(Color.DARK_GRAY);
                eventLabel.setText(String.format("Событие: %s (R = %.2f м)", eventName, state.r()));
            }
        });
    }
}