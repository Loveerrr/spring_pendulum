package org.example.ui.components;

import org.example.model.TimedValue;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

public class RollingChartPanel extends JPanel {

    private final String title;
    private final Color lineColor;
    private final int maxPoints;
    private final Deque<TimedValue> points = new ArrayDeque<>();

    private double alertThreshold = Double.POSITIVE_INFINITY;
    private Consumer<TimedValue> thresholdListener;

    public RollingChartPanel(String title, Color lineColor, int maxPoints) {
        this.title = title;
        this.lineColor = lineColor;
        this.maxPoints = maxPoints;
        setPreferredSize(new Dimension(420, 200));
        setBackground(Color.WHITE);
    }

    public void setThresholdListener(double threshold, Consumer<TimedValue> listener) {
        this.alertThreshold = threshold;
        this.thresholdListener = listener;
    }

    public synchronized void addPoint(double time, double value) {
        TimedValue tv = new TimedValue(time, value);
        points.addLast(tv);
        while (points.size() > maxPoints) {
            points.removeFirst();
        }
        if (value > alertThreshold && thresholdListener != null) {
            thresholdListener.accept(tv);
        }
        SwingUtilities.invokeLater(this::repaint);
    }

    public synchronized void clear() {
        points.clear();
        SwingUtilities.invokeLater(this::repaint);
    }

    // возвращает время и значение N последних точек
    public synchronized List<TimedValue> getLastPoints(int n) {
        List<TimedValue> all = new ArrayList<>(points);
        int from = Math.max(0, all.size() - n);
        return new ArrayList<>(all.subList(from, all.size()));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int padLeft = 48, padRight = 15, padTop = 26, padBottom = 25;
        int plotW = w - padLeft - padRight;
        int plotH = h - padTop - padBottom;

        // заголовок
        g2.setColor(Color.DARK_GRAY);
        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        g2.drawString(title, padLeft, 17);

        // рамка графика
        g2.setColor(Color.LIGHT_GRAY);
        g2.drawRect(padLeft, padTop, plotW, plotH);

        List<TimedValue> copy;
        synchronized (this) {
            copy = new ArrayList<>(points);
        }

        if (copy.size() < 2) {
            g2.dispose();
            return;
        }

        double minVal = copy.stream().mapToDouble(TimedValue::value).min().orElse(0);
        double maxVal = copy.stream().mapToDouble(TimedValue::value).max().orElse(1);
        if (Math.abs(maxVal - minVal) < 1e-6) {
            minVal -= 0.5;
            maxVal += 0.5;
        }

        // подписи y
        g2.setColor(Color.GRAY);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2.drawString(String.format("%.2f", maxVal), 4, padTop + 10);
        g2.drawString(String.format("%.2f", minVal), 4, padTop + plotH);

        // линия графика
        g2.setColor(lineColor);
        g2.setStroke(new BasicStroke(2f));
        for (int i = 1; i < copy.size(); i++) {
            int x1 = padLeft + (int) ((double) (i - 1) / (maxPoints - 1) * plotW);
            int x2 = padLeft + (int) ((double) i / (maxPoints - 1) * plotW);
            int y1 = padTop + plotH - (int) ((copy.get(i - 1).value() - minVal) / (maxVal - minVal) * plotH);
            int y2 = padTop + plotH - (int) ((copy.get(i).value() - minVal) / (maxVal - minVal) * plotH);
            g2.drawLine(x1, y1, x2, y2);
        }

        // подписи х
        g2.setColor(Color.GRAY);
        g2.drawString(String.format("%.1f с", copy.get(0).time()), padLeft, h - 8);
        g2.drawString(String.format("%.1f с", copy.get(copy.size() - 1).time()), w - 45, h - 8);

        g2.dispose();
    }
}