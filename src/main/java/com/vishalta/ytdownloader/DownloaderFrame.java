package com.vishalta.ytdownloader;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Swing GUI for the YouTube Downloader application. It provides a form for entering the YouTube URL, selecting quality, specifying output directory, and optionally cropping the video by start and end times.
 * It also displays download progress, ETA, and logs from yt-dlp.
 *
 * @author Vishal Tavande
 * @since 1.0.0
 */
public class DownloaderFrame extends JFrame {

    private static final AppConfig CONFIG = new AppConfig();


    private static final Pattern PROGRESS_PATTERN =
            Pattern.compile("\\[download\\]\\s+(\\d+(?:\\.\\d+)?)%");

    private static final Pattern FFMPEG_PROGRESS_PATTERN = Pattern.compile(
            "frame=\\s*(\\d+).*?time=(\\d{2}:\\d{2}:\\d{2}\\.\\d+).*?speed=\\s*([\\d.]+)x");

    private static final Pattern DOWNLOAD_ETA_PATTERN = Pattern.compile(
            "\\[download\\]\\s+(\\d+(?:\\.\\d+)?)%.*?(?:ETA\\s+(\\d{1,2}:\\d{2}(?::\\d{2})?|Unknown))", Pattern.CASE_INSENSITIVE);

    private final JTextField urlField = new JTextField(32);
    private final JComboBox<String> qualityCombo =
            new JComboBox<>(new String[]{"best", "1080p", "720p", "audio"});
    private final JTextField outputDirField =
            new JTextField(Paths.get(CONFIG.get("app.default-output-dir", "downloads"))
                    .toAbsolutePath().toString(), 24);
    private final JButton browseButton = new JButton("Browse...");
    private final JButton startButton = new JButton("Download");
    private final JButton cancelButton = new JButton("Cancel");
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private final JLabel statusLabel = new JLabel("Ready");
    private final JLabel etaLabel = new JLabel("ETA: --");
    private final JTextArea logArea = new JTextArea(12, 50);
    private final JTextField startTimeField = new JTextField(10);
    private final JTextField endTimeField = new JTextField(10);

    private transient SwingWorker<Integer, String> currentWorker;
    private transient Process currentProcess;

    public DownloaderFrame() {
        super("YouTube Downloader (Swing + yt-dlp)");
        initComponents();
        initListeners();

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent event) {
                confirmAndClose();
            }
        });

        pack();
        setMinimumSize(new Dimension(
                CONFIG.getInt("app.default-window-width", 620),
                CONFIG.getInt("app.default-window-height", 420)));
        setLocationRelativeTo(null);
    }

    private void initComponents() {
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new java.awt.Color(255, 255, 255, 18)),
                BorderFactory.createEmptyBorder(18, 18, 18, 18)));

        JLabel titleLabel = new JLabel("YouTube Downloader");
        titleLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));

        JLabel subtitleLabel = new JLabel("Download a video or crop an exact time range");
        subtitleLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        JPanel headerPanel = new JPanel(new BorderLayout(0, 2));
        headerPanel.setBorder(BorderFactory.createEmptyBorder(16, 18, 12, 18));
        headerPanel.add(titleLabel, BorderLayout.NORTH);
        headerPanel.add(subtitleLabel, BorderLayout.SOUTH);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(7, 7, 7, 7);

        startButton.putClientProperty("JButton.buttonType", "roundRect");
        cancelButton.putClientProperty("JButton.buttonType", "borderless");
        browseButton.putClientProperty("JButton.buttonType", "borderless");

        startButton.setPreferredSize(new Dimension(150, 38));
        cancelButton.setPreferredSize(new Dimension(100, 38));
        browseButton.setPreferredSize(new Dimension(100, 34));

        progressBar.setPreferredSize(new Dimension(300, 12));
        progressBar.setStringPainted(true);

        // Row 0: URL
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        formPanel.add(new JLabel("YouTube URL:"), gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        formPanel.add(urlField, gbc);

        // Row 1: Quality
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.gridwidth = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        formPanel.add(new JLabel("Quality:"), gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        formPanel.add(qualityCombo, gbc);

        // Row 2: Output Directory + Browse
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        formPanel.add(new JLabel("Save To:"), gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        formPanel.add(outputDirField, gbc);

        gbc.gridx = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        formPanel.add(browseButton, gbc);

        // Row 3: Start/End Time (HH:MM:SS)
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        formPanel.add(new JLabel("Start Time (HH:MM:SS):"), gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        startTimeField.setToolTipText("Optional crop start time in HH:MM:SS format, for example 00:01:30");
        formPanel.add(startTimeField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        formPanel.add(new JLabel("End Time (HH:MM:SS):"), gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        endTimeField.setToolTipText("Optional crop end time in HH:MM:SS format, for example 00:05:00");
        formPanel.add(endTimeField, gbc);

        JLabel cropHint = new JLabel("Leave both fields blank to download the entire video.");
        gbc.gridx = 1;
        gbc.gridy = 5;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        formPanel.add(cropHint, gbc);

        // Action buttons
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        cancelButton.setEnabled(false);
        actionPanel.add(cancelButton);
        actionPanel.add(startButton);

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(headerPanel, BorderLayout.NORTH);
        topPanel.add(formPanel, BorderLayout.CENTER);
        topPanel.add(actionPanel, BorderLayout.SOUTH);

        // Progress section
        progressBar.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        etaLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));

        JPanel progressPanel = new JPanel(new BorderLayout(0, 4));
        progressPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new java.awt.Color(255, 255, 255, 18)),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        progressPanel.add(progressBar, BorderLayout.CENTER);

        JPanel progressStatusPanel = new JPanel(new BorderLayout());
        progressStatusPanel.add(statusLabel, BorderLayout.CENTER);
        progressStatusPanel.add(etaLabel, BorderLayout.EAST);
        progressPanel.add(progressStatusPanel, BorderLayout.SOUTH);

        // Log output
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        logArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JScrollPane logScrollPane = new JScrollPane(logArea);
        logScrollPane.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(0, 12, 12, 12),
                BorderFactory.createTitledBorder("yt-dlp Output")));

        setLayout(new BorderLayout());
        add(topPanel, BorderLayout.NORTH);
        add(progressPanel, BorderLayout.CENTER);
        add(logScrollPane, BorderLayout.SOUTH);
    }

    private void initListeners() {
        browseButton.addActionListener(e -> chooseOutputDirectory());
        startButton.addActionListener(e -> startDownload());
        cancelButton.addActionListener(e -> cancelDownload());
    }

    private void chooseOutputDirectory() {
        JFileChooser chooser = new JFileChooser(outputDirField.getText().trim());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select Output Folder");
        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File selected = chooser.getSelectedFile();
            outputDirField.setText(selected.getAbsolutePath());
        }
    }

    private void startDownload() {
        String url = urlField.getText().trim();
        String quality = ((String) qualityCombo.getSelectedItem()).toLowerCase(Locale.ROOT);
        String outDirText = outputDirField.getText().trim();
        String startTime = startTimeField.getText().trim();
        String endTime = endTimeField.getText().trim();

        if (!YouTubeDownloaderApp.isValidYouTubeUrl(url)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Please enter a valid http(s) YouTube or youtu.be URL.",
                    "Invalid URL",
                    JOptionPane.WARNING_MESSAGE);
            urlField.requestFocusInWindow();
            return;
        }

        if (outDirText.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Please choose an output directory.",
                    "Missing Output Folder",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!startTime.isEmpty() && !TimeUtils.isValidTimestamp(startTime)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Start time must be in the format HH:MM:SS.",
                    "Invalid Start Time",
                    JOptionPane.WARNING_MESSAGE);
            startTimeField.requestFocusInWindow();
            return;
        }

        if (!endTime.isEmpty() && !TimeUtils.isValidTimestamp(endTime)) {
            JOptionPane.showMessageDialog(
                    this,
                    "End time must be in the format HH:MM:SS.",
                    "Invalid End Time",
                    JOptionPane.WARNING_MESSAGE);
            endTimeField.requestFocusInWindow();
            return;
        }

        if (!startTime.isEmpty() && !endTime.isEmpty() && isStartTimeAfterEndTime(startTime, endTime)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Start time must be before end time.",
                    "Invalid Time Range",
                    JOptionPane.WARNING_MESSAGE);
            startTimeField.requestFocusInWindow();
            return;
        }

        try {
            YouTubeDownloaderApp.buildCropSection(startTime, endTime);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Invalid Time Range",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        Path outputDir = Paths.get(outDirText);
        final long downloadStartedAt = System.nanoTime();

        final double cropDurationSeconds;
        try {
            double startSeconds = startTime.isEmpty()
                    ? 0.0 : TimeUtils.parseTimestamp(startTime);
            double endSeconds = endTime.isEmpty()
                    ? Double.POSITIVE_INFINITY : TimeUtils.parseTimestamp(endTime);
            cropDurationSeconds = Double.isFinite(endSeconds)
                    ? Math.max(0.0, endSeconds - startSeconds)
                    : 0.0;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid crop range.", ex);
        }


        logArea.setText("");
        progressBar.setIndeterminate(false);
        progressBar.setValue(0);
        statusLabel.setText("Starting download...");
        etaLabel.setText("ETA: --");
        setDownloadingState(true);

        currentWorker = new SwingWorker<>() {
            @Override
            protected Integer doInBackground() throws Exception {
                Files.createDirectories(outputDir);
                List<String> command = YouTubeDownloaderApp.buildCommand(
                        url, quality, outputDir, startTime, endTime);

                ProcessBuilder builder = new ProcessBuilder(command);
                builder.redirectErrorStream(true);
                Process process = builder.start();
                currentProcess = process;

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (isCancelled()) {
                            process.destroyForcibly();
                            break;
                        }
                        publish(line);
                    }
                }
                return process.waitFor();
            }

            @Override
            protected void process(List<String> chunks) {
                for (String line : chunks) {
                    logArea.append(line + System.lineSeparator());
                    logArea.setCaretPosition(logArea.getDocument().getLength());

                    Matcher matcher = PROGRESS_PATTERN.matcher(line);
                    if (matcher.find()) {
                        double pct = Double.parseDouble(matcher.group(1));
                        int rounded = (int) Math.round(Math.max(0.0, Math.min(100.0, pct)));
                        progressBar.setIndeterminate(false);
                        progressBar.setValue(rounded);
                        statusLabel.setText("Downloading: " + matcher.group(1) + "%");
                    } else if (line.contains("[Merger]")
                            || line.contains("[ExtractAudio]")
                            || line.contains("frame=")
                            || line.contains("[ffmpeg]")) {
                        progressBar.setIndeterminate(true);
                        statusLabel.setText("Processing/cropping video with ffmpeg...");
                    }

                    Matcher ffmpegMatcher = FFMPEG_PROGRESS_PATTERN.matcher(line);
                    if (ffmpegMatcher.find()) {
                        String frame = ffmpegMatcher.group(1);
                        String time = ffmpegMatcher.group(2);
                        String speed = ffmpegMatcher.group(3);

                        if (cropDurationSeconds > 0.0) {
                            double processedSeconds = parseMediaTime(time);
                            double encodingSpeed = Double.parseDouble(speed);
                            if (encodingSpeed > 0.0) {
                                double remainingMediaSeconds = Math.max(0.0, cropDurationSeconds - processedSeconds);
                                long remainingWallSeconds = (long) Math.ceil(remainingMediaSeconds / encodingSpeed);
                                etaLabel.setText("ETA: " + formatEta(remainingWallSeconds));
                            }
                        } else {
                            etaLabel.setText("ETA: --");
                        }

                        statusLabel.setText(String.format("Processing frame %s at %s (speed: %sx)", frame, time, speed));
                    }

                    Matcher etaMatcher = DOWNLOAD_ETA_PATTERN.matcher(line);
                    if (etaMatcher.find()) {
                        String eta = etaMatcher.group(2);
                        if (!"Unknown".equalsIgnoreCase(eta)) {
                            etaLabel.setText("ETA: " + eta);
                        }
                    }
                }
            }

            @Override
            protected void done() {
                currentProcess = null;
                progressBar.setIndeterminate(false);
                setDownloadingState(false);

                long elapsedSeconds = (System.nanoTime() - downloadStartedAt) / 1_000_000_000L;
                String elapsedTime = "Total time: " + TimeUtils.formatDuration(elapsedSeconds);

                if (isCancelled()) {
                    statusLabel.setText("Download cancelled. " + elapsedTime);
                    etaLabel.setText("ETA: 0 seconds");
                    progressBar.setValue(0);
                    logArea.append(System.lineSeparator() + elapsedTime + System.lineSeparator());
                    logArea.setCaretPosition(logArea.getDocument().getLength());
                    return;
                }

                try {
                    int exitCode = get();
                    if (exitCode == 0) {
                        progressBar.setValue(100);
                        etaLabel.setText("ETA: 0 seconds");
                        statusLabel.setText("Completed! Saved to " + outputDir.toAbsolutePath()
                                + " (" + elapsedTime + ")");

                        logArea.append(System.lineSeparator() + elapsedTime + System.lineSeparator());
                        logArea.setCaretPosition(logArea.getDocument().getLength());
                        JOptionPane.showMessageDialog(
                                DownloaderFrame.this,
                                "Download completed successfully.\n" + elapsedTime,
                                "Done",
                                JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        statusLabel.setText("Failed (exit code " + exitCode + "). " + elapsedTime);
                        logArea.append(System.lineSeparator() + elapsedTime + System.lineSeparator());
                        logArea.setCaretPosition(logArea.getDocument().getLength());
                        JOptionPane.showMessageDialog(
                                DownloaderFrame.this,
                                "yt-dlp exited with code " + exitCode
                                        + ". Check the log below.\n" + elapsedTime,
                                "Download Error",
                                JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    statusLabel.setText("Error: " + ex.getMessage() + " (" + elapsedTime + ")");
                    logArea.append(System.lineSeparator() + elapsedTime + System.lineSeparator());
                    logArea.setCaretPosition(logArea.getDocument().getLength());
                    JOptionPane.showMessageDialog(
                            DownloaderFrame.this,
                            "Failed to run yt-dlp:\n" + ex.getMessage()
                                    + "\nEnsure 'yt-dlp' and 'ffmpeg' are in your system PATH.\n"
                                    + elapsedTime,
                            "Execution Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };

        currentWorker.execute();
    }

    private void cancelDownload() {
        if (currentWorker != null && !currentWorker.isDone()) {
            currentWorker.cancel(true);
        }
        if (currentProcess != null && currentProcess.isAlive()) {
            currentProcess.destroyForcibly();
        }
        statusLabel.setText("Cancelling...");
        cancelButton.setEnabled(false);
    }

    private void setDownloadingState(boolean downloading) {
        urlField.setEnabled(!downloading);
        qualityCombo.setEnabled(!downloading);
        outputDirField.setEnabled(!downloading);
        browseButton.setEnabled(!downloading);
        startButton.setEnabled(!downloading);
        cancelButton.setEnabled(downloading);
        startTimeField.setEnabled(!downloading);
        endTimeField.setEnabled(!downloading);
    }

    private double parseMediaTime(String hhmmssWithFraction) {
        try {
            String[] parts = hhmmssWithFraction.split(":");
            if (parts.length != 3) {
                return 0.0;
            }
            return Integer.parseInt(parts[0]) * 3600.0
                    + Integer.parseInt(parts[1]) * 60.0
                    + Double.parseDouble(parts[2]);
        } catch (NumberFormatException ex) {
            return 0.0;
        }
    }

    private String formatEta(long totalSeconds) {
        if (totalSeconds < 60) {
            return totalSeconds + (totalSeconds == 1 ? " second" : " seconds");
        }
        if (totalSeconds < 3600) {
            long minutes = totalSeconds / 60;
            long seconds = totalSeconds % 60;
            return minutes + (minutes == 1 ? " minute" : " minutes")
                    + (seconds > 0 ? " " + seconds + (seconds == 1 ? " second" : " seconds") : "");
        }

        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        return hours + (hours == 1 ? " hour" : " hours")
                + (minutes > 0 ? " " + minutes + (minutes == 1 ? " minute" : " minutes") : "");
    }

    private boolean isStartTimeAfterEndTime(String start, String end) {
        try {
            double startSeconds = TimeUtils.parseTimestamp(start);
            double endSeconds = TimeUtils.parseTimestamp(end);
            return startSeconds >= endSeconds;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private void confirmAndClose() {
        if (currentWorker != null && !currentWorker.isDone()) {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "A download is in progress. Do you really want to cancel and close the application?",
                    "Confirm Exit",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }
            cancelDownload();
        }
        System.exit(0);
    }


    public static void launchGui() {
        SwingUtilities.invokeLater(() -> {
            DownloaderFrame frame = new DownloaderFrame();
            frame.setVisible(true);
        });
    }
}

