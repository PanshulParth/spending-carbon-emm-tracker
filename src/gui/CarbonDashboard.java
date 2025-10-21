/**
 * CarbonDashboard.java - Carbon Emissions Dashboard Panel
 *
 * This file implements the carbon emissions dashboard, a JPanel that displays
 * total emissions, average daily emissions, eco score with progress bar,
 * category-wise emissions breakdown with bars, and eco feedback messages.
 * It supports light and dark themes with a toggle button. The dashboard
 * refreshes data from the database and provides visual insights into spending
 * impacts on carbon footprint.
 */

package gui;

import db.DB;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.text.DecimalFormat;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public class CarbonDashboard extends JPanel {
    private DB db;

    private JLabel totalEmissionsLabel;
    private JLabel avgDailyEmissionsLabel;
    private JLabel ecoScoreLabel;
    private JPanel categoryBreakdownPanel;
    private JProgressBar ecoScoreProgressBar;
    private JTextArea gamificationMessageArea;
    private JToggleButton themeToggle;

    private boolean isDarkMode = false;

    private static final DecimalFormat CO2_FORMAT = new DecimalFormat("#,##0.000");
    private static final DecimalFormat PERCENT_FORMAT = new DecimalFormat("#0.0");

    // Colors
    private Color bgColor, fgColor, borderColor, barFgColor, barBgColor;

    public CarbonDashboard(DB db) {
        this.db = db;
        // Initialize colors for light mode
        setLightModeColors();
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(borderColor), "Carbon Dashboard", TitledBorder.CENTER, TitledBorder.TOP, new Font("Arial", Font.BOLD, 16), borderColor));

        JPanel topPanel = new JPanel(new GridLayout(3, 1, 10, 10));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        totalEmissionsLabel = new JLabel("Total Emissions This Month: 0.00 kg CO₂e");
        totalEmissionsLabel.setFont(new Font("Arial", Font.BOLD, 14));
        avgDailyEmissionsLabel = new JLabel("Average Daily Emissions: 0.00 kg CO₂e");
        avgDailyEmissionsLabel.setFont(new Font("Arial", Font.PLAIN, 13));
        ecoScoreLabel = new JLabel("Your Eco Score: Moderate");
        ecoScoreLabel.setFont(new Font("Arial", Font.BOLD, 14));

        ecoScoreProgressBar = new JProgressBar(0, 100);
        ecoScoreProgressBar.setStringPainted(false); // Remove duplicate text
        ecoScoreProgressBar.setForeground(new Color(0, 123, 255)); // Neutral blue
        ecoScoreProgressBar.setBackground(Color.LIGHT_GRAY); // Lighter gray track
        ecoScoreProgressBar.setPreferredSize(new Dimension(200, 20)); // Thicker bar

        JPanel ecoScorePanel = new JPanel(new BorderLayout(5, 0));
        ecoScorePanel.add(ecoScoreLabel, BorderLayout.WEST);
        ecoScorePanel.add(ecoScoreProgressBar, BorderLayout.CENTER);

        topPanel.add(totalEmissionsLabel);
        topPanel.add(avgDailyEmissionsLabel);
        topPanel.add(ecoScorePanel);

        add(topPanel, BorderLayout.NORTH);

        categoryBreakdownPanel = new JPanel();
        categoryBreakdownPanel.setLayout(new BoxLayout(categoryBreakdownPanel, BoxLayout.Y_AXIS));
        categoryBreakdownPanel.setBorder(BorderFactory.createTitledBorder("Category-wise Emissions"));
        categoryBreakdownPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createTitledBorder("Category-wise Emissions"),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));

        JScrollPane scrollPane = new JScrollPane(categoryBreakdownPanel);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scrollPane, BorderLayout.CENTER);

        gamificationMessageArea = new JTextArea(2, 20);
        gamificationMessageArea.setEditable(false);
        gamificationMessageArea.setLineWrap(true);
        gamificationMessageArea.setWrapStyleWord(true);
        gamificationMessageArea.setFont(new Font("Arial", Font.ITALIC, 12));
        gamificationMessageArea.setBackground(getBackground());
        gamificationMessageArea.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createTitledBorder("Eco Feedback"),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));

        add(gamificationMessageArea, BorderLayout.SOUTH);

        // Theme toggle button
        themeToggle = new JToggleButton("Dark Mode");
        themeToggle.addActionListener(e -> {
            isDarkMode = themeToggle.isSelected();
            if (isDarkMode) {
                setDarkModeColors();
            } else {
                setLightModeColors();
            }
            applyTheme();
        });
        JPanel togglePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        togglePanel.add(themeToggle);
        add(togglePanel, BorderLayout.PAGE_START);

        setMinimumSize(new Dimension(300, 400)); // Minimum width

        applyTheme();
        refreshDashboard();
    }

    public void refreshDashboard() {
        refreshSummary();
        refreshEcoScore();
        refreshCategoryBreakdown();
        refreshGamification();
    }

    private void refreshSummary() {
        double totalEmissions = db.getMonthlyEmissions();
        double avgDailyEmissions = db.getAverageDailyEmissions();
        totalEmissionsLabel.setText("Total Emissions This Month: " + formatCo2(totalEmissions) + " kg CO₂e");
        avgDailyEmissionsLabel.setText("Average Daily Emissions: " + formatCo2(avgDailyEmissions) + " kg CO₂e");
    }

    private void refreshEcoScore() {
        double totalEmissions = db.getMonthlyEmissions();
        int ecoScore = calculateEcoScore(totalEmissions);
        ecoScoreLabel.setText("Your Eco Score: " + ecoScoreToString(ecoScore));
        ecoScoreProgressBar.setValue(ecoScoreToProgress(ecoScore));
        ecoScoreProgressBar.setForeground(ecoScoreToColor(ecoScore));
        ecoScoreProgressBar.setToolTipText("Score: " + ecoScoreToProgress(ecoScore) + "/100");
    }

    private void refreshCategoryBreakdown() {
        categoryBreakdownPanel.removeAll();
        Map<String, Double> categoryEmissions = db.getCategoryEmissions();
        // Sort descending by emission
        Map<String, Double> sorted = categoryEmissions.entrySet().stream()
            .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
        double total = sorted.values().stream().mapToDouble(Double::doubleValue).sum();
        for (Map.Entry<String, Double> entry : sorted.entrySet()) {
            double val = entry.getValue();
            if (val == 0.0) continue; // Hide 0.0000
            String cat = capitalizeCategory(entry.getKey());
            double percent = total > 0 ? (val / total) * 100 : 0;
            JPanel panel = new JPanel(new BorderLayout(5, 0));
            String text = cat + ": " + formatCo2(val) + " kg CO₂e (" + formatPercent(percent) + "%)";
            JLabel label = new JLabel(text);
            label.setToolTipText(text);
            JProgressBar bar = new JProgressBar(0, 100);
            bar.setValue((int) Math.round(percent));
            bar.setStringPainted(false);
            bar.setForeground(new Color(0, 123, 255));
            bar.setBackground(Color.LIGHT_GRAY);
            bar.setPreferredSize(new Dimension(100, 15));
            bar.setToolTipText(formatPercent(percent) + "%");
            panel.add(label, BorderLayout.WEST);
            panel.add(bar, BorderLayout.CENTER);
            categoryBreakdownPanel.add(panel);
        }
        categoryBreakdownPanel.revalidate();
        categoryBreakdownPanel.repaint();
    }

    private void refreshGamification() {
        double totalEmissions = db.getMonthlyEmissions();
        String message = generateGamificationMessage(totalEmissions);
        gamificationMessageArea.setText(message);
    }

    private String formatCo2(double value) {
        return CO2_FORMAT.format(value);
    }

    private String formatPercent(double value) {
        return PERCENT_FORMAT.format(value) + "%";
    }

    private String capitalizeCategory(String category) {
        switch (category.toLowerCase()) {
            case "food": return "Food";
            case "transport": return "Transport";
            case "electronics": return "Electronics";
            default: return category; // Custom names as is
        }
    }

    private int calculateEcoScore(double monthlyEmissions) {
        if (monthlyEmissions < 5) return 0; // Excellent
        else if (monthlyEmissions < 15) return 1; // Moderate
        else return 2; // High Impact
    }

    private String ecoScoreToString(int score) {
        switch (score) {
            case 0: return "Excellent";
            case 1: return "Moderate";
            case 2: return "High Impact";
            default: return "Unknown";
        }
    }

    private int ecoScoreToProgress(int score) {
        switch (score) {
            case 0: return 90;
            case 1: return 60;
            case 2: return 30;
            default: return 0;
        }
    }

    private Color ecoScoreToColor(int score) {
        switch (score) {
            case 0: return Color.GREEN.darker();
            case 1: return Color.ORANGE.darker();
            case 2: return Color.RED.darker();
            default: return Color.GRAY;
        }
    }

    private String generateGamificationMessage(double totalEmissions) {
        if (totalEmissions < 5) {
            return "Great job! You’re below average CO₂ this month.";
        } else if (totalEmissions < 15) {
            return "Keep it up! Your CO₂ emissions are moderate.";
        } else {
            return "You’ve high CO₂ emissions this month! Consider reducing usage.";
        }
    }

    private void setLightModeColors() {
        bgColor = Color.WHITE;
        fgColor = Color.BLACK;
        borderColor = new Color(0, 123, 255);
        barFgColor = new Color(0, 123, 255);
        barBgColor = Color.LIGHT_GRAY;
    }

    private void setDarkModeColors() {
        bgColor = new Color(45, 45, 45);
        fgColor = Color.WHITE;
        borderColor = new Color(100, 100, 100);
        barFgColor = new Color(0, 123, 255);
        barBgColor = new Color(70, 70, 70);
    }

    private void applyTheme() {
        setBackground(bgColor);
        setForeground(fgColor);

        totalEmissionsLabel.setForeground(fgColor);
        avgDailyEmissionsLabel.setForeground(fgColor);
        ecoScoreLabel.setForeground(fgColor);
        gamificationMessageArea.setForeground(fgColor);
        gamificationMessageArea.setBackground(bgColor);

        ecoScoreProgressBar.setForeground(barFgColor);
        ecoScoreProgressBar.setBackground(barBgColor);

        categoryBreakdownPanel.setBackground(bgColor);
        for (Component comp : categoryBreakdownPanel.getComponents()) {
            if (comp instanceof JPanel) {
                comp.setBackground(bgColor);
                for (Component subComp : ((JPanel) comp).getComponents()) {
                    if (subComp instanceof JLabel) {
                        subComp.setForeground(fgColor);
                    } else if (subComp instanceof JProgressBar) {
                        ((JProgressBar) subComp).setForeground(barFgColor);
                        ((JProgressBar) subComp).setBackground(barBgColor);
                    }
                }
            }
        }

        setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(borderColor), "Carbon Dashboard", TitledBorder.CENTER, TitledBorder.TOP, new Font("Arial", Font.BOLD, 16), borderColor));

        revalidate();
        repaint();
    }
}
