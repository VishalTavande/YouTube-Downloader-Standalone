package com.vishalta.ytdownloader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class YouTubeDownloaderApp {

    public static void main(String[] args) {
        if (args.length == 0) {
            DownloaderFrame.launchGui();
            return;
        }

        if ("--help".equalsIgnoreCase(args[0]) || "-h".equalsIgnoreCase(args[0])) {
            printUsage();
            return;
        }

        String videoUrl = args[0].trim();
        String quality = args.length >= 2 ? args[1].trim().toLowerCase(Locale.ROOT) : "best";
        Path outputDir = args.length >= 3 ? Paths.get(args[2].trim()) : Paths.get("downloads");

        String startTime = null;
        String endTime = null;
        if (args.length >= 4) {
            startTime = args[3];
        }
        if (args.length >= 5) {
            endTime = args[4];
        }

        if (!isValidYouTubeUrl(videoUrl)) {
            System.err.println("Error: Invalid or unsupported YouTube URL: " + videoUrl);
            System.exit(1);
        }

        try {
            Files.createDirectories(outputDir);
            int exitCode = downloadVideo(videoUrl, quality, outputDir, startTime, endTime);
            if (exitCode == 0) {
                System.out.println("\nDownload completed successfully. Saved to: " + outputDir.toAbsolutePath());
            } else {
                System.err.println("\nyt-dlp exited with error code: " + exitCode);
                System.exit(exitCode);
            }
        } catch (IllegalArgumentException e) {
            System.err.println("Invalid crop range: " + e.getMessage());
            System.exit(1);
        } catch (IOException e) {
            System.err.println("I/O error while running yt-dlp: " + e.getMessage());
            System.err.println("Make sure 'yt-dlp' and 'ffmpeg' are installed and added to your system PATH.");
            System.exit(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Download was interrupted.");
            System.exit(1);
        }
    }

    static List<String> buildCommand(String url, String quality, Path outputDir) {
        return buildCommand(url, quality, outputDir, "", "");
    }

    static List<String> buildCommand(String url, String quality, Path outputDir,
                                     String startTime, String endTime) {
        List<String> command = new ArrayList<>();
        command.add("yt-dlp");
        command.add("--no-playlist");
        command.add("--newline");

        Path outputTemplate = outputDir.resolve("%(title)s [%(id)s].%(ext)s");
        command.add("-o");
        command.add(outputTemplate.toString());

        String section = buildCropSection(startTime, endTime);
        if (section != null) {
            command.add("--download-sections");
            command.add(section);
            command.add("--force-keyframes-at-cuts");
        }

        switch (quality) {
            case "1080p" -> {
                command.add("-f");
                command.add("bv*[height<=1080]+ba/b[height<=1080]/bv*+ba/b");
                command.add("--merge-output-format");
                command.add("mp4");
            }
            case "720p" -> {
                command.add("-f");
                command.add("bv*[height<=720]+ba/b[height<=720]/bv*+ba/b");
                command.add("--merge-output-format");
                command.add("mp4");
            }
            case "audio" -> {
                command.add("-x");
                command.add("--audio-format");
                command.add("mp3");
                command.add("--audio-quality");
                command.add("0");
            }
            case "best" -> {
                command.add("-f");
                command.add("bv*+ba/b");
                command.add("--merge-output-format");
                command.add("mp4");
            }
            default -> {
                System.err.println("Unknown quality option '" + quality + "', falling back to 'best'.");
                command.add("-f");
                command.add("bv*+ba/b");
                command.add("--merge-output-format");
                command.add("mp4");
            }
        }

        command.add(url);
        return command;
    }

    static String buildCropSection(String startTime, String endTime) {
        String start = startTime == null ? "" : startTime.trim();
        String end = endTime == null ? "" : endTime.trim();

        if (start.isEmpty() && end.isEmpty()) {
            return null;
        }

        double startSeconds = start.isEmpty() ? 0.0 : parseTimestamp(start);
        double endSeconds = end.isEmpty() ? Double.POSITIVE_INFINITY : parseTimestamp(end);
        if (endSeconds <= startSeconds) {
            throw new IllegalArgumentException("End time must be greater than start time.");
        }

        String startValue = start.isEmpty() ? "0" : formatTimestamp(startSeconds);
        String endValue = end.isEmpty() ? "inf" : formatTimestamp(endSeconds);
        return "*" + startValue + "-" + endValue;
    }

    static double parseTimestamp(String value) {
        if (value == null || !value.matches("^\\d{2}:\\d{2}:\\d{2}$")) {
            throw new IllegalArgumentException("Timestamp must use HH:MM:SS format: " + value);
        }

        String[] parts = value.split(":");
        try {
            int hours = Integer.parseInt(parts[0]);
            int minutes = Integer.parseInt(parts[1]);
            int seconds = Integer.parseInt(parts[2]);

            if (minutes > 59 || seconds > 59) {
                throw new IllegalArgumentException("Invalid timestamp: " + value
                        + " (MM and SS must be between 00 and 59)");
            }

            return hours * 3600.0 + minutes * 60.0 + seconds;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Timestamp must use HH:MM:SS format: " + value);
        }
    }

    private static String formatTimestamp(double seconds) {
        if (seconds == Math.rint(seconds)) {
            return String.valueOf((long) seconds);
        }
        return String.format(Locale.ROOT, "%.3f", seconds).replaceFirst("0+$", "").replaceFirst("\\.$", "");
    }

    private static int downloadVideo(String url, String quality, Path outputDir,
                                     String startTime, String endTime)
            throws IOException, InterruptedException {

        List<String> command = buildCommand(url, quality, outputDir, startTime, endTime);
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectErrorStream(true);

        Process process = processBuilder.start();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }
        }

        return process.waitFor();
    }

    static boolean isValidYouTubeUrl(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();

            if (scheme == null || host == null) {
                return false;
            }
            if (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https")) {
                return false;
            }

            String normalizedHost = host.toLowerCase(Locale.ROOT);
            return normalizedHost.equals("youtube.com")
                    || normalizedHost.equals("www.youtube.com")
                    || normalizedHost.equals("m.youtube.com")
                    || normalizedHost.equals("music.youtube.com")
                    || normalizedHost.equals("youtu.be");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static void printUsage() {
        System.out.println("Usage:");
        System.out.println("  java -jar target/yt-downloader-standalone-1.0.0.jar            (opens Swing GUI)");
        System.out.println("  java -jar target/yt-downloader-standalone-1.0.0.jar <URL> [quality] [outputDir] [startTime] [endTime]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  quality    : best (default), 1080p, 720p, audio");
        System.out.println("  outputDir  : target folder (default: ./downloads)");
        System.out.println("  startTime  : optional crop start (HH:MM:SS, for example 00:01:30)"); // 01:14:52
        System.out.println("  endTime    : optional crop end (HH:MM:SS, for example 00:05:00)"); // 01:17:29
    }
}
