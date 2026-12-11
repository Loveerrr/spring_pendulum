package org.example.ui.windows;

import org.example.model.TimedValue;
import org.example.model.ModelCommands;
import org.example.storage.BinaryTrendStorage;
import org.example.storage.SqliteTrendStorage;
import org.example.model.TrendParameter;
import org.example.storage.TrendRecorder;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.*;
import java.util.List;

public class TrendsWindow extends JFrame {

    private static final String MODE_SLIDING = "Скользящее окно";
    private static final String MODE_RANGE = "Заданный период";
    private static final String MODE_ALL = "Весь период";

    private final TrendRecorder recorder;
    private final Map<TrendParameter, JCheckBox> checkBoxes = new EnumMap<>(TrendParameter.class);
    private final JSpinner intervalSpinner = new JSpinner(new SpinnerNumberModel(50, 20, 5000, 10));

    private final JComboBox<String> periodModeBox = new JComboBox<>(new String[]{MODE_SLIDING, MODE_RANGE, MODE_ALL});
    private final JSpinner windowSpinner = new JSpinner(new SpinnerNumberModel(10.0, 1.0, 600.0, 1.0));
    private final JSpinner fromSpinner = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 10000.0, 1.0));
    private final JSpinner toSpinner = new JSpinner(new SpinnerNumberModel(15.0, 0.5, 10000.0, 1.0));

    private final JScrollBar timeScrollBar = new JScrollBar(Adjustable.HORIZONTAL, 0, 10000, 0, 10000);
    private boolean updatingScrollBar = false;
    private boolean followTail = true;

    private final JLabel statusLabel = new JLabel("Запись не активна");
    private final TrendPlotPanel plotPanel = new TrendPlotPanel();

    public TrendsWindow(ModelCommands controller, int instanceNumber) {
        super("Сбор и анализ трендов #" + instanceNumber);
        this.recorder = new TrendRecorder(controller);
        this.recorder.setOnDataUpdated(() -> SwingUtilities.invokeLater(this::onDataUpdated));

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        // Левая панель настроек
        JPanel sidePanel = new JPanel();
        sidePanel.setLayout(new BoxLayout(sidePanel, BoxLayout.Y_AXIS));
        sidePanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        // 1. Выбор параметров
        JPanel paramsPanel = new JPanel(new GridLayout(0, 1, 2, 2));
        paramsPanel.setBorder(BorderFactory.createTitledBorder("Параметры"));
        for (TrendParameter p : TrendParameter.values()) {
            JCheckBox cb = new JCheckBox(p.getTitle(), p == TrendParameter.R || p == TrendParameter.PHI);
            cb.setForeground(p.getColor());
            cb.addActionListener(e -> refreshPlot());
            checkBoxes.put(p, cb);
            paramsPanel.add(cb);
        }

        // 2. Управление записью
        JPanel pollPanel = new JPanel(new GridLayout(0, 1, 4, 4));
        pollPanel.setBorder(BorderFactory.createTitledBorder("Опрос модели"));
        pollPanel.add(new JLabel("Интервал опроса (мс):"));
        pollPanel.add(intervalSpinner);

        JButton startRecBtn = new JButton("● Начать запись");
        JButton stopRecBtn = new JButton("■ Остановить");
        JButton clearBtn = new JButton("Очистить");

        startRecBtn.addActionListener(e -> startRecording());
        stopRecBtn.addActionListener(e -> {
            recorder.stopRecording();
            statusLabel.setText("Запись остановлена");
        });
        clearBtn.addActionListener(e -> {
            recorder.clear();
            followTail = true;
            syncScrollBar(0.0, false);
            refreshPlot();
            statusLabel.setText("Данные очищены");
        });

        pollPanel.add(startRecBtn);
        pollPanel.add(stopRecBtn);
        pollPanel.add(clearBtn);

        // 3. Настройка временного окна отображения
        JPanel periodPanel = new JPanel(new GridLayout(0, 2, 4, 4));
        periodPanel.setBorder(BorderFactory.createTitledBorder("Отображение по времени"));
        periodPanel.add(new JLabel("Режим:"));
        periodPanel.add(periodModeBox);
        periodPanel.add(new JLabel("Ширина окна (с):"));
        periodPanel.add(windowSpinner);
        periodPanel.add(new JLabel("От (с):"));
        periodPanel.add(fromSpinner);
        periodPanel.add(new JLabel("До (с):"));
        periodPanel.add(toSpinner);

        periodModeBox.addActionListener(e -> {
            updatePeriodControlsState();
            syncScrollBar(recorder.getMaxRecordedTime(), followTail);
            refreshPlot();
        });
        windowSpinner.addChangeListener(e -> {
            syncScrollBar(recorder.getMaxRecordedTime(), followTail);
            refreshPlot();
        });
        fromSpinner.addChangeListener(e -> refreshPlot());
        toSpinner.addChangeListener(e -> refreshPlot());
        updatePeriodControlsState();

        // 4. Двоичный файл (.bin)
        JPanel binPanel = new JPanel(new GridLayout(1, 2, 4, 4));
        binPanel.setBorder(BorderFactory.createTitledBorder("Двоичный файл (.bin)"));
        JButton saveBinBtn = new JButton("Сохранить");
        JButton loadBinBtn = new JButton("Открыть");
        saveBinBtn.addActionListener(e -> saveToBin());
        loadBinBtn.addActionListener(e -> loadFromBin());
        binPanel.add(saveBinBtn);
        binPanel.add(loadBinBtn);

        // 5. База данных SQLite
        JPanel dbPanel = new JPanel(new GridLayout(1, 2, 4, 4));
        dbPanel.setBorder(BorderFactory.createTitledBorder("База данных SQLite"));
        JButton saveDbBtn = new JButton("Сохранить");
        JButton loadDbBtn = new JButton("Открыть");
        saveDbBtn.addActionListener(e -> saveToDb());
        loadDbBtn.addActionListener(e -> loadFromDb());
        dbPanel.add(saveDbBtn);
        dbPanel.add(loadDbBtn);

        sidePanel.add(paramsPanel);
        sidePanel.add(Box.createVerticalStrut(6));
        sidePanel.add(pollPanel);
        sidePanel.add(Box.createVerticalStrut(6));
        sidePanel.add(periodPanel);
        sidePanel.add(Box.createVerticalStrut(6));
        sidePanel.add(binPanel);
        sidePanel.add(Box.createVerticalStrut(6));
        sidePanel.add(dbPanel);

        JScrollPane sideScroll = new JScrollPane(
                sidePanel,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        sideScroll.setBorder(null);

        // Горизонтальная прокрутка времени под графиком
        timeScrollBar.setUnitIncrement(500);
        timeScrollBar.addAdjustmentListener(e -> {
            if (!updatingScrollBar) {
                int maxVal = timeScrollBar.getMaximum() - timeScrollBar.getVisibleAmount();
                followTail = (timeScrollBar.getValue() >= maxVal - 50);
                refreshPlot();
            }
        });

        // Прокрутка графика по времени колёсиком мыши
        plotPanel.addMouseWheelListener(e -> {
            if (timeScrollBar.isEnabled()) {
                int delta = e.getWheelRotation() * 1000;
                int next = Math.max(0, Math.min(
                        timeScrollBar.getMaximum() - timeScrollBar.getVisibleAmount(),
                        timeScrollBar.getValue() + delta));
                timeScrollBar.setValue(next);
            }
        });

        JPanel centerPanel = new JPanel(new BorderLayout(0, 4));
        centerPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 4, 8));
        centerPanel.add(plotPanel, BorderLayout.CENTER);
        centerPanel.add(timeScrollBar, BorderLayout.SOUTH);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));

        add(sideScroll, BorderLayout.WEST);
        add(centerPanel, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                recorder.shutdown();
            }
        });

        setSize(900, 640);
        setResizable(false);
        setLocationByPlatform(true);
    }

    private void updatePeriodControlsState() {
        String mode = (String) periodModeBox.getSelectedItem();
        boolean isSliding = MODE_SLIDING.equals(mode);
        windowSpinner.setEnabled(isSliding);
        timeScrollBar.setEnabled(isSliding);
        fromSpinner.setEnabled(MODE_RANGE.equals(mode));
        toSpinner.setEnabled(MODE_RANGE.equals(mode));
    }

    private void syncScrollBar(double maxRecordedSec, boolean stickToEnd) {
        double winSec = ((Number) windowSpinner.getValue()).doubleValue();
        int extentMs = Math.max(100, (int) Math.round(winSec * 1000.0));
        int totalMs = Math.max(extentMs, (int) Math.ceil(maxRecordedSec * 1000.0));
        int maxVal = Math.max(0, totalMs - extentMs);
        int currentVal = stickToEnd ? maxVal : Math.min(timeScrollBar.getValue(), maxVal);

        updatingScrollBar = true;
        try {
            timeScrollBar.setValues(currentVal, extentMs, 0, totalMs);
            timeScrollBar.setBlockIncrement(Math.max(200, extentMs / 2));
        } finally {
            updatingScrollBar = false;
        }
    }

    private List<TrendParameter> getSelectedParametersList() {
        List<TrendParameter> list = new ArrayList<>();
        for (Map.Entry<TrendParameter, JCheckBox> entry : checkBoxes.entrySet()) {
            if (entry.getValue().isSelected()) {
                list.add(entry.getKey());
            }
        }
        return list;
    }

    private void startRecording() {
        List<TrendParameter> selected = getSelectedParametersList();
        if (selected.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Выберите хотя бы один параметр!", "Внимание", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int interval = ((Number) intervalSpinner.getValue()).intValue();
        followTail = true;
        recorder.startRecording(EnumSet.copyOf(selected), interval);
        statusLabel.setText("Идёт запись (интервал " + interval + " мс)...");
    }

    private void onDataUpdated() {
        syncScrollBar(recorder.getMaxRecordedTime(), followTail);
        refreshPlot();
    }

    private void refreshPlot() {
        String mode = (String) periodModeBox.getSelectedItem();
        double maxRecorded = recorder.getMaxRecordedTime();
        double from;
        double to;

        if (MODE_SLIDING.equals(mode)) {
            double win = ((Number) windowSpinner.getValue()).doubleValue();
            from = timeScrollBar.getValue() / 1000.0;
            to = from + win;
        } else if (MODE_RANGE.equals(mode)) {
            from = ((Number) fromSpinner.getValue()).doubleValue();
            to = Math.max(from + 0.1, ((Number) toSpinner.getValue()).doubleValue());
        } else {
            from = 0.0;
            to = Math.max(1.0, maxRecorded);
        }

        List<TrendParameter> selected = getSelectedParametersList();
        Map<TrendParameter, List<TimedValue>> snapshot = selected.isEmpty()
                ? Map.of()
                : recorder.getSnapshot(EnumSet.copyOf(selected), Math.max(0.0, from - 0.3), to + 0.3);

        double intervalSec = ((Number) intervalSpinner.getValue()).doubleValue() / 1000.0;
        double gapThreshold = Math.max(1.0, intervalSec * 4.0);
        plotPanel.setData(selected, snapshot, from, to, gapThreshold);
    }

    private Map<TrendParameter, List<TimedValue>> getSelectedSnapshotForSave() {
        List<TrendParameter> selected = getSelectedParametersList();
        if (selected.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Выберите хотя бы один параметр для сохранения!",
                    "Внимание", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        Map<TrendParameter, List<TimedValue>> data =
                recorder.getSnapshot(EnumSet.copyOf(selected), 0, Double.MAX_VALUE);
        if (data.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Нет записанных данных для выбранных параметров.");
            return null;
        }
        return data;
    }

    private void saveToBin() {
        Map<TrendParameter, List<TimedValue>> data = getSelectedSnapshotForSave();
        if (data == null) return;

        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Бинарные тренды (*.bin)", "bin"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase().endsWith(".bin")) {
                file = new File(file.getAbsolutePath() + ".bin");
            }
            try {
                BinaryTrendStorage.save(file, data);
                statusLabel.setText("Сохранено в .bin: " + file.getName());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Ошибка сохранения: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void loadFromBin() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Бинарные тренды (*.bin)", "bin"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                Map<TrendParameter, List<TimedValue>> loaded = BinaryTrendStorage.load(chooser.getSelectedFile());
                applyLoadedData(loaded, "Открыто из .bin: " + chooser.getSelectedFile().getName());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Ошибка загрузки: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void saveToDb() {
        Map<TrendParameter, List<TimedValue>> data = getSelectedSnapshotForSave();
        if (data == null) return;

        String name = JOptionPane.showInputDialog(this, "Введите название записи для БД:", "Эксперимент 1");
        if (name == null || name.isBlank()) return;
        try {
            SqliteTrendStorage.saveSession(name.trim(), data);
            statusLabel.setText("Сохранено в БД SQLite: " + name.trim());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Ошибка БД: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadFromDb() {
        try {
            List<SqliteTrendStorage.SessionInfo> sessions = SqliteTrendStorage.listSessions();
            if (sessions.isEmpty()) {
                JOptionPane.showMessageDialog(this, "В базе данных пока нет сохранённых записей.");
                return;
            }
            SqliteTrendStorage.SessionInfo selected = (SqliteTrendStorage.SessionInfo) JOptionPane.showInputDialog(
                    this, "Выберите запись из БД:", "Открыть из SQLite",
                    JOptionPane.PLAIN_MESSAGE, null, sessions.toArray(), sessions.get(0));
            if (selected == null) return;

            Map<TrendParameter, List<TimedValue>> loaded = SqliteTrendStorage.loadSession(selected.id());
            applyLoadedData(loaded, "Открыто из БД SQLite: " + selected.name());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Ошибка БД: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void applyLoadedData(Map<TrendParameter, List<TimedValue>> loaded, String statusText) {
        recorder.loadData(loaded);
        for (Map.Entry<TrendParameter, JCheckBox> e : checkBoxes.entrySet()) {
            e.getValue().setSelected(loaded.containsKey(e.getKey()));
        }
        // Открываем в режиме скользящего окна с начала записи, чтобы можно было листать скроллбаром
        periodModeBox.setSelectedItem(MODE_SLIDING);
        updatePeriodControlsState();
        followTail = false;
        syncScrollBar(recorder.getMaxRecordedTime(), false);
        timeScrollBar.setValue(0);
        refreshPlot();
        statusLabel.setText(statusText);
    }

    /** Панель отрисовки трендов: для каждого выбранного параметра выделяется своя дорожка со своей шкалой Y. */
    private static class TrendPlotPanel extends JPanel {
        private List<TrendParameter> activeParams = List.of();
        private Map<TrendParameter, List<TimedValue>> data = Map.of();
        private double viewFrom = 0.0;
        private double viewTo = 10.0;
        private double gapThreshold = 1.0;

        TrendPlotPanel() {
            setBackground(Color.WHITE);
        }

        void setData(List<TrendParameter> activeParams, Map<TrendParameter, List<TimedValue>> data,
                     double viewFrom, double viewTo, double gapThreshold) {
            this.activeParams = activeParams;
            this.data = data;
            this.viewFrom = viewFrom;
            this.viewTo = Math.max(viewFrom + 0.1, viewTo);
            this.gapThreshold = gapThreshold;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int padL = 58, padR = 16, padT = 14, padB = 26;
            int plotW = w - padL - padR;
            int plotH = h - padT - padB;

            g2.setColor(Color.LIGHT_GRAY);
            g2.drawRect(padL, padT, plotW, plotH);

            // Общая шкала времени по оси X снизу
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g2.drawString(String.format("%.1f с", viewFrom), padL, h - 8);
            g2.drawString(String.format("%.1f с", (viewFrom + viewTo) / 2.0), padL + plotW / 2 - 15, h - 8);
            g2.drawString(String.format("%.1f с", viewTo), w - 52, h - 8);

            if (activeParams.isEmpty() || data.isEmpty()) {
                g2.setColor(Color.GRAY);
                g2.drawString("Выберите параметры, нажмите «Начать запись» или откройте запись из БД / .bin",
                        padL + 16, padT + plotH / 2);
                g2.dispose();
                return;
            }

            int tracksCount = activeParams.size();
            double trackHeight = (double) plotH / tracksCount;
            double spanT = viewTo - viewFrom;

            for (int idx = 0; idx < tracksCount; idx++) {
                TrendParameter param = activeParams.get(idx);
                int topY = padT + (int) Math.round(idx * trackHeight);
                int bottomY = padT + (int) Math.round((idx + 1) * trackHeight);
                int innerTop = topY + 18;
                int innerBottom = bottomY - 6;
                int innerH = Math.max(10, innerBottom - innerTop);

                // Разделительная линия между дорожками
                if (idx > 0) {
                    g2.setColor(new Color(220, 224, 232));
                    g2.drawLine(padL, topY, padL + plotW, topY);
                }

                // Заголовок дорожки
                g2.setColor(param.getColor());
                g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                g2.drawString("■ " + param.getTitle(), padL + 8, topY + 13);

                List<TimedValue> pts = data.getOrDefault(param, List.of());
                if (pts.isEmpty()) continue;

                double minV = Double.POSITIVE_INFINITY;
                double maxV = Double.NEGATIVE_INFINITY;
                for (TimedValue tv : pts) {
                    minV = Math.min(minV, tv.value());
                    maxV = Math.max(maxV, tv.value());
                }
                if (maxV - minV < 1e-6) {
                    minV -= 0.5;
                    maxV += 0.5;
                }

                // Подписи индивидуальной шкалы Y для этой дорожки
                g2.setColor(Color.DARK_GRAY);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
                g2.drawString(String.format("%.2f", maxV), 6, innerTop + 8);
                g2.drawString(String.format("%.2f", minV), 6, innerBottom);

                // Отрисовка кривой строго внутри своей дорожки
                Shape oldClip = g2.getClip();
                g2.setClip(padL, topY + 1, plotW, Math.max(1, bottomY - topY - 1));
                g2.setColor(param.getColor());
                g2.setStroke(new BasicStroke(2f));

                for (int i = 1; i < pts.size(); i++) {
                    TimedValue p1 = pts.get(i - 1);
                    TimedValue p2 = pts.get(i);
                    // Не соединяем прямой линией разрыв после паузы или сброса
                    if (p2.time() <= p1.time() || p2.time() - p1.time() > gapThreshold) continue;

                    int x1 = padL + (int) ((p1.time() - viewFrom) / spanT * plotW);
                    int x2 = padL + (int) ((p2.time() - viewFrom) / spanT * plotW);
                    int y1 = innerBottom - (int) ((p1.value() - minV) / (maxV - minV) * innerH);
                    int y2 = innerBottom - (int) ((p2.value() - minV) / (maxV - minV) * innerH);
                    g2.drawLine(x1, y1, x2, y2);
                }

                g2.setClip(oldClip);
            }

            g2.dispose();
        }
    }
}