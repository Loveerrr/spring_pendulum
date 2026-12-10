package org.example.ui;

import org.example.ui.components.PendulumViewPanel;
import org.example.model.ModelCommands;
import org.example.model.ModelListener;
import org.example.model.SpringPendulumState;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class AnimationWindow extends JFrame implements ModelListener {

    private final ModelCommands controller;
    private final PendulumViewPanel pendulumPanel;
    private final JLabel eventLabel = new JLabel("События: нет");

    public AnimationWindow(ModelCommands controller, int instanceNumber) {
        super("Анимация маятника #" + instanceNumber);
        this.controller = controller;
        this.pendulumPanel = new PendulumViewPanel(460, 440, 2.5, 300);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton clearBtn = new JButton("Очистить траекторию");
        clearBtn.addActionListener(e -> pendulumPanel.clearTrail());
        topBar.add(clearBtn);
        topBar.add(eventLabel);

        add(topBar, BorderLayout.NORTH);
        add(pendulumPanel, BorderLayout.CENTER);

        controller.addListener(this);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                controller.removeListener(AnimationWindow.this);
            }
        });

        pack();
        setLocationByPlatform(true);
    }

    @Override
    public void onStateUpdated(SpringPendulumState state) {
        pendulumPanel.addState(state);
    }

    @Override
    public void onModelEvent(String eventName, SpringPendulumState state) {
        SwingUtilities.invokeLater(() ->
                eventLabel.setText(String.format("Событие: %s (R=%.2f м)", eventName, state.r())));
    }
}