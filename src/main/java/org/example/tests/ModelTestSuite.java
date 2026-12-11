package org.example.tests;

import org.example.model.*;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ModelTestSuite {

    public record TestResult(
            String name,
            boolean passed,
            String details,
            String yAxisLabel,
            Color color,
            List<TimedValue> series
    ) {}

    public static void runAndShowReport() {
        // запускаем тесты в фоновом потоке, чтобы гуи не зависал
        JDialog progress = new JDialog((Frame) null, "Выполнение тестов модели...", false);
        JLabel lbl = new JLabel("Идёт тестирование модели в реальном времени (~12 сек)...", SwingConstants.CENTER);
        lbl.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        progress.add(lbl);
        progress.pack();
        progress.setLocationRelativeTo(null);
        progress.setVisible(true);

        new Thread(() -> {
            List<TestResult> results = new ArrayList<>();
            results.add(testVerticalPeriod());
            results.add(testEnergyConservation2D());
            results.add(testRealtimeDampingCommand());
            results.add(testStretchThresholdEvents());

            SwingUtilities.invokeLater(() -> {
                progress.dispose();
                showReportWindow(results);
            });
        }, "Model-Tests-Thread").start();
    }

    // вертикальные колебания (phi = 0), сравнение периода с T = 2*pi*sqrt(m/k)
    private static TestResult testVerticalPeriod() {
        SpringPendulumController ctrl = new SpringPendulumController();
        double m = 1.0, k = 20.0, r0 = 1.0, g = 9.81;
        ctrl.setParams(new SpringPendulumParams(m, k, r0, g, 0.0, 3.0));
        ctrl.setInitialConditions(1.8, 0.0, 0.0, 0.0);

        List<TimedValue> rSeries = new CopyOnWriteArrayList<>();
        List<Double> maxPhiList = new CopyOnWriteArrayList<>();

        ctrl.addListener(s -> {
            rSeries.add(new TimedValue(s.time(), s.r()));
            maxPhiList.add(Math.abs(s.phi()));
        });

        ctrl.start();
        sleepQuietly(3500);
        ctrl.stop();

        // находим локальные максимумы R(t) для измерения периода
        List<Double> peakTimes = new ArrayList<>();
        for (int i = 1; i < rSeries.size() - 1; i++) {
            double prev = rSeries.get(i - 1).value();
            double curr = rSeries.get(i).value();
            double next = rSeries.get(i + 1).value();
            if (curr > prev && curr >= next && curr > 1.6) {
                peakTimes.add(rSeries.get(i).time());
            }
        }

        double theoreticalT = 2.0 * Math.PI * Math.sqrt(m / k);
        double measuredT = peakTimes.size() >= 2 ? (peakTimes.get(1) - peakTimes.get(0)) : -1.0;
        double relError = measuredT > 0 ? Math.abs(measuredT - theoreticalT) / theoreticalT * 100.0 : 100.0;
        double maxPhi = maxPhiList.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);

        boolean passed = measuredT > 0 && relError < 2.0 && maxPhi < 1e-6;
        String details = String.format(
                "T_теор = %.4f с, T_изм = %.4f с (погрешность %.2f%%), max|φ| = %.6f рад",
                theoreticalT, measuredT, relError, maxPhi);

        return new TestResult("Тест 1: Период вертикальных колебаний", passed, details,
                "R(t), м", new Color(65, 125, 220), rSeries);
    }

    // закон сохранения энергии при связанных колебаниях без затухания
    private static TestResult testEnergyConservation2D() {
        SpringPendulumController ctrl = new SpringPendulumController();
        ctrl.setParams(new SpringPendulumParams(1.0, 20.0, 1.0, 9.81, 0.0, 3.0));
        ctrl.setInitialConditions(1.5, Math.toRadians(30), 0.0, 0.0);

        List<TimedValue> eSeries = new CopyOnWriteArrayList<>();
        ctrl.addListener(s -> eSeries.add(new TimedValue(s.time(), s.totalEnergy())));

        ctrl.start();
        sleepQuietly(3000);
        ctrl.stop();

        double minE = eSeries.stream().mapToDouble(TimedValue::value).min().orElse(0.0);
        double maxE = eSeries.stream().mapToDouble(TimedValue::value).max().orElse(0.0);
        double e0 = eSeries.isEmpty() ? 1.0 : eSeries.get(0).value();
        double driftPct = Math.abs(maxE - minE) / Math.max(1e-6, Math.abs(e0)) * 100.0;

        boolean passed = !eSeries.isEmpty() && driftPct < 0.1;
        String details = String.format(
                "E0 = %.4f Дж, дрейф ΔE = %.6f Дж (%.4f%%)", e0, maxE - minE, driftPct);

        return new TestResult("Тест 2: Сохранение энергии (2D, b=0)", passed, details,
                "E(t), Дж", new Color(55, 165, 105), eSeries);
    }

    // управляющее воздействие в реал времени, включение затухания на 1.5 с
    private static TestResult testRealtimeDampingCommand() {
        SpringPendulumController ctrl = new SpringPendulumController();
        SpringPendulumParams undamped = new SpringPendulumParams(1.0, 20.0, 1.0, 9.81, 0.0, 3.0);
        SpringPendulumParams damped = new SpringPendulumParams(1.0, 20.0, 1.0, 9.81, 1.5, 3.0);

        ctrl.setParams(undamped);
        ctrl.setInitialConditions(1.7, Math.toRadians(25), 0.0, 0.0);

        List<TimedValue> eSeries = new CopyOnWriteArrayList<>();
        ctrl.addListener(s -> eSeries.add(new TimedValue(s.time(), s.totalEnergy())));

        ctrl.start();
        sleepQuietly(1500);
        double energyBeforeCmd = ctrl.getCurrentState().totalEnergy();

        // упр событие в реальном времени, включаем затухание
        ctrl.setParams(damped);
        sleepQuietly(2000);
        double energyAfterCmd = ctrl.getCurrentState().totalEnergy();
        ctrl.stop();

        boolean passed = energyAfterCmd < energyBeforeCmd - 0.5;
        String details = String.format(
                "До команды (b=0): E = %.3f Дж → после включения b=1.5: E = %.3f Дж (падение %.3f Дж)",
                energyBeforeCmd, energyAfterCmd, energyBeforeCmd - energyAfterCmd);

        return new TestResult("Тест 3: Включение затухания в реальном времени", passed, details,
                "E(t), Дж", new Color(230, 140, 40), eSeries);
    }

    // проверка генерации событий превышения и нормализации порога растяжения
    private static TestResult testStretchThresholdEvents() {
        SpringPendulumController ctrl = new SpringPendulumController();
        ctrl.setParams(new SpringPendulumParams(1.0, 20.0, 1.0, 9.81, 0.0, 1.6));
        // стартуем ниже порога 1.6 м со скоростью вниз, чтобы пробить порог и вернуться
        ctrl.setInitialConditions(1.2, 0.0, 2.5, 0.0);

        List<TimedValue> rSeries = new CopyOnWriteArrayList<>();
        List<String> events = new CopyOnWriteArrayList<>();

        ctrl.addListener(new ModelListener() {
            @Override
            public void onStateUpdated(SpringPendulumState s) {
                rSeries.add(new TimedValue(s.time(), s.r()));
            }

            @Override
            public void onModelEvent(ModelEvent event, SpringPendulumState s) {
                events.add(event.name() + "@" + String.format("%.2fс", s.time()));
            }
        });

        ctrl.start();
        sleepQuietly(2000);
        ctrl.stop();

        boolean hasExceeded = events.stream().anyMatch(e -> e.startsWith(ModelEvent.MAX_STRETCH_EXCEEDED.name()));
        boolean hasNormalized = events.stream().anyMatch(e -> e.startsWith(ModelEvent.STRETCH_NORMALIZED.name()));
        boolean passed = hasExceeded && hasNormalized;

        String details = "Зафиксированные события: " + (events.isEmpty() ? "нет" : String.join(", ", events));
        return new TestResult("Тест 4: События порога растяжения (max=1.6 м)", passed, details,
                "R(t), м", new Color(220, 85, 110), rSeries);
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static void showReportWindow(List<TestResult> results) {
        JFrame frame = new JFrame("Отчёт о тестировании адекватности модели (Компонента 3)");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setLayout(new BorderLayout(8, 8));

        // графики
        JPanel chartsGrid = new JPanel(new GridLayout(2, 2, 8, 8));
        chartsGrid.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        for (TestResult r : results) {
            chartsGrid.add(new StaticChartPanel(r));
        }

        // отчет
        StringBuilder sb = new StringBuilder();
        long passedCount = results.stream().filter(TestResult::passed).count();
        for (TestResult r : results) {
            sb.append(r.passed() ? "[OK]   " : "[FAIL] ")
                    .append(r.name()).append("\n       ").append(r.details()).append("\n");
        }
        sb.append("\nИТОГОВЫЙ ВЫВОД: пройдено ").append(passedCount).append(" из ").append(results.size())
                .append(" тестов. ");
        if (passedCount == results.size()) {
            sb.append("Модель адекватна физическому процессу колебаний груза на пружине: "
                    + "период совпадает с аналитическим, энергия сохраняется с высокой точностью, "
                    + "управляющие команды и пороговые события отрабатывают корректно.");
        } else {
            sb.append("Обнаружены отклонения, требуется проверка параметров интегрирования.");
        }

        JTextArea reportArea = new JTextArea(sb.toString(), 9, 80);
        reportArea.setEditable(false);
        reportArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        reportArea.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        frame.add(chartsGrid, BorderLayout.CENTER);
        frame.add(new JScrollPane(reportArea), BorderLayout.SOUTH);

        frame.setSize(940, 680);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    // панель для отрисовки графика теста
    private static class StaticChartPanel extends JPanel {
        private final TestResult result;

        StaticChartPanel(TestResult result) {
            this.result = result;
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            int padL = 54, padR = 16, padT = 28, padB = 26;
            int plotW = w - padL - padR;
            int plotH = h - padT - padB;

            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            g2.setColor(result.passed() ? new Color(30, 130, 60) : Color.RED);
            g2.drawString((result.passed() ? "✓ " : "✗ ") + result.name(), 10, 18);

            g2.setColor(Color.LIGHT_GRAY);
            g2.drawRect(padL, padT, plotW, plotH);

            List<TimedValue> pts = result.series();
            if (pts.size() < 2) {
                g2.dispose();
                return;
            }

            double minT = pts.get(0).time();
            double maxT = pts.get(pts.size() - 1).time();
            double minV = pts.stream().mapToDouble(TimedValue::value).min().orElse(0);
            double maxV = pts.stream().mapToDouble(TimedValue::value).max().orElse(1);
            if (maxT - minT < 1e-6) maxT = minT + 1.0;
            if (maxV - minV < 1e-4) {
                minV -= 0.1;
                maxV += 0.1;
            }

            g2.setColor(Color.GRAY);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
            g2.drawString(String.format("%.2f", maxV), 4, padT + 10);
            g2.drawString(String.format("%.2f", minV), 4, padT + plotH);
            g2.drawString(String.format("%.1f с", minT), padL, h - 8);
            g2.drawString(String.format("%.1f с", maxT), w - 45, h - 8);

            g2.setColor(result.color());
            g2.setStroke(new BasicStroke(2f));
            for (int i = 1; i < pts.size(); i++) {
                TimedValue p1 = pts.get(i - 1);
                TimedValue p2 = pts.get(i);
                int x1 = padL + (int) ((p1.time() - minT) / (maxT - minT) * plotW);
                int x2 = padL + (int) ((p2.time() - minT) / (maxT - minT) * plotW);
                int y1 = padT + plotH - (int) ((p1.value() - minV) / (maxV - minV) * plotH);
                int y2 = padT + plotH - (int) ((p2.value() - minV) / (maxV - minV) * plotH);
                g2.drawLine(x1, y1, x2, y2);
            }
            g2.dispose();
        }
    }
}
