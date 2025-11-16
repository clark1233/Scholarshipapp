package main;

import config.config;
import java.sql.*;
import java.util.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class main {

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        Connection conn = config.connectDB();
        config db = new config(conn);

        createTablesAndDefaultAdmin(conn);

        int choice = -1;
        while (choice != 0) {
            try {
                System.out.println("\n===== SCHOLARSHIP APPLICATION SYSTEM =====");
                System.out.println("[1] Register");
                System.out.println("[2] Login");
                System.out.println("[0] Exit");
                System.out.print("Enter choice: ");
                choice = sc.nextInt();

                switch (choice) {
                    case 1:
                        if (confirmAction(sc, "Proceed with registration?")) registerUser(sc, db);
                        break;
                    case 2:
                        if (confirmAction(sc, "Proceed with login?")) loginUser(sc, db, conn);
                        break;
                    case 0:
                        System.out.println("Exiting system...");
                        break;
                    default:
                        System.out.println("Invalid choice! Please select 0–2.");
                        break;
                }
            } catch (InputMismatchException e) {
                System.out.println("Invalid input! Please enter a number.");
                sc.nextLine();
            }
        }

        try { if (conn != null) conn.close(); } catch (SQLException ex) {}
    }

    public static boolean confirmAction(Scanner sc, String msg) {
        while (true) {
            try {
                System.out.print(msg + " (1 = Yes, 0 = No): ");
                int confirm = sc.nextInt();
                if (confirm == 1) return true;
                if (confirm == 0) return false;
                System.out.println("Enter 1 or 0 only.");
            } catch (InputMismatchException e) {
                System.out.println("Invalid input!");
                sc.nextLine();
            }
        }
    }

    public static String hashPassword(String password) {
        if (password == null) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hashed = md.digest(password.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hashed) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException | java.io.UnsupportedEncodingException e) {
            System.out.println("Hashing error: " + e.getMessage());
            return null;
        }
    }

    // Create tables + default admin + scholarship table
    public static void createTablesAndDefaultAdmin(Connection conn) {
        String tblUser = "CREATE TABLE IF NOT EXISTS tbl_user (" +
                "u_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "u_name TEXT UNIQUE, " +
                "u_pass TEXT, " +
                "u_status TEXT DEFAULT 'Pending', " +
                "u_role TEXT DEFAULT 'User')";

        String tblCourse = "CREATE TABLE IF NOT EXISTS tbl_course (" +
                "c_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "c_name TEXT, " +
                "c_level TEXT, " +
                "c_section TEXT, " +
                "c_fname TEXT, " +
                "c_lname TEXT)";

        String tblApplicant = "CREATE TABLE IF NOT EXISTS tbl_applicant (" +
                "a_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "a_fname TEXT, " +
                "a_lname TEXT, " +
                "a_email TEXT, " +
                "a_type TEXT, " +
                "a_gpa DOUBLE, " +
                "course_id INTEGER, " +
                "FOREIGN KEY(course_id) REFERENCES tbl_course(c_id))";

        String tblScholarship = "CREATE TABLE IF NOT EXISTS tbl_scholarship (" +
                "s_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "s_name TEXT UNIQUE, " +
                "s_status TEXT DEFAULT 'Active', " +
                "s_limit INTEGER DEFAULT 1)";

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(tblUser);
            stmt.execute(tblCourse);
            stmt.execute(tblApplicant);
            stmt.execute(tblScholarship);

            String check = "SELECT u_pass FROM tbl_user WHERE u_name = 'clark'";
            try (ResultSet rs = stmt.executeQuery(check)) {
                if (!rs.next()) {
                    String hashed = hashPassword("1234");
                    String insert = "INSERT INTO tbl_user (u_name, u_pass, u_status, u_role) VALUES ('clark', ?, 'Approved', 'Admin')";
                    try (PreparedStatement ps = conn.prepareStatement(insert)) {
                        ps.setString(1, hashed);
                        ps.executeUpdate();
                        System.out.println("Default admin created (clark / 1234).");
                    }
                } else {
                    System.out.println("Default admin exists.");
                }
            }
        } catch (SQLException e) {
            System.out.println("Error creating tables: " + e.getMessage());
        }
    }

    // User registration
    public static void registerUser(Scanner sc, config db) {
        try {
            System.out.print("Enter username: ");
            String user = sc.next().trim();
            System.out.print("Enter password: ");
            String pass = sc.next().trim();
            String hashed = hashPassword(pass);

            System.out.print("Register as (1 = User, 2 = Admin): ");
            int roleChoice = sc.nextInt();
            String role = (roleChoice == 2) ? "Admin" : "User";

            String sql = "INSERT INTO tbl_user (u_name, u_pass, u_status, u_role) VALUES (?, ?, 'Pending', ?)";
            db.addRecord(sql, user, hashed, role);
            System.out.println("Registration complete! Wait for admin approval.");
        } catch (InputMismatchException e) {
            System.out.println("Invalid input!");
            sc.nextLine();
        }
    }

    // User login
    public static void loginUser(Scanner sc, config db, Connection conn) {
        try {
            System.out.print("Enter username: ");
            String user = sc.next().trim();
            System.out.print("Enter password: ");
            String pass = sc.next().trim();
            String hashed = hashPassword(pass);

            String sql = "SELECT * FROM tbl_user WHERE u_name = ? AND u_pass = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, user);
                ps.setString(2, hashed);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String status = rs.getString("u_status");
                        String role = rs.getString("u_role");

                        if ("clark".equalsIgnoreCase(user)) {
                            System.out.println("\nWelcome Default Admin Clark!");
                            runAdminDashboard(sc, db, conn);
                        } 
                        else if ("Admin".equalsIgnoreCase(role)) {
                            if ("Approved".equalsIgnoreCase(status)) {
                                System.out.println("\nWelcome, Secondary Admin " + user + "!");
                                runSubAdminDashboard(sc, conn);
                            } else {
                                System.out.println("Admin account pending approval by Clark.");
                            }
                        } 
                        else if ("Approved".equalsIgnoreCase(status)) {
                            System.out.println("\nWelcome, " + user + "!");
                            runUserDashboard(sc, db, conn, user);
                        } 
                        else {
                            System.out.println("Account pending admin approval.");
                        }

                    } else {
                        System.out.println("Invalid username or password.");
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Login error: " + e.getMessage());
        } catch (InputMismatchException e) {
            System.out.println("Invalid input!");
            sc.nextLine();
        }
    }

    // ADMIN DASHBOARD
    public static void runAdminDashboard(Scanner sc, config db, Connection conn) {
        int choice = -1;
        while (choice != 8) {
            try {
                System.out.println("\n===== ADMIN DASHBOARD =====");
                System.out.println("[1] View Users");
                System.out.println("[2] Approve User or Admin");
                System.out.println("[3] Scholarship Management");
                System.out.println("[4] Delete User");
                System.out.println("[5] Delete Applicant");
                System.out.println("[6] View All Courses");
                System.out.println("[7] Delete Course");
                System.out.println("[8] Logout");
                System.out.print("Enter choice: ");
                choice = sc.nextInt();

                switch (choice) {
                    case 1:
                        viewUsers(conn);
                        break;
                    case 2:
                        approveUserOrAdmin(sc, conn);
                        break;
                    case 3:
                        runScholarshipManagement(sc, conn);
                        break;
                    case 4:
                        if (confirmAction(sc, "Delete a user?")) deleteUser(sc, conn);
                        break;
                    case 5:
                        if (confirmAction(sc, "Delete an applicant?")) deleteApplicant(sc, conn);
                        break;
                    case 6:
                        viewAllCourses(conn);
                        break;
                    case 7:
                        if (confirmAction(sc, "Delete a course?")) deleteCourse(sc, conn);
                        break;
                    case 8:
                        System.out.println("Logging out...");
                        return;
                    default:
                        System.out.println("Invalid choice!");
                        break;
                }
            } catch (InputMismatchException e) {
                System.out.println("Invalid input!");
                sc.nextLine();
            }
        }
    }

    // SUB-ADMIN DASHBOARD
    public static void runSubAdminDashboard(Scanner sc, Connection conn) {
        int choice = -1;
        while (choice != 8) {
            try {
                System.out.println("\n===== SUB-ADMIN DASHBOARD =====");
                System.out.println("[1] View Users");
                System.out.println("[2] Approve User or Admin");
                System.out.println("[3] Scholarship Management");
                System.out.println("[4] Delete User");
                System.out.println("[5] Delete Applicant");
                System.out.println("[6] View All Courses");
                System.out.println("[7] Delete Course");
                System.out.println("[8] Logout");
                System.out.print("Enter choice: ");
                choice = sc.nextInt();

                switch (choice) {
                    case 1:
                        viewUsers(conn);
                        break;
                    case 2:
                        approveUserOrAdmin(sc, conn);
                        break;
                    case 3:
                        runScholarshipManagement(sc, conn);
                        break;
                    case 4:
                        deleteUserSubAdmin(sc, conn);
                        break;
                    case 5:
                        deleteApplicant(sc, conn);
                        break;
                    case 6:
                        viewAllCourses(conn);
                        break;
                    case 7:
                        deleteCourse(sc, conn);
                        break;
                    case 8:
                        System.out.println("Logging out...");
                        return;
                    default:
                        System.out.println("Invalid choice!");
                        break;
                }

            } catch (InputMismatchException e) {
                System.out.println("Invalid input!");
                sc.nextLine();
            }
        }
    }

    // SUB-ADMIN delete user (cannot delete Clark)
    public static void deleteUserSubAdmin(Scanner sc, Connection conn) {
        try {
            System.out.print("Enter username to delete: ");
            String username = sc.next();

            if ("clark".equalsIgnoreCase(username)) {
                System.out.println("You cannot delete the default admin (clark).");
                return;
            }

            String sql = "DELETE FROM tbl_user WHERE u_name = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username);
                int rows = ps.executeUpdate();
                if (rows > 0) System.out.println("User deleted successfully!");
                else System.out.println("User not found!");
            }
        } catch (SQLException e) {
            System.out.println("Error deleting user: " + e.getMessage());
        }
    }

    // VIEW USERS
    public static void viewUsers(Connection conn) {
        String sql = "SELECT u_id, u_name, u_status, u_role FROM tbl_user";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            System.out.println("\n================ USERS ================");
            System.out.printf("| %-5s | %-15s | %-10s | %-10s |\n",
                    "ID", "Username", "Status", "Role");
            System.out.println("---------------------------------------");

            while (rs.next()) {
                System.out.printf("| %-5d | %-15s | %-10s | %-10s |\n",
                        rs.getInt("u_id"), rs.getString("u_name"),
                        rs.getString("u_status"), rs.getString("u_role"));
            }

            System.out.println("=======================================");
        } catch (SQLException e) {
            System.out.println("Error viewing users: " + e.getMessage());
        }
    }

    // APPROVE USER
    public static void approveUserOrAdmin(Scanner sc, Connection conn) {
        try {
            System.out.print("Enter username to approve: ");
            String username = sc.next();
            String sql = "UPDATE tbl_user SET u_status = 'Approved' WHERE u_name = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username);
                int rows = ps.executeUpdate();
                if (rows > 0) System.out.println("User approved successfully!");
                else System.out.println("User not found!");
            }
        } catch (SQLException e) {
            System.out.println("Error approving user: " + e.getMessage());
        }
    }

    // DELETE USER
    public static void deleteUser(Scanner sc, Connection conn) {
        try {
            System.out.print("Enter username to delete: ");
            String username = sc.next();
            if ("clark".equalsIgnoreCase(username)) {
                System.out.println("You cannot delete the default admin (clark).");
                return;
            }
            String sql = "DELETE FROM tbl_user WHERE u_name = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username);
                int rows = ps.executeUpdate();
                if (rows > 0) System.out.println("User deleted successfully!");
                else System.out.println("User not found!");
            }
        } catch (SQLException e) {
            System.out.println("Error deleting user: " + e.getMessage());
        }
    }

    // DELETE APPLICANT
    public static void deleteApplicant(Scanner sc, Connection conn) {
        try {
            System.out.print("Enter Applicant ID to delete: ");
            int id = sc.nextInt();
            String sql = "DELETE FROM tbl_applicant WHERE a_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                int rows = ps.executeUpdate();
                if (rows > 0) System.out.println("Applicant deleted successfully!");
                else System.out.println("Applicant not found!");
            }
        } catch (SQLException e) {
            System.out.println("Error deleting applicant: " + e.getMessage());
        } catch (InputMismatchException e) {
            System.out.println("Invalid input!");
            sc.nextLine();
        }
    }

    // VIEW ONLY COURSE NAME
    public static void viewAllCourses(Connection conn) {
        String sql = "SELECT c_name FROM tbl_course";
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            System.out.println("\n========== ALL COURSES ==========");
            System.out.printf("| %-20s |\n", "Course");
            System.out.println("---------------------------------");

            while (rs.next()) {
                System.out.printf("| %-20s |\n",
                        rs.getString("c_name"));
            }

            System.out.println("---------------------------------");
        } catch (SQLException e) {
            System.out.println("Error viewing courses: " + e.getMessage());
        }
    }
    
    // DELETE COURSE
    public static void deleteCourse(Scanner sc, Connection conn) {
        try {
            System.out.print("Enter Course ID to delete: ");
            int id = sc.nextInt();
            String sql = "DELETE FROM tbl_course WHERE c_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                int rows = ps.executeUpdate();
                if (rows > 0) System.out.println("Course deleted successfully!");
                else System.out.println("Course not found!");
            }
        } catch (SQLException e) {
            System.out.println("Error deleting course: " + e.getMessage());
        } catch (InputMismatchException e) {
            System.out.println("Invalid input!");
            sc.nextLine();
        }
    }

    // USER DASHBOARD
    public static void runUserDashboard(Scanner sc, config db, Connection conn, String username) {
        int choice = -1;
        while (choice != 4) {
            try {
                System.out.println("\n===== USER DASHBOARD =====");
                System.out.println("[1] Apply for Scholarship");
                System.out.println("[2] View My Applications");
                System.out.println("[3] Update My Info");
                System.out.println("[4] Logout");
                System.out.print("Enter choice: ");
                choice = sc.nextInt();

                switch (choice) {
                    case 1:
                        applyForScholarship(sc, db, conn, username);
                        break;
                    case 2:
                        viewMyApplications(conn, username);
                        break;
                    case 3:
                        updateUserInfo(sc, conn, username);
                        break;
                    case 4:
                        System.out.println("Logging out...");
                        return;
                    default:
                        System.out.println("Invalid choice!");
                        break;
                }

            } catch (InputMismatchException e) {
                System.out.println("Invalid input!");
                sc.nextLine();
            }
        }
    }

    // APPLY FOR SCHOLARSHIP WITH LIMIT CHECK (Option A)
    public static void applyForScholarship(Scanner sc, config db, Connection conn, String username) {
        try {
            sc.nextLine();
            System.out.print("Enter first name: ");
            String fname = sc.nextLine().trim();
            System.out.print("Enter last name: ");
            String lname = sc.nextLine().trim();
            System.out.print("Enter email: ");
            String email = sc.nextLine().trim();

            // Show active scholarships
            System.out.println("\n===== AVAILABLE SCHOLARSHIPS =====");
            String sqlS = "SELECT * FROM tbl_scholarship WHERE s_status = 'Active'";
            Statement st = conn.createStatement();
            ResultSet rsS = st.executeQuery(sqlS);

            List<Integer> ids = new ArrayList<>();
            while (rsS.next()) {
                System.out.println("[" + rsS.getInt("s_id") + "] " + rsS.getString("s_name") +
                                   "  (Limit: " + rsS.getInt("s_limit") + ")");
                ids.add(rsS.getInt("s_id"));
            }

            if (ids.isEmpty()) {
                System.out.println("No active scholarships available!");
                return;
            }

            System.out.print("Select scholarship ID: ");
            int sid = sc.nextInt();

            // Check if scholarship exists
            rsS = st.executeQuery("SELECT s_name, s_limit FROM tbl_scholarship WHERE s_id = " + sid);
            if (!rsS.next()) {
                System.out.println("Invalid scholarship ID!");
                return;
            }

            String type = rsS.getString("s_name");
            int limit = rsS.getInt("s_limit");

            // Count existing applicants of this scholarship
            String sqlCount = "SELECT COUNT(*) AS total FROM tbl_applicant WHERE a_type = ?";
            PreparedStatement psCount = conn.prepareStatement(sqlCount);
            psCount.setString(1, type);
            ResultSet rsCount = psCount.executeQuery();

            int current = rsCount.next() ? rsCount.getInt("total") : 0;

            if (current >= limit) {
                System.out.println("\n❌ This scholarship has reached its maximum limit (" + limit + ").");
                return;
            }

            // GPA
            System.out.print("Enter GPA: ");
            double gpa = sc.nextDouble();
            sc.nextLine();

            // COURSE INPUT
            System.out.print("Enter course name: ");
            String course = sc.nextLine().trim();
            System.out.print("Enter level: ");
            String level = sc.nextLine().trim();
            System.out.print("Enter section: ");
            String section = sc.nextLine().trim();

            String sqlCourse = "INSERT INTO tbl_course (c_name, c_level, c_section, c_fname, c_lname) VALUES (?, ?, ?, ?, ?)";
            db.addRecord(sqlCourse, course, level, section, fname, lname);

            ResultSet rs = conn.createStatement().executeQuery("SELECT last_insert_rowid() AS id");
            int course_id = rs.next() ? rs.getInt("id") : 0;

            String sqlApplicant = "INSERT INTO tbl_applicant (a_fname, a_lname, a_email, a_type, a_gpa, course_id) VALUES (?, ?, ?, ?, ?, ?)";
            db.addRecord(sqlApplicant, fname, lname, email, type, gpa, course_id);

            System.out.println("\nScholarship application submitted successfully!");
            System.out.println("Type: " + type);

        } catch (SQLException e) {
            System.out.println("Error applying for scholarship: " + e.getMessage());
        } catch (InputMismatchException e) {
            System.out.println("Invalid input!");
            sc.nextLine();
        }
    }

    public static void viewMyApplications(Connection conn, String username) {
        String sql = "SELECT a.a_fname, a.a_lname, a.a_email, a.a_type, a.a_gpa, " +
                     "c.c_name, c.c_level, c.c_section " +
                     "FROM tbl_applicant a " +
                     "LEFT JOIN tbl_course c ON a.course_id = c.c_id";

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            System.out.println("\n================ MY APPLICATIONS ================");
            System.out.printf("| %-15s | %-15s | %-20s | %-20s | %-5s | %-10s |\n",
                    "First Name", "Last Name", "Email", "Scholarship", "GPA", "Course");

            System.out.println("---------------------------------------------------------------------------------------");

            while (rs.next()) {
                System.out.printf("| %-15s | %-15s | %-20s | %-20s | %-5.2f | %-10s |\n",
                        rs.getString("a_fname"), rs.getString("a_lname"),
                        rs.getString("a_email"), rs.getString("a_type"),
                        rs.getDouble("a_gpa"), rs.getString("c_name"));
            }

            System.out.println("=======================================================================================");

        } catch (SQLException e) {
            System.out.println("Error viewing applications: " + e.getMessage());
        }
    }

    // UPDATE USER PASSWORD
    public static void updateUserInfo(Scanner sc, Connection conn, String username) {
        try {
            System.out.print("Enter new password: ");
            String pass = sc.next();
            String hashed = hashPassword(pass);
            String sql = "UPDATE tbl_user SET u_pass = ? WHERE u_name = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, hashed);
                ps.setString(2, username);
                int rows = ps.executeUpdate();
                if (rows > 0) System.out.println("Password updated!");
                else System.out.println("Update failed!");
            }
        } catch (SQLException e) {
            System.out.println("Update error: " + e.getMessage());
        }
    }

    // SCHOLARSHIP MANAGEMENT MENU
    public static void runScholarshipManagement(Scanner sc, Connection conn) {
        int choice = -1;

        while (choice != 5) {
            System.out.println("\n===== SCHOLARSHIP MANAGEMENT =====");
            System.out.println("[1] Add Scholarship");
            System.out.println("[2] View Scholarships");
            System.out.println("[3] Update Scholarship");
            System.out.println("[4] Delete Scholarship");
            System.out.println("[5] Back");
            System.out.print("Enter choice: ");
            choice = sc.nextInt();

            switch (choice) {
                case 1:
                    addScholarship(sc, conn);
                    break;
                case 2:
                    viewScholarships(conn);
                    break;
                case 3:
                    updateScholarship(sc, conn);
                    break;
                case 4:
                    deleteScholarship(sc, conn);
                    break;
                case 5:
                    return;
                default:
                    System.out.println("Invalid choice!");
                    break;
            }
        }
    }

    // ADD SCHOLARSHIP
    public static void addScholarship(Scanner sc, Connection conn) {
        try {
            sc.nextLine();
            System.out.print("Enter scholarship name: ");
            String name = sc.nextLine().trim();
            System.out.print("Enter limit (# of students who can avail): ");
            int limit = sc.nextInt();

            String sql = "INSERT INTO tbl_scholarship (s_name, s_limit) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, name);
                ps.setInt(2, limit);
                ps.executeUpdate();
                System.out.println("Scholarship added successfully!");
            }
        } catch (SQLException e) {
            System.out.println("Error adding scholarship: " + e.getMessage());
        }
    }

    // VIEW SCHOLARSHIPS
    public static void viewScholarships(Connection conn) {
        String sql = "SELECT * FROM tbl_scholarship";
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            System.out.println("\n===== SCHOLARSHIPS =====");
            System.out.printf("| %-5s | %-20s | %-10s | %-5s |\n",
                    "ID", "Name", "Status", "Limit");
            System.out.println("-----------------------------------------------");

            while (rs.next()) {
                System.out.printf("| %-5d | %-20s | %-10s | %-5d |\n",
                        rs.getInt("s_id"),
                        rs.getString("s_name"),
                        rs.getString("s_status"),
                        rs.getInt("s_limit"));
            }

        } catch (SQLException e) {
            System.out.println("Error viewing scholarships: " + e.getMessage());
        }
    }

    // UPDATE SCHOLARSHIP
    public static void updateScholarship(Scanner sc, Connection conn) {
        try {
            System.out.print("Enter Scholarship ID to update: ");
            int id = sc.nextInt();

            System.out.println("[1] Change Status");
            System.out.println("[2] Change Limit");
            System.out.print("Enter choice: ");
            int ch = sc.nextInt();

            switch (ch) {
                case 1:
                    System.out.print("Enter new status (Active/Inactive): ");
                    String status = sc.next();
                    String sql1 = "UPDATE tbl_scholarship SET s_status = ? WHERE s_id = ?";
                    try (PreparedStatement ps = conn.prepareStatement(sql1)) {
                        ps.setString(1, status);
                        ps.setInt(2, id);
                        ps.executeUpdate();
                        System.out.println("Status updated!");
                    }
                    break;

                case 2:
                    System.out.print("Enter new limit: ");
                    int limit = sc.nextInt();
                    String sql2 = "UPDATE tbl_scholarasteryship SET s_limit = ? WHERE s_id = ?";
                    try (PreparedStatement ps = conn.prepareStatement(sql2)) {
                        ps.setInt(1, limit);
                        ps.setInt(2, id);
                        ps.executeUpdate();
                        System.out.println("Limit updated!");
                    }
                    break;

                default:
                    System.out.println("Invalid choice!");
                    break;
            }

        } catch (SQLException e) {
            System.out.println("Error updating scholarship: " + e.getMessage());
        }
    }

    // DELETE SCHOLARSHIP
    public static void deleteScholarship(Scanner sc, Connection conn) {
        try {
            System.out.print("Enter Scholarship ID to delete: ");
            int id = sc.nextInt();
            String sql = "DELETE FROM tbl_scholarship WHERE s_id = ?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                int rows = ps.executeUpdate();

                if (rows > 0) System.out.println("Scholarship deleted!");
                else System.out.println("Not found!");
            }
        } catch (SQLException e) {
            System.out.println("Error deleting scholarship: " + e.getMessage());
        }
    }

}
