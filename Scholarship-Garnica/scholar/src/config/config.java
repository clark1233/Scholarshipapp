package config;

import java.sql.*;

public class config {

    private final Connection conn;

    // Constructor receives active connection
    public config(Connection connection) {
        this.conn = connection;
    }

    // Static connection factory
    public static Connection connectDB() {
        Connection con = null;
        try {
            Class.forName("org.sqlite.JDBC");
            con = DriverManager.getConnection("jdbc:sqlite:scholar.db");
            System.out.println("✅ Connected to SQLite (scholar.db)");
        } catch (ClassNotFoundException | SQLException e) {
            System.out.println("❌ Connection Failed: " + e.getMessage());
        }
        return con;
    }

    // Generic insert helper (prepared statement)
    public void addRecord(String sql, Object... values) {
        if (conn == null) {
            System.out.println("❌ DB connection is null.");
            return;
        }
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                pstmt.setObject(i + 1, values[i]);
            }
            pstmt.executeUpdate();
            System.out.println("✅ Record added successfully!");
        } catch (SQLException e) {
            System.out.println("❌ Error adding record: " + e.getMessage());
        }
    }

    // Generic update helper
    public void updateRecord(String sql, Object... values) {
        if (conn == null) {
            System.out.println("❌ DB connection is null.");
            return;
        }
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                pstmt.setObject(i + 1, values[i]);
            }
            int rows = pstmt.executeUpdate();
            if (rows > 0) System.out.println("✅ Record updated successfully!");
            else System.out.println("⚠️ No record found to update.");
        } catch (SQLException e) {
            System.out.println("❌ Error updating record: " + e.getMessage());
        }
    }

    // Generic delete helper
    public void deleteRecord(String sql, Object... values) {
        if (conn == null) {
            System.out.println("❌ DB connection is null.");
            return;
        }
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                pstmt.setObject(i + 1, values[i]);
            }
            int rows = pstmt.executeUpdate();
            if (rows > 0) System.out.println("✅ Record deleted successfully!");
            else System.out.println("⚠️ Record not found!");
        } catch (SQLException e) {
            System.out.println("❌ Error deleting record: " + e.getMessage());
        }
    }

    // Select and print results (used by main to display tables)
    public void viewRecords(String sql) {
        if (conn == null) {
            System.out.println("❌ DB connection is null.");
            return;
        }
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            ResultSetMetaData meta = rs.getMetaData();
            int cols = meta.getColumnCount();

            // Print header
            for (int i = 1; i <= cols; i++) {
                System.out.printf("%-20s", meta.getColumnName(i));
            }
            System.out.println();
            System.out.println(new String(new char[20 * cols]).replace('\0', '-'));

            boolean has = false;
            while (rs.next()) {
                has = true;
                for (int i = 1; i <= cols; i++) {
                    String val = rs.getString(i);
                    System.out.printf("%-20s", val == null ? "NULL" : val);
                }
                System.out.println();
            }
            if (!has) System.out.println("[no rows]");
            System.out.println(new String(new char[20 * cols]).replace('\0', '-'));

        } catch (SQLException e) {
            System.out.println("❌ Error viewing records: " + e.getMessage());
        }
    }
}
