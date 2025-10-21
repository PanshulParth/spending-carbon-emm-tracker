/**
 * SpendingTracker.java - Main GUI Application for Spending Tracker
 *
 * This file contains the main Swing-based graphical user interface for the Spending Tracker application.
 * It provides a user-friendly interface to add, view, edit, delete spending records, and view carbon emissions.
 * The GUI includes a split pane with an expense manager on the left and a carbon dashboard on the right.
 * It handles user interactions, validates inputs, and updates the database through the DB class.
 */

package gui;

import db.DB;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class SpendingTracker extends JFrame {
    private DB db;
    private JComboBox<String> categoryCombo;
    private JTextField amountField;
    private JComboBox<String> currencyCombo;
    private JSpinner dateSpinner;
    private JButton saveUpdateButton;
    private JButton deleteButton;
    private JTable table;
    private DefaultTableModel tableModel;
    private JLabel totalSpendingLabel;
    private JLabel totalEmissionsLabel;
    private CarbonDashboard carbonDashboard;



    public SpendingTracker() {
        db = new DB();
        setTitle("Spending Tracker with Carbon Emission Estimator");
        setSize(1200, 700);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initComponents();
        loadCategories();
        loadSpendings();
        updateTotals();
    }

    private void initComponents() {
        // Left panel: Expense Manager
        JPanel leftPanel = new JPanel(new BorderLayout());

        // Entry Row Panel (Category, Amount, Currency, Date, Save/Update, Clear)
        JPanel entryPanel = new JPanel(new FlowLayout());

        categoryCombo = new JComboBox<>();
        categoryCombo.setEditable(true);
        amountField = new JTextField(10);
        currencyCombo = new JComboBox<>(new String[]{"INR", "USD", "EUR", "GBP"});
        dateSpinner = new JSpinner(new SpinnerDateModel());
        JSpinner.DateEditor dateEditor = new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd");
        dateSpinner.setEditor(dateEditor);
        dateSpinner.setValue(new Date());

        saveUpdateButton = new JButton("Save");
        JButton clearButton = new JButton("Clear");
        JButton refreshButton = new JButton("Refresh");
        deleteButton = new JButton("Delete");
        JButton exportButton = new JButton("Export CSV");

        entryPanel.add(new JLabel("Category:"));
        entryPanel.add(categoryCombo);
        entryPanel.add(new JLabel("Amount:"));
        entryPanel.add(amountField);
        entryPanel.add(new JLabel("Currency:"));
        entryPanel.add(currencyCombo);
        entryPanel.add(new JLabel("Date:"));
        entryPanel.add(dateSpinner);
        entryPanel.add(saveUpdateButton);
        entryPanel.add(clearButton);
        entryPanel.add(refreshButton);
        entryPanel.add(deleteButton);
        entryPanel.add(exportButton);



        // Table and summary panel
        String[] columns = {"ID", "Date", "Category", "Amount", "Currency", "Carbon Emissions (kg CO₂e)"};
        tableModel = new DefaultTableModel(columns, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(table);

        totalSpendingLabel = new JLabel("Total Spending: 0.00 INR");
        totalEmissionsLabel = new JLabel("Total Emissions: 0.00 kg CO₂e");

        JPanel summaryPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        summaryPanel.add(totalSpendingLabel);
        summaryPanel.add(Box.createHorizontalStrut(20));
        summaryPanel.add(totalEmissionsLabel);

        // Compose left panel layout
        JPanel topLeftPanel = new JPanel(new BorderLayout());
        topLeftPanel.add(entryPanel, BorderLayout.NORTH);

        leftPanel.add(topLeftPanel, BorderLayout.NORTH);
        leftPanel.add(scrollPane, BorderLayout.CENTER);
        leftPanel.add(summaryPanel, BorderLayout.SOUTH);

        // Right panel: Carbon Dashboard
        carbonDashboard = new CarbonDashboard(db);

        // Split pane
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, carbonDashboard);
        splitPane.setDividerLocation(600);
        splitPane.setResizeWeight(0.6);
        add(splitPane, BorderLayout.CENTER);

        // Event listeners
        saveUpdateButton.addActionListener(e -> saveOrUpdate());
        clearButton.addActionListener(e -> exitEditMode());
        refreshButton.addActionListener(e -> {
            loadSpendings();
            updateTotals();
            carbonDashboard.refreshDashboard();
        });
        deleteButton.addActionListener(e -> deleteSelected());
        exportButton.addActionListener(e -> exportToCSV());

        // Table selection listener for edit mode
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int selectedRow = table.getSelectedRow();
                if (selectedRow >= 0) {
                    enterEditMode(selectedRow);
                } else {
                    exitEditMode();
                }
            }
        });

        // Context menu for delete
        JPopupMenu popupMenu = new JPopupMenu();
        JMenuItem deleteMenuItem = new JMenuItem("Delete");
        popupMenu.add(deleteMenuItem);
        deleteMenuItem.addActionListener(e -> deleteSelected());
        table.setComponentPopupMenu(popupMenu);

        // Keyboard shortcuts
        InputMap im = table.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap am = table.getActionMap();

        im.put(KeyStroke.getKeyStroke("DELETE"), "deleteRow");
        am.put("deleteRow", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                deleteSelected();
            }
        });

        im.put(KeyStroke.getKeyStroke("control S"), "saveOrUpdate");
        am.put("saveOrUpdate", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                saveOrUpdate();
            }
        });

        // Initially in Add mode
        exitEditMode();
    }

    private void loadCategories() {
        List<String> categories = db.getCategories();
        categoryCombo.removeAllItems();
        for (String cat : categories) {
            categoryCombo.addItem(cat);
        }
    }

    private void loadSpendings() {
        tableModel.setRowCount(0);
        List<Object[]> spendings = db.getAllSpendings();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        for (Object[] row : spendings) {
            // row: id, category, date, amount, currency, kg_co2e
            Object[] tableRow = new Object[]{
                row[0],
                row[2], // date
                row[1], // category
                String.format("%.2f", row[3]),
                row[4], // currency
                String.format("%.4f", row[5])
            };
            tableModel.addRow(tableRow);
        }
    }

    private Integer editingId = null; // null means Add mode, else Edit mode

    private void saveOrUpdate() {
        String category = (String) categoryCombo.getSelectedItem();
        String amountText = amountField.getText().trim();
        String currency = (String) currencyCombo.getSelectedItem();
        Date date = (Date) dateSpinner.getValue();

        // Validation
        if (category == null || amountText.isEmpty() || date == null || currency == null) {
            JOptionPane.showMessageDialog(this, "Please fill all fields.", "Input Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(amountText);
            if (amount <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Please enter a valid positive amount.", "Input Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        String dateStr = sdf.format(date);

        if (editingId == null) {
            // Add mode
            db.addSpending(category, dateStr, amount, currency);
            JOptionPane.showMessageDialog(this, "Entry saved! Let's update this entry’s CO₂ now… done ✅");
        } else {
            // Update mode
            db.updateSpending(editingId, category, dateStr, amount, currency);
            JOptionPane.showMessageDialog(this, "Entry updated! Let's update this entry’s CO₂ now… done ✅");
        }
        loadSpendings();
        updateTotals();
        carbonDashboard.refreshDashboard();
        exitEditMode();
    }

    private void enterEditMode(int row) {
        // Switch into Edit mode and remember which row/id we are editing
        editingId = (Integer) tableModel.getValueAt(row, 0);
        String dateStr = (String) tableModel.getValueAt(row, 1);
        String category = (String) tableModel.getValueAt(row, 2);
        String amountStr = (String) tableModel.getValueAt(row, 3);
        String currency = (String) tableModel.getValueAt(row, 4);

        categoryCombo.setSelectedItem(category);
        amountField.setText(amountStr);
        currencyCombo.setSelectedItem(currency);
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd").parse(dateStr);
            dateSpinner.setValue(date);
        } catch (Exception e) {
            dateSpinner.setValue(new Date());
        }

        // Change Save button to Update
        saveUpdateButton.setText("Update");

        // Enable Delete button
        deleteButton.setEnabled(true);
    }

    private void exitEditMode() {
        // Clear form and switch to Add mode
        editingId = null;
        categoryCombo.setSelectedIndex(-1);
        amountField.setText("");
        currencyCombo.setSelectedIndex(0);
        dateSpinner.setValue(new Date());

        // Change Update button back to Save
        saveUpdateButton.setText("Save");

        // Disable Delete button
        deleteButton.setEnabled(false);

        // Clear table selection
        table.clearSelection();
    }



    private void deleteSelected() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a spending to delete.", "Selection Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int id = (int) tableModel.getValueAt(selectedRow, 0);
        int confirm = JOptionPane.showConfirmDialog(this, "Are you sure you want to delete this entry?", "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            db.deleteSpending(id);
            loadSpendings();
            updateTotals();
            carbonDashboard.refreshDashboard();
            exitEditMode();
        }
    }



    private void updateTotals() {
        double[] totals = db.getTotals();
        totalSpendingLabel.setText(String.format("Total Spending: %.2f INR", totals[0]));
        totalEmissionsLabel.setText(String.format("Total Emissions: %.4f kg CO₂e", totals[1]));
    }

    private void addCustomCategory() {
        // Prompt for new category name and factor
        String name = JOptionPane.showInputDialog(this, "Enter new category name:");
        if (name == null || name.trim().isEmpty()) return;
        String factorStr = JOptionPane.showInputDialog(this, "Enter carbon factor (kg CO₂e per INR):");
        if (factorStr == null || factorStr.trim().isEmpty()) return;
        try {
            double factor = Double.parseDouble(factorStr);
            if (factor < 0) throw new NumberFormatException();
            if (db.addCustomCategory(name.trim(), factor)) {
                loadCategories();
                JOptionPane.showMessageDialog(this, "Category added successfully!");
            } else {
                JOptionPane.showMessageDialog(this, "Category already exists or error occurred.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Please enter a valid positive factor.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportToCSV() {
        // Export to CSV file
        String csv = db.exportToCSV();
        try {
            java.io.FileWriter fw = new java.io.FileWriter("spendings_export.csv");
            fw.write(csv);
            fw.close();
            JOptionPane.showMessageDialog(this, "Exported to spendings_export.csv");
        } catch (java.io.IOException e) {
            JOptionPane.showMessageDialog(this, "Error exporting CSV.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }



    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            SpendingTracker app = new SpendingTracker();
            app.setVisible(true);
        });
    }
}
