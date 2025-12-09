package com.alina.downloadmanager;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Утилиты: HEAD, merge, hex, deleteDir, fileName, формат размеров.
 */
public class FileUtils {
    public static String extractFileName(URL url) {
        String path = url.getPath();
        if (path == null || path.isEmpty()) return null;
        int idx = path.lastIndexOf('/');
        if (idx >= 0 && idx < path.length() - 1) {
            return path.substring(idx + 1);
        }
        return null;
    }

    public static String sanitizeFileName(String name) {
        if (name == null) return null;
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    public static long getContentLength(URL url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.connect();
            return conn.getContentLengthLong();
        } catch (IOException e) {
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void mergeChunks(Path tmpDir, int numberOfChunks, Path outputFile) throws IOException {
        try (OutputStream out = Files.newOutputStream(outputFile,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {

            for (int i = 0; i < numberOfChunks; i++) {
                Path chunk = tmpDir.resolve(String.format("chunk_%05d.tmp", i));
                try (InputStream in = Files.newInputStream(chunk)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                }
            }
        }
    }

    public static void deleteDirectory(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder())
                .forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {}
                });
        }
    }

    public static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    public static String humanReadableByteCountBin(long bytes) {
        long abs = Math.abs(bytes);
        if (abs < 1024) return bytes + " B";
        String[] units = {"KiB", "MiB", "GiB", "TiB"};
        int i = 0;
        double val = bytes;
        while (Math.abs(val) >= 1024 && i < units.length - 1) {
            val /= 1024;
            i++;
        }
        return String.format("%.2f %s", val, units[i]);
    }
}
