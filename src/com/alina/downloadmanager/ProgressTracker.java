package com.alina.downloadmanager;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Подсчёт и вывод прогресса для одного файла.
 */
public class ProgressTracker {
    private final String fileName;
    private final long totalSize;
    private final Map<Integer, Long> chunkProgress;
    private final AtomicLong lastTotal = new AtomicLong(0);
    private long lastTime = System.nanoTime();

    public ProgressTracker(String fileName, long totalSize, Map<Integer, Long> chunkProgress) {
        this.fileName = fileName;
        this.totalSize = totalSize;
        this.chunkProgress = chunkProgress;
    }

    public void printProgress() {
        long sum = chunkProgress.values().stream().mapToLong(Long::longValue).sum();
        double percent = totalSize > 0 ? (sum * 100.0 / totalSize) : 0.0;

        long now = System.nanoTime();
        long deltaBytes = sum - lastTotal.getAndSet(sum);
        double seconds = (now - lastTime) / 1e9;
        lastTime = now;

        double speed = seconds > 0 ? (deltaBytes / seconds) : 0.0;

        System.out.printf("%s: %.2f%% (%s / %s) Speed: %s/s\r",
                fileName,
                percent,
                FileUtils.humanReadableByteCountBin(sum),
                FileUtils.humanReadableByteCountBin(totalSize),
                FileUtils.humanReadableByteCountBin((long) speed));

        if (sum >= totalSize) {
            System.out.println();
        }
    }
}
