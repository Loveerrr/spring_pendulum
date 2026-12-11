package org.example.storage;

import org.example.model.TimedValue;
import org.example.model.TrendParameter;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class SqliteTrendStorage {

    private static final String DB_URL = "jdbc:sqlite:trends.db";

    public record SessionInfo(int id, String name, String createdAt) {
        @Override
        public String toString() {
            return String.format("#%d — %s (%s)", id, name, createdAt);
        }
    }

    private static Connection openConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        initTables(conn);
        return conn;
    }

    private static void initTables(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        created_at TEXT NOT NULL
                    )
                    """);
            st.execute("""
                    CREATE TABLE IF NOT EXISTS trend_points (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        session_id INTEGER NOT NULL,
                        param TEXT NOT NULL,
                        time REAL NOT NULL,
                        value REAL NOT NULL,
                        FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE
                    )
                    """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_points_session ON trend_points(session_id)");
        }
    }

    public static void saveSession(String sessionName, Map<TrendParameter, List<TimedValue>> trends) throws SQLException {
        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);

            int sessionId;
            String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO sessions(name, created_at) VALUES(?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, sessionName);
                ps.setString(2, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Не удалось получить ID сессии");
                    sessionId = keys.getInt(1);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO trend_points(session_id, param, time, value) VALUES(?, ?, ?, ?)")) {
                for (Map.Entry<TrendParameter, List<TimedValue>> entry : trends.entrySet()) {
                    String paramName = entry.getKey().name();
                    for (TimedValue tv : entry.getValue()) {
                        ps.setInt(1, sessionId);
                        ps.setString(2, paramName);
                        ps.setDouble(3, tv.time());
                        ps.setDouble(4, tv.value());
                        ps.addBatch();
                    }
                }
                ps.executeBatch();
            }

            conn.commit();
        }
    }

    public static List<SessionInfo> listSessions() throws SQLException {
        List<SessionInfo> list = new ArrayList<>();
        try (Connection conn = openConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, created_at FROM sessions ORDER BY id DESC")) {
            while (rs.next()) {
                list.add(new SessionInfo(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("created_at")
                ));
            }
        }
        return list;
    }

    public static Map<TrendParameter, List<TimedValue>> loadSession(int sessionId) throws SQLException {
        Map<TrendParameter, List<TimedValue>> result = new EnumMap<>(TrendParameter.class);
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT param, time, value FROM trend_points WHERE session_id = ? ORDER BY time ASC")) {
            ps.setInt(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TrendParameter param = TrendParameter.valueOf(rs.getString("param"));
                    result.computeIfAbsent(param, k -> new ArrayList<>())
                            .add(new TimedValue(rs.getDouble("time"), rs.getDouble("value")));
                }
            }
        }
        return result;
    }
}