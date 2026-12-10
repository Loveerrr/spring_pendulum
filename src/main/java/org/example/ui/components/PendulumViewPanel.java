package org.example.ui.components;

import org.example.model.SpringPendulumState;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class PendulumViewPanel extends JPanel {

    private static final double MIN_SCALE = 8.0;
    private static final double MAX_SCALE = 800.0;

    private final double baseRangeMeters;
    private final double defaultScalePx;
    private final int maxTrailPoints;
    private final Deque<Point2D.Double> trail = new ArrayDeque<>();

    private SpringPendulumState currentState;

    private double scalePx;
    private double panOffsetX = 0.0;
    private double panOffsetY = 0.0;
    private Point lastDragPoint;

    public PendulumViewPanel(int width, int height, double rangeMeters, int maxTrailPoints) {
        this.baseRangeMeters = rangeMeters;
        this.maxTrailPoints = maxTrailPoints;
        this.defaultScalePx = Math.max(40.0, (height * 0.78) / rangeMeters);
        this.scalePx = defaultScalePx;

        setPreferredSize(new Dimension(width, height));
        setBackground(Color.WHITE);

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    lastDragPoint = e.getPoint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (lastDragPoint != null) {
                    panOffsetX += e.getX() - lastDragPoint.x;
                    panOffsetY += e.getY() - lastDragPoint.y;
                    lastDragPoint = e.getPoint();
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                lastDragPoint = null;
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    resetView();
                }
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                double rotation = e.getPreciseWheelRotation();
                if (rotation == 0.0) {
                    rotation = e.getWheelRotation();
                }
                double factor = Math.pow(1.12, -rotation);
                zoomAtPoint(factor, e.getX(), e.getY());
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
        addMouseWheelListener(mouseHandler);
    }

    private void zoomAtPoint(double factor, double pivotX, double pivotY) {
        double newScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scalePx * factor));
        if (Math.abs(newScale - scalePx) < 1e-6) return;

        double baseOriginX = getWidth() / 2.0;
        double baseOriginY = getHeight() * 0.16;
        double originX = baseOriginX + panOffsetX;
        double originY = baseOriginY + panOffsetY;

        double worldX = (pivotX - originX) / scalePx;
        double worldY = (originY - pivotY) / scalePx;

        scalePx = newScale;
        panOffsetX = pivotX - baseOriginX - worldX * scalePx;
        panOffsetY = pivotY - baseOriginY + worldY * scalePx;

        repaint();
    }

    public synchronized void resetView() {
        panOffsetX = 0.0;
        panOffsetY = 0.0;

        double targetRange = baseRangeMeters;
        if (currentState != null && currentState.r() * 1.15 > targetRange) {
            targetRange = currentState.r() * 1.15;
        }
        int h = getHeight() > 0 ? getHeight() : 480;
        scalePx = Math.max(MIN_SCALE, Math.min(defaultScalePx, (h * 0.78) / targetRange));

        repaint();
    }

    public synchronized void addState(SpringPendulumState state) {
        this.currentState = state;
        trail.addLast(new Point2D.Double(state.x(), state.y()));
        while (trail.size() > maxTrailPoints) {
            trail.removeFirst();
        }
        SwingUtilities.invokeLater(this::repaint);
    }

    public synchronized void clearTrail() {
        trail.clear();
        SwingUtilities.invokeLater(this::repaint);
    }

    // возвращает N последних координат
    public synchronized List<Point2D.Double> getLastPoints(int n) {
        List<Point2D.Double> all = new ArrayList<>(trail);
        int from = Math.max(0, all.size() - n);
        return new ArrayList<>(all.subList(from, all.size()));
    }

    private double chooseNiceGridStep(double scale) {
        double targetPx = 65.0;
        double rawStep = targetPx / scale;
        double[] niceSteps = {0.1, 0.2, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0};
        for (double step : niceSteps) {
            if (step >= rawStep) return step;
        }
        return 50.0;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        double scale = this.scalePx;
        int originX = (int) Math.round(w / 2.0 + panOffsetX);
        int originY = (int) Math.round(h * 0.16 + panOffsetY);

        // координатная сетка
        double stepM = chooseNiceGridStep(scale);
        double minWorldX = -originX / scale;
        double maxWorldX = (w - originX) / scale;
        double minWorldY = (originY - h) / scale;
        double maxWorldY = originY / scale;

        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        double startX = Math.floor(minWorldX / stepM) * stepM;
        for (double wx = startX; wx <= maxWorldX; wx += stepM) {
            int gx = originX + (int) Math.round(wx * scale);
            g2.setColor(new Color(235, 238, 245));
            g2.drawLine(gx, 0, gx, h);
        }

        double startY = Math.floor(minWorldY / stepM) * stepM;
        for (double wy = startY; wy <= maxWorldY; wy += stepM) {
            int gy = originY - (int) Math.round(wy * scale);
            g2.setColor(new Color(235, 238, 245));
            g2.drawLine(0, gy, w, gy);
            if (Math.abs(wy) > 1e-6) {
                g2.setColor(new Color(165, 170, 180));
                g2.drawString(String.format("%.1f м", -wy), originX + 6, gy - 2);
            }
        }

        // оси
        g2.setColor(Color.LIGHT_GRAY);
        g2.drawLine(originX, 0, originX, h);
        g2.drawLine(0, originY, w, originY);

        // потолок
        g2.setColor(Color.DARK_GRAY);
        g2.setStroke(new BasicStroke(3f));
        g2.drawLine(originX - 40, originY, originX + 40, originY);

        List<Point2D.Double> pointsCopy;
        SpringPendulumState stateCopy;
        synchronized (this) {
            pointsCopy = new ArrayList<>(trail);
            stateCopy = currentState;
        }

        // траектория
        if (pointsCopy.size() > 1) {
            g2.setStroke(new BasicStroke(1.8f));
            for (int i = 1; i < pointsCopy.size(); i++) {
                float alpha = (float) i / pointsCopy.size();
                g2.setColor(new Color(90, 155, 230, (int) (alpha * 220)));
                Point2D.Double p1 = pointsCopy.get(i - 1);
                Point2D.Double p2 = pointsCopy.get(i);
                int x1 = originX + (int) (p1.x * scale);
                int y1 = originY - (int) (p1.y * scale);
                int x2 = originX + (int) (p2.x * scale);
                int y2 = originY - (int) (p2.y * scale);
                g2.drawLine(x1, y1, x2, y2);
            }
        }

        if (stateCopy != null) {
            int bobX = originX + (int) (stateCopy.x() * scale);
            int bobY = originY - (int) (stateCopy.y() * scale);

            // пружина
            double pixelLen = Math.hypot(bobX - originX, bobY - originY);
            int coils = Math.max(12, Math.min(32, (int) (pixelLen / 18)));
            drawSpring(g2, originX, originY, bobX, bobY, coils, 10);

            // грузик
            int radius = 14;
            g2.setColor(new Color(230, 100, 130));
            g2.fillOval(bobX - radius, bobY - radius, radius * 2, radius * 2);
            g2.setColor(new Color(140, 40, 65));
            g2.setStroke(new BasicStroke(2f));
            g2.drawOval(bobX - radius, bobY - radius, radius * 2, radius * 2);
        }

        g2.dispose();
    }

    private void drawSpring(Graphics2D g2, int x1, int y1, int x2, int y2, int coils, int amplitude) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len < 1) return;

        double ux = dx / len;
        double uy = dy / len;
        double px = -uy;
        double py = ux;

        g2.setColor(new Color(70, 80, 95));
        g2.setStroke(new BasicStroke(2f));

        int prevX = x1;
        int prevY = y1;
        for (int i = 1; i <= coils; i++) {
            double frac = (double) i / (coils + 1);
            double offset = (i % 2 == 0 ? 1 : -1) * amplitude;
            int nx = (int) (x1 + dx * frac + px * offset);
            int ny = (int) (y1 + dy * frac + py * offset);
            g2.drawLine(prevX, prevY, nx, ny);
            prevX = nx;
            prevY = ny;
        }
        g2.drawLine(prevX, prevY, x2, y2);
    }
}