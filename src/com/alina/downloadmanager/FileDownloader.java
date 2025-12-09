package com.alina.downloadmanager;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.*;
import java.net.URI;

/**
 * Загрузчик одного файла: HEAD → чанки → параллельная загрузка → сборка → валидация.
 */
public class FileDownloader {
    private final String urlString;
    private final int chunkThreads;
    private final int chunkSizeMB;
    private final Path downloadsDir = Paths.get("downloads");

    public FileDownloader(String urlString, int chunkThreads, int chunkSizeMB) {
        this.urlString = urlString;
        this.chunkThreads = Math.max(1, chunkThreads);
        this.chunkSizeMB = Math.max(1, chunkSizeMB);
    }

    public void download() throws Exception {
        URL url = URI.create(urlString).toURL();
        String fileName = FileUtils.sanitizeFileName(FileUtils.extractFileName(url));
        if (fileName == null || fileName.isEmpty()) {
            fileName = "download_" + System.currentTimeMillis();
        }
        Files.createDirectories(downloadsDir);
        System.out.println("Starting download: " + fileName + " from " + urlString);

        long fileSize = FileUtils.getContentLength(url);
        if (fileSize <= 0) {
            System.out.println("Could not determine file size. Falling back to single-thread download.");
            singleThreadDownload(url, downloadsDir.resolve(fileName));
            return;
        }

        long chunkSizeBytes = (long) chunkSizeMB * 1024L * 1024L;
        int numberOfChunks = (int) ((fileSize + chunkSizeBytes - 1) / chunkSizeBytes);

        System.out.printf("File size: %s (%d bytes). Chunks: %d of ~%s each.%n",
                FileUtils.humanReadableByteCountBin(fileSize), fileSize,
                numberOfChunks, FileUtils.humanReadableByteCountBin(chunkSizeBytes));

        Path tmpDir = downloadsDir.resolve(fileName + ".parts");
        if (!Files.exists(tmpDir)) Files.createDirectories(tmpDir);

        ExecutorService chunkExecutor = Executors.newFixedThreadPool(Math.min(numberOfChunks, chunkThreads));
        CountDownLatch latch = new CountDownLatch(numberOfChunks);
        ConcurrentHashMap<Integer, Long> chunkProgress = new ConcurrentHashMap<>();

        ProgressTracker tracker = new ProgressTracker(fileName, fileSize, chunkProgress);
        ScheduledExecutorService progressPrinter = Executors.newSingleThreadScheduledExecutor();
        progressPrinter.scheduleAtFixedRate(tracker::printProgress, 1, 1, TimeUnit.SECONDS);

        for (int i = 0; i < numberOfChunks; i++) {
            long start = i * chunkSizeBytes;
            long end = Math.min(fileSize - 1, (start + chunkSizeBytes - 1));
            Path chunkFile = tmpDir.resolve(String.format("chunk_%05d.tmp", i));
            chunkProgress.put(i, 0L);

            chunkExecutor.submit(new ChunkDownloader(url, start, end,
                    chunkFile, chunkProgress, i, latch));
        }

        latch.await();
        chunkExecutor.shutdown();
        progressPrinter.shutdownNow();
        tracker.printProgress();

        Path outputFile = downloadsDir.resolve(fileName);
        FileUtils.mergeChunks(tmpDir, numberOfChunks, outputFile);

        FileValidator validator = new FileValidator(url, outputFile);
        boolean sizeOk = validator.validateSize();
        String hash = validator.computeSha256();

        System.out.println("Validation for " + fileName + ": size " +
                (sizeOk ? "OK" : "FAILED") + ", SHA-256: " + hash);

        FileUtils.deleteDirectory(tmpDir);
    }

    private void singleThreadDownload(URL url, Path outputFile) throws IOException, NoSuchAlgorithmException {
        try (InputStream in = url.openStream();
             OutputStream out = Files.newOutputStream(outputFile,
                     StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {

            byte[] buffer = new byte[8192];
            int read;
            long total = 0;
            long lastPrint = System.nanoTime();

            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                total += read;

                long now = System.nanoTime();
                if (TimeUnit.NANOSECONDS.toMillis(now - lastPrint) > 1000) {
                    System.out.printf("Downloaded %s\r",
                            FileUtils.humanReadableByteCountBin(total));
                    lastPrint = now;
                }
            }
            System.out.println("\nSingle-thread download complete: " + outputFile);
        }
    }
}
