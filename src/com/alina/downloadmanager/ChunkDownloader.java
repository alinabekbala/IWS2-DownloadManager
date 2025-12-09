package com.alina.downloadmanager;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/**
 * Загружает диапазон байт (чанк) и гарантированно вызывает latch.countDown().
 */
public class ChunkDownloader implements Runnable {
    private final URL url;
    private final long start;
    private final long end;
    private final Path outFile;
    private final Map<Integer, Long> chunkProgress;
    private final int index;
    private final CountDownLatch latch;
    private final int maxRetries = 3;

    public ChunkDownloader(URL url, long start, long end, Path outFile,
                           Map<Integer, Long> chunkProgress, int index, CountDownLatch latch) {
        this.url = url;
        this.start = start;
        this.end = end;
        this.outFile = outFile;
        this.chunkProgress = chunkProgress;
        this.index = index;
        this.latch = latch;
    }

    @Override
    public void run() {
        try {
            int attempt = 0;
            while (attempt < maxRetries) {
                attempt++;
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestProperty("Range", "bytes=" + start + "-" + end);
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(15000);

                    int code = conn.getResponseCode();
                    if (code == HttpURLConnection.HTTP_PARTIAL || code == HttpURLConnection.HTTP_OK) {
                        try (InputStream in = conn.getInputStream();
                             OutputStream out = Files.newOutputStream(outFile,
                                     StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {

                            byte[] buffer = new byte[8192];
                            int read;
                            long total = 0;

                            while ((read = in.read(buffer)) != -1) {
                                out.write(buffer, 0, read);
                                total += read;
                                chunkProgress.put(index, total);
                            }
                            return; // успех
                        }
                    } else {
                        System.err.println("Chunk " + index + " got response " + code);
                    }
                } catch (IOException e) {
                    System.err.println("Chunk " + index + " attempt " + attempt + " failed: " + e.getMessage());
                } finally {
                    if (conn != null) conn.disconnect();
                }

                Thread.sleep(1000L * attempt);
            }

            System.err.println("Chunk " + index + " FAILED after " + maxRetries + " attempts.");

        } catch (Exception ex) {
            System.err.println("Chunk " + index + " error: " + ex.getMessage());
        } finally {
            latch.countDown();
        }
    }
}
