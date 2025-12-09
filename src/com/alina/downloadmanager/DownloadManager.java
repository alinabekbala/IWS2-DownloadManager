package com.alina.downloadmanager;

import java.util.List;
import java.util.concurrent.*;

/**
 * Управляет очередью файлов (лимит одновременных файлов).
 */
public class DownloadManager {
    private final ExecutorService fileExecutor;
    private final int maxConcurrentFiles;

    public DownloadManager(int maxConcurrentFiles) {
        this.maxConcurrentFiles = Math.max(1, maxConcurrentFiles);
        this.fileExecutor = Executors.newFixedThreadPool(this.maxConcurrentFiles);
    }

    public void downloadAll(List<String> urls, int chunkThreads, int chunkSizeMB) throws InterruptedException {
        CountDownLatch allFilesLatch = new CountDownLatch(urls.size());
        for (String url : urls) {
            fileExecutor.submit(() -> {
                try {
                    FileDownloader downloader = new FileDownloader(url, chunkThreads, chunkSizeMB);
                    downloader.download();
                } catch (Exception e) {
                    System.err.println("Error downloading " + url + ": " + e.getMessage());
                    e.printStackTrace();
                } finally {
                    allFilesLatch.countDown();
                }
            });
        }

        allFilesLatch.await();
    }

    public void shutdown() {
        fileExecutor.shutdown();
        try {
            if (!fileExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                fileExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            fileExecutor.shutdownNow();
        }
    }
}
