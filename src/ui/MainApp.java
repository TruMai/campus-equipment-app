package ui;
import java.sql.*;

public class MainApp {
    public static void main(java.lang.String[] args){
        try {
            // Connect to the DB specifying  user, password
            Connection conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/campus_equipment",
                "root",
                "burgersalad"
            );
            System.out.println("Connected to: " + conn.getCatalog());

            // Create and execute SQL statement
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery("SELECT DATABASE()");

            while (rs.next()){
                System.out.println("Active DB: " + rs.getString(1));
            }
            // Release resources in reverse order
            rs.close();
            stmt.close();
            conn.close();

        } catch (SQLException se) {
            System.out.println("SQL Exception:" + se.getMessage());
            se.printStackTrace(System.out);
        }
       
    }
}
