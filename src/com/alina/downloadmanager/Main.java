package com.alina.downloadmanager;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Точка входа. Разбор аргументов командной строки.
 */
public class Main {
    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Usage: java Main <URL1> <URL2> ... [--chunk-threads=4] [--chunk-size=1] [--max-files=2]");
            return;
        }

        List<String> urls = new ArrayList<>();
        int chunkThreads = 4;
        int chunkSizeMB = 1;
        int maxFiles = 2;

        for (String arg : args) {
            if (arg.startsWith("--chunk-threads=") || arg.startsWith("-t=")) {
                chunkThreads = Integer.parseInt(arg.split("=", 2)[1]);
            } else if (arg.startsWith("--chunk-size=") || arg.startsWith("-c=")) {
                chunkSizeMB = Integer.parseInt(arg.split("=", 2)[1]);
            } else if (arg.startsWith("--max-files=") || arg.startsWith("-f=")) {
                maxFiles = Integer.parseInt(arg.split("=", 2)[1]);
            } else {
                urls.add(arg);
            }
        }

        if (urls.isEmpty()) {
            System.out.println("No URLs provided.");
            return;
        }

        System.out.println("Starting downloads:");
        System.out.println("URLs: " + urls.stream().collect(Collectors.joining(", ")));
        System.out.printf("chunkThreads=%d, chunkSizeMB=%d, maxFiles=%d%n", chunkThreads, chunkSizeMB, maxFiles);

        DownloadManager manager = new DownloadManager(maxFiles);
        try {
            manager.downloadAll(urls, chunkThreads, chunkSizeMB);
        } catch (InterruptedException e) {
            System.err.println("Download interrupted: " + e.getMessage());
        } finally {
            manager.shutdown();
        }
        System.out.println("All tasks finished.");
    }
}
