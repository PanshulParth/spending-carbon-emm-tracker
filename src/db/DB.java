/**
 * DB.java - Database Handler for Spending Tracker
 *
 * This file manages all database operations for the Spending Tracker application.
 * It handles SQLite database connections, table creation, data insertion, retrieval,
 * updates, and deletions. It also calculates carbon emission factors and provides
 * methods for querying totals and category emissions. This class acts as the
 * data access layer, ensuring all database interactions are centralized and efficient.
 */

package db;

import java.sql.*;
import java.util.*;

public class DB {
    // Database URL for SQLite file
    private static final String DB_URL = "jdbc:sqlite:spendingtracker.db";
    private Connection conn;

    // Currency conversion rates to INR (approximate static rates)
    private static final Map<String, Double> CURRENCY_RATES = Map.of(
        "INR", 1.0,
        "USD", 83.0,
        "EUR", 90.0,
        "GBP", 105.0
    );

    /**
     * Constructor: Initializes the database connection and creates tables if they don't exist.
     */
    public DB() {
        try {
            Class.forName("org.sqlite.JDBC");
            conn = DriverManager.getConnection(DB_URL);
            createTables();
            alterTablesIfNeeded(); // Upgrade existing tables with new columns
            insertDefaultCategories(); // Insert after alter to ensure columns exist
        } catch (ClassNotFoundException | SQLException e) {
            e.printStackTrace();
        }
    }

    /**
     * Creates the database tables if they don't exist.
     * Categories table stores spending categories with their emission factors.
     * Spendings table stores individual spending records with calculated emissions.
     */
    private void createTables() {
        // Create categories table with new columns
        String createCategories = "CREATE TABLE IF NOT EXISTS categories (id INTEGER PRIMARY KEY, name TEXT UNIQUE, factor REAL DEFAULT 0.0, user_defined INTEGER DEFAULT 0)";
        // Create spendings table with new columns
        String createSpendings = "CREATE TABLE IF NOT EXISTS spendings (id INTEGER PRIMARY KEY, category INTEGER, date TEXT, amount REAL, currency TEXT DEFAULT 'INR', kg_co2e REAL, factor_used REAL, eco_score INTEGER DEFAULT 0, FOREIGN KEY(category) REFERENCES categories(id))";
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(createCategories);
            stmt.execute(createSpendings);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Method to alter existing tables if they don't have new columns (for upgrades)
    private void alterTablesIfNeeded() {
        try (Statement stmt = conn.createStatement()) {
            // Check and add columns to categories
            if (!columnExists("categories", "factor")) {
                stmt.execute("ALTER TABLE categories ADD COLUMN factor REAL DEFAULT 0.0");
            }
            if (!columnExists("categories", "user_defined")) {
                stmt.execute("ALTER TABLE categories ADD COLUMN user_defined INTEGER DEFAULT 0");
            }
            // Check and add columns to spendings
            if (!columnExists("spendings", "currency")) {
                stmt.execute("ALTER TABLE spendings ADD COLUMN currency TEXT DEFAULT 'INR'");
            }
            if (!columnExists("spendings", "factor_used")) {
                stmt.execute("ALTER TABLE spendings ADD COLUMN factor_used REAL");
            }
            if (!columnExists("spendings", "eco_score")) {
                stmt.execute("ALTER TABLE spendings ADD COLUMN eco_score INTEGER DEFAULT 0");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Helper to check if column exists
    private boolean columnExists(String table, String column) throws SQLException {
        DatabaseMetaData md = conn.getMetaData();
        ResultSet rs = md.getColumns(null, null, table, column);
        return rs.next();
    }

    private void insertDefaultCategories() {
        // Insert default categories with their factors if not exist
        Map<String, Double> defaultFactors = Map.of(
            "Food", 0.0005,
            "Transport", 0.0012,
            "Electronics", 0.0015,
            "Other", 0.0007
        );
        for (Map.Entry<String, Double> entry : defaultFactors.entrySet()) {
            try (PreparedStatement pstmt = conn.prepareStatement("INSERT OR IGNORE INTO categories (name, factor, user_defined) VALUES (?, ?, 0)")) {
                pstmt.setString(1, entry.getKey());
                pstmt.setDouble(2, entry.getValue());
                pstmt.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public List<String> getCategories() {
        // Return list of category names
        List<String> cats = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT name FROM categories ORDER BY name")) {
            while (rs.next()) {
                cats.add(rs.getString("name"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return cats;
    }

    public double getFactor(String category) {
        // Get factor from database, fallback to default if not set
        try (PreparedStatement pstmt = conn.prepareStatement("SELECT factor FROM categories WHERE name = ?")) {
            pstmt.setString(1, category);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                double factor = rs.getDouble("factor");
                if (factor > 0) return factor;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        // Fallback to hardcoded defaults for old categories
        Map<String, Double> factors = Map.of(
            "Food", 0.0005,
            "Transport", 0.0012,
            "Electronics", 0.0015,
            "Other", 0.0007
        );
        return factors.getOrDefault(category, 0.0);
    }

    // Add custom category with user-defined factor
    public boolean addCustomCategory(String name, double factor) {
        try (PreparedStatement pstmt = conn.prepareStatement("INSERT INTO categories (name, factor, user_defined) VALUES (?, ?, 1)")) {
            pstmt.setString(1, name);
            pstmt.setDouble(2, factor);
            pstmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            // If duplicate name, ignore
            return false;
        }
    }

    // Convert amount to INR
    public double convertToINR(double amount, String currency) {
        return amount * CURRENCY_RATES.getOrDefault(currency, 1.0);
    }

    public void addSpending(String category, String date, double amount, String currency) {
        // Convert amount to INR for consistent carbon calculation
        double amountINR = convertToINR(amount, currency);
        double factor = getFactor(category);
        double kg_co2e = amountINR * factor; // Always calculate in INR
        int catId = getCategoryId(category);
        // Calculate eco_score based on kg_co2e (simple: 0 low, 1 medium, 2 high)
        int ecoScore = kg_co2e < 0.1 ? 0 : (kg_co2e < 1.0 ? 1 : 2);
        try (PreparedStatement pstmt = conn.prepareStatement("INSERT INTO spendings (category, date, amount, currency, kg_co2e, factor_used, eco_score) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            pstmt.setInt(1, catId);
            pstmt.setString(2, date);
            pstmt.setDouble(3, amount);
            pstmt.setString(4, currency);
            pstmt.setDouble(5, kg_co2e);
            pstmt.setDouble(6, factor);
            pstmt.setInt(7, ecoScore);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Update existing spending
    public void updateSpending(int id, String category, String date, double amount, String currency) {
        // Convert amount to INR for consistent carbon calculation
        double amountINR = convertToINR(amount, currency);
        double factor = getFactor(category);
        double kg_co2e = amountINR * factor; // Always calculate in INR
        int catId = getCategoryId(category);
        // Calculate eco_score based on kg_co2e (simple: 0 low, 1 medium, 2 high)
        int ecoScore = kg_co2e < 0.1 ? 0 : (kg_co2e < 1.0 ? 1 : 2);
        try (PreparedStatement pstmt = conn.prepareStatement("UPDATE spendings SET category=?, date=?, amount=?, currency=?, kg_co2e=?, factor_used=?, eco_score=? WHERE id=?")) {
            pstmt.setInt(1, catId);
            pstmt.setString(2, date);
            pstmt.setDouble(3, amount);
            pstmt.setString(4, currency);
            pstmt.setDouble(5, kg_co2e);
            pstmt.setDouble(6, factor);
            pstmt.setInt(7, ecoScore);
            pstmt.setInt(8, id);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private int getCategoryId(String name) {
        try (PreparedStatement pstmt = conn.prepareStatement("SELECT id FROM categories WHERE name = ?")) {
            pstmt.setString(1, name);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("id");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        // If not found, insert new category with default factor
        try (PreparedStatement pstmt = conn.prepareStatement("INSERT INTO categories (name, factor, user_defined) VALUES (?, 0.0, 1)")) {
            pstmt.setString(1, name);
            pstmt.executeUpdate();
            // Get the new id
            try (PreparedStatement pstmt2 = conn.prepareStatement("SELECT id FROM categories WHERE name = ?")) {
                pstmt2.setString(1, name);
                ResultSet rs = pstmt2.executeQuery();
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return -1; // Error
    }

    public List<Object[]> getAllSpendings() {
        // Return spendings with currency
        List<Object[]> list = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT s.id, c.name, s.date, s.amount, s.currency, s.kg_co2e FROM spendings s JOIN categories c ON s.category = c.id ORDER BY s.date DESC")) {
            while (rs.next()) {
                list.add(new Object[]{rs.getInt("id"), rs.getString("name"), rs.getString("date"), rs.getDouble("amount"), rs.getString("currency"), rs.getDouble("kg_co2e")});
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // Get filtered spendings
    public List<Object[]> getFilteredSpendings(String category, String currency, String dateFrom, String dateTo) {
        List<Object[]> list = new ArrayList<>();
        StringBuilder query = new StringBuilder("SELECT s.id, c.name, s.date, s.amount, s.currency, s.kg_co2e FROM spendings s JOIN categories c ON s.category = c.id WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (category != null && !category.isEmpty()) {
            query.append(" AND c.name = ?");
            params.add(category);
        }
        if (currency != null && !currency.isEmpty()) {
            query.append(" AND s.currency = ?");
            params.add(currency);
        }
        if (dateFrom != null && !dateFrom.isEmpty()) {
            query.append(" AND s.date >= ?");
            params.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isEmpty()) {
            query.append(" AND s.date <= ?");
            params.add(dateTo);
        }
        query.append(" ORDER BY s.date DESC");
        try (PreparedStatement pstmt = conn.prepareStatement(query.toString())) {
            for (int i = 0; i < params.size(); i++) {
                pstmt.setObject(i + 1, params.get(i));
            }
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                list.add(new Object[]{rs.getInt("id"), rs.getString("name"), rs.getString("date"), rs.getDouble("amount"), rs.getString("currency"), rs.getDouble("kg_co2e")});
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // Get category-wise emissions breakdown
    public Map<String, Double> getCategoryEmissions() {
        Map<String, Double> breakdown = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT c.name, SUM(s.kg_co2e) as total FROM spendings s JOIN categories c ON s.category = c.id GROUP BY c.name ORDER BY total DESC")) {
            while (rs.next()) {
                breakdown.put(rs.getString("name"), rs.getDouble("total"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return breakdown;
    }

    // Get monthly emissions for eco score
    public double getMonthlyEmissions() {
        double total = 0;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT SUM(kg_co2e) FROM spendings WHERE date >= date('now', 'start of month')")) {
            if (rs.next()) {
                total = rs.getDouble(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return total;
    }

    // Get average daily emissions
    public double getAverageDailyEmissions() {
        double total = 0;
        int days = 1;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT SUM(kg_co2e), COUNT(DISTINCT date) FROM spendings")) {
            if (rs.next()) {
                total = rs.getDouble(1);
                days = Math.max(rs.getInt(2), 1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return total / days;
    }

    public void deleteSpending(int id) {
        try (PreparedStatement pstmt = conn.prepareStatement("DELETE FROM spendings WHERE id = ?")) {
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public double[] getTotals() {
        // Get total amount in INR and total emissions
        double totalAmountINR = 0;
        double totalEmissions = 0;
        try (Statement stmt = conn.createStatement()) {
            // Sum kg_co2e
            try (ResultSet rs = stmt.executeQuery("SELECT SUM(kg_co2e) FROM spendings")) {
                if (rs.next()) {
                    totalEmissions = rs.getDouble(1);
                }
            }
            // For total amount, sum converted amounts
            try (ResultSet rs = stmt.executeQuery("SELECT SUM(CASE WHEN currency='USD' THEN amount*83 WHEN currency='EUR' THEN amount*90 WHEN currency='GBP' THEN amount*105 ELSE amount END) FROM spendings")) {
                if (rs.next()) {
                    totalAmountINR = rs.getDouble(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return new double[]{totalAmountINR, totalEmissions};
    }

    // Export spendings to CSV string
    public String exportToCSV() {
        StringBuilder csv = new StringBuilder("ID,Category,Date,Amount,Currency,Carbon Emissions (kg CO₂e)\n");
        List<Object[]> spendings = getAllSpendings();
        for (Object[] row : spendings) {
            csv.append(row[0]).append(",")
               .append(row[1]).append(",")
               .append(row[2]).append(",")
               .append(row[3]).append(",")
               .append(row[4]).append(",")
               .append(row[5]).append("\n");
        }
        return csv.toString();
    }

    public void close() {
        try {
            if (conn != null) conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
