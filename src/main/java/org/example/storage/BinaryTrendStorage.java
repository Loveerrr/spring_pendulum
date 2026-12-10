package org.example.storage;

import org.example.model.TimedValue;
import org.example.model.TrendParameter;

import java.io.*;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class BinaryTrendStorage {

    private static final int MAGIC = 0x54524E44; // TRND
    private static final int VERSION = 1;

    public static void save(File file, Map<TrendParameter, List<TimedValue>> trends) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeInt(trends.size());

            for (Map.Entry<TrendParameter, List<TimedValue>> entry : trends.entrySet()) {
                out.writeUTF(entry.getKey().name());
                List<TimedValue> points = entry.getValue();
                out.writeInt(points.size());
                for (TimedValue tv : points) {
                    out.writeDouble(tv.time());
                    out.writeDouble(tv.value());
                }
            }
        }
    }

    public static Map<TrendParameter, List<TimedValue>> load(File file) throws IOException {
        Map<TrendParameter, List<TimedValue>> result = new EnumMap<>(TrendParameter.class);
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            int magic = in.readInt();
            if (magic != MAGIC) {
                throw new IOException("Неверный формат двоичного файла трендов");
            }
            int version = in.readInt();
            if (version != VERSION) {
                throw new IOException("Неподдерживаемая версия файла: " + version);
            }

            int paramCount = in.readInt();
            for (int i = 0; i < paramCount; i++) {
                TrendParameter param = TrendParameter.valueOf(in.readUTF());
                int pointCount = in.readInt();
                List<TimedValue> points = new ArrayList<>(pointCount);
                for (int j = 0; j < pointCount; j++) {
                    double t = in.readDouble();
                    double v = in.readDouble();
                    points.add(new TimedValue(t, v));
                }
                result.put(param, points);
            }
        }
        return result;
    }
}