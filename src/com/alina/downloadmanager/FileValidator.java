package com.alina.downloadmanager;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;

/**
 * Проверка размера и SHA-256.
 */
public class FileValidator {
    private final URL url;
    private final Path file;

    public FileValidator(URL url, Path file) {
        this.url = url;
        this.file = file;
    }

    public boolean validateSize() {
        try {
            long expected = FileUtils.getContentLength(url);
            long actual = Files.size(file);

            if (expected <= 0) {
                System.out.println("Content-Length unknown, skipping size check.");
                return true;
            }

            if (expected == actual) {
                System.out.println("Size OK: " + actual);
                return true;
            } else {
                System.out.println("Size mismatch: expected=" + expected + " actual=" + actual);
                return false;
            }

        } catch (IOException e) {
            System.err.println("Size validation error: " + e.getMessage());
            return false;
        }
    }

    public String computeSha256() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream is = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = is.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }
            byte[] hash = digest.digest();
            return FileUtils.bytesToHex(hash);
        } catch (Exception e) {
            System.err.println("SHA-256 error: " + e.getMessage());
            return "";
        }
    }
}
