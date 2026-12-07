package data;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class EquipmentService {
    private final String url, user, password;
    public record Choice(int id, String label) { public String toString() { return label; } }
    public record Data(List<String> columns, List<Object[]> rows) {}
    @FunctionalInterface private interface Transaction { void run(Connection c) throws Exception; }

    public EquipmentService(String url, String user, String password) { this.url=url; this.user=user; this.password=password; }
    public Connection connect() throws SQLException { return DriverManager.getConnection(url, user, password); }
    private static void required(String value, String label, int max) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " is required");
        if (value.trim().length() > max) throw new IllegalArgumentException(label + " must not exceed " + max + " characters");
    }
    private static void dateOrder(LocalDate first, LocalDate last, String message) {
        if (first == null || last == null || last.isBefore(first)) throw new IllegalArgumentException(message);
    }
    private void transaction(Transaction action) throws Exception {
        try (Connection c=connect()) {
            c.setAutoCommit(false);
            try { action.run(c); c.commit(); }
            catch (Exception e) { c.rollback(); throw e; }
        }
    }
    private static void lockEquipment(Connection c, int id) throws SQLException {
        try (PreparedStatement p=c.prepareStatement("SELECT EquipmentID FROM Equipments WHERE EquipmentID=? FOR UPDATE")) {
            p.setInt(1,id); try (ResultSet r=p.executeQuery()) { if (!r.next()) throw new IllegalArgumentException("Equipment not found"); }
        }
    }
    private static boolean exists(Connection c, String sql, int id) throws SQLException {
        try (PreparedStatement p=c.prepareStatement(sql)) { p.setInt(1,id); try (ResultSet r=p.executeQuery()) { return r.next(); } }
    }
    private static void execute(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement p=c.prepareStatement(sql)) {
            for(int i=0;i<values.length;i++) p.setObject(i+1,values[i]);
            if (p.executeUpdate()==0) throw new IllegalArgumentException("Record not found or unchanged");
        }
    }
    public Data query(String sql, Object... params) throws SQLException {
        try (Connection c=connect(); PreparedStatement p=c.prepareStatement(sql)) {
            for(int i=0;i<params.length;i++) p.setObject(i+1,params[i]);
            try(ResultSet r=p.executeQuery()) {
                ResultSetMetaData m=r.getMetaData(); List<String> columns=new ArrayList<>(); List<Object[]> rows=new ArrayList<>();
                for(int i=1;i<=m.getColumnCount();i++) columns.add(m.getColumnLabel(i));
                while(r.next()) { Object[] row=new Object[columns.size()]; for(int i=0;i<row.length;i++) row[i]=r.getObject(i+1); rows.add(row); }
                return new Data(columns,rows);
            }
        }
    }
    public List<Choice> choices(String sql) throws SQLException {
        Data d=query(sql); List<Choice> choices=new ArrayList<>();
        for(Object[] r:d.rows()) choices.add(new Choice(((Number)r[0]).intValue(),String.valueOf(r[1])));
        return choices;
    }
    public void saveCategory(Integer id, String name) throws Exception {
        required(name,"Category name",100);
        try(Connection c=connect()) { if(id==null) execute(c,"INSERT INTO Categories(CategoryName) VALUES (?)",name.trim());
            else execute(c,"UPDATE Categories SET CategoryName=? WHERE CategoryID=?",name.trim(),id); }
    }
    public void saveBorrower(Integer id, String name, String email, String type) throws Exception {
        required(name,"Name",100); required(email,"Email",100);
        if (!email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw new IllegalArgumentException("Enter a valid email address");
        if (!List.of("Student","Faculty","Staff").contains(type)) throw new IllegalArgumentException("Invalid borrower type");
        try(Connection c=connect()) { if(id==null) execute(c,"INSERT INTO Borrowers(Name,CampusEmail,BorrowerType) VALUES (?,?,?)",name.trim(),email.trim(),type);
            else execute(c,"UPDATE Borrowers SET Name=?,CampusEmail=?,BorrowerType=? WHERE BorrowerID=?",name.trim(),email.trim(),type,id); }
    }
    public void saveEquipment(Integer id, int category, String tag, String name, String status) throws Exception {
        required(tag,"Asset tag",50); required(name,"Equipment name",100);
        if (!List.of("Active","Under Repair","Retired").contains(status)) throw new IllegalArgumentException("Invalid equipment status");
        if (id==null) {
            if (status.equals("Under Repair")) throw new IllegalArgumentException("Create a maintenance record in the Maintenance tab");
            try(Connection c=connect()) { execute(c,"INSERT INTO Equipments(CategoryID,AssetTag,ItemName,ServiceStatus) VALUES (?,?,?,?)",category,tag.trim(),name.trim(),status); }
            return;
        }
        transaction(c->{
            lockEquipment(c,id);
            boolean maintenance=exists(c,"SELECT 1 FROM MaintenanceRecords WHERE EquipmentID=? AND EndDate IS NULL",id);
            boolean loan=exists(c,"SELECT 1 FROM Loans WHERE EquipmentID=? AND ReturnDate IS NULL",id);
            if (maintenance && !status.equals("Under Repair")) throw new IllegalArgumentException("Complete the active maintenance record first");
            if (!maintenance && status.equals("Under Repair")) throw new IllegalArgumentException("Create a maintenance record in the Maintenance tab");
            if (loan && !status.equals("Active")) throw new IllegalArgumentException("A checked-out item cannot be changed to this status");
            execute(c,"UPDATE Equipments SET CategoryID=?,AssetTag=?,ItemName=?,ServiceStatus=? WHERE EquipmentID=?",category,tag.trim(),name.trim(),status,id);
        });
    }
        
    public String deleteCategoryById(int categoryId) {
        Connection conn = null;
        try {
            conn = connect();

            // count equipment that still uses category
            PreparedStatement pStmt = conn.prepareStatement(
                "SELECT COUNT(*) AS total FROM Equipments WHERE CategoryID = ?");
            pStmt.setInt(1, categoryId);
            ResultSet rs = pStmt.executeQuery();
            rs.next();
            int total = rs.getInt("total");
            rs.close();
            pStmt.close();

            // refuse if the category is in use
            if (total > 0) {
                return "Cannot delete: equipment uses this category";
            }

            // delete the category
            PreparedStatement deleteStmt = conn.prepareStatement(
                "DELETE FROM Categories WHERE CategoryID = ?");
            deleteStmt.setInt(1, categoryId);
            int rowsDeleted = deleteStmt.executeUpdate();
            deleteStmt.close();
            if (rowsDeleted == 0) { return "Category not found"; }
            return "";
        } catch (SQLException se) {
            return "Database error: " + se.getMessage();
        } finally {
            try { if (conn != null) conn.close();}
            catch (SQLException se) { System.out.println("SQL Exception: " + se.getMessage()); }
        }
    }

    public String deleteBorrowerById(int borrowerId) {
        Connection conn = null;
        try {
            conn = connect();

            // count loans made by borrower
            PreparedStatement checkStmt = conn.prepareStatement(
                "SELECT COUNT(*) AS total FROM Loans WHERE BorrowerID = ?");
            checkStmt.setInt(1, borrowerId);
            ResultSet rs = checkStmt.executeQuery();
            rs.next();
            int total = rs.getInt("total");
            rs.close();
            checkStmt.close();

            // refuse if borrower has loan history
            if (total > 0) {
                return "Cannot delete: this borrower has loan history";
            }

            // delete borrower
            PreparedStatement deleteStmt = conn.prepareStatement(
                "DELETE FROM Borrowers WHERE BorrowerID = ?");
            deleteStmt.setInt(1, borrowerId);
            int rowsDeleted = deleteStmt.executeUpdate();
            deleteStmt.close();
            if (rowsDeleted == 0) {
                return "Borrower not found";
            }
            return "";
        } catch (SQLException se) {
            return "Database error: " + se.getMessage();
        } finally {
            try { if (conn != null) conn.close(); }
            catch (SQLException se) { System.out.println("SQL Exception closing connection: " + se.getMessage()); }
        }
    }

    public String deleteEquipmentById(int equipmentId) {
        Connection conn = null;
        try {
            conn = connect();
            conn.setAutoCommit(false);   // begin transaction

            //count loans for item
            PreparedStatement loanStmt = conn.prepareStatement(
                "SELECT COUNT(*) AS total FROM Loans WHERE EquipmentID = ?");
            loanStmt.setInt(1, equipmentId);
            ResultSet loanRs = loanStmt.executeQuery();
            loanRs.next();
            int loanCount = loanRs.getInt("total");
            loanRs.close();
            loanStmt.close();
            if (loanCount > 0) {
                return "Cannot delete: this item has loan history. Retire it instead";
            }

            //count maintenance records for item
            PreparedStatement repairStmt = conn.prepareStatement(
                "SELECT COUNT(*) AS total FROM MaintenanceRecords WHERE EquipmentID = ?");
            repairStmt.setInt(1, equipmentId);
            ResultSet repairRs = repairStmt.executeQuery();
            repairRs.next();
            int repairCount = repairRs.getInt("total");
            repairRs.close();
            repairStmt.close();
            if (repairCount > 0) {
                return "Cannot delete: this item has maintenance history. Retire it instead";
            }

            // delete the item, then save transaction
            PreparedStatement deleteStmt = conn.prepareStatement(
                "DELETE FROM Equipments WHERE EquipmentID = ?");
            deleteStmt.setInt(1, equipmentId);
            int rowsDeleted = deleteStmt.executeUpdate();
            deleteStmt.close();
            if (rowsDeleted == 0) {
                return "Equipment not found";
            }
            conn.commit();
            return "";
        } catch (SQLException se) {
            try { if (conn != null) conn.rollback(); }   // rollback
            catch (SQLException se2) { System.out.println("SQL Exception: " + se2.getMessage()); }
            return "Database error: " + se.getMessage();
        } finally {
            try { if (conn != null) conn.close(); }
            catch (SQLException se) { System.out.println("SQL Exception: " + se.getMessage()); }
        }
    }

    public void checkout(int borrower, int equipment, LocalDate checkout, LocalDate due) throws Exception {
        dateOrder(checkout,due,"Due date cannot be earlier than checkout date");
        transaction(c->{
            lockEquipment(c,equipment);
            if(!exists(c,"SELECT 1 FROM Equipments WHERE EquipmentID=? AND ServiceStatus='Active'",equipment)) throw new IllegalArgumentException("This equipment is unavailable");
            if(exists(c,"SELECT 1 FROM Loans WHERE EquipmentID=? AND ReturnDate IS NULL",equipment)) throw new IllegalArgumentException("This equipment is already checked out");
            if(exists(c,"SELECT 1 FROM MaintenanceRecords WHERE EquipmentID=? AND EndDate IS NULL",equipment)) throw new IllegalArgumentException("This equipment is under maintenance");
            execute(c,"INSERT INTO Loans(BorrowerID,EquipmentID,CheckoutDate,DueDate) VALUES (?,?,?,?)",borrower,equipment,checkout,due);
        });
    }
    public void returnLoan(int loanId, LocalDate date) throws Exception {
        if(date==null) throw new IllegalArgumentException("Enter a return date");
        transaction(c->{
            int equipment;
            try(PreparedStatement p=c.prepareStatement("SELECT EquipmentID FROM Loans WHERE LoanID=?")) {
                p.setInt(1,loanId); try(ResultSet r=p.executeQuery()) { if(!r.next()) throw new IllegalArgumentException("Loan record not found"); equipment=r.getInt(1); }
            }
            lockEquipment(c,equipment);
            LocalDate checkout;
            try(PreparedStatement p=c.prepareStatement("SELECT CheckoutDate FROM Loans WHERE LoanID=? AND ReturnDate IS NULL")) {
                p.setInt(1,loanId); try(ResultSet r=p.executeQuery()) { if(!r.next()) throw new IllegalArgumentException("This loan has already been returned"); checkout=r.getDate(1).toLocalDate(); }
            }
            dateOrder(checkout,date,"Return date cannot be earlier than checkout date");
            execute(c,"UPDATE Loans SET ReturnDate=? WHERE LoanID=? AND ReturnDate IS NULL",date,loanId);
        });
    }
    public void startMaintenance(int equipment, String issue, LocalDate start) throws Exception {
        required(issue,"Maintenance issue",65535); if(start==null) throw new IllegalArgumentException("Enter a start date");
        transaction(c->{
            lockEquipment(c,equipment);
            if(!exists(c,"SELECT 1 FROM Equipments WHERE EquipmentID=? AND ServiceStatus='Active'",equipment)) throw new IllegalArgumentException("Only active equipment can be sent for maintenance");
            if(exists(c,"SELECT 1 FROM Loans WHERE EquipmentID=? AND ReturnDate IS NULL",equipment)) throw new IllegalArgumentException("Return this item before sending it for maintenance");
            if(exists(c,"SELECT 1 FROM MaintenanceRecords WHERE EquipmentID=? AND EndDate IS NULL",equipment)) throw new IllegalArgumentException("This equipment already has an active maintenance record");
            execute(c,"INSERT INTO MaintenanceRecords(EquipmentID,IssueDescription,StartDate) VALUES (?,?,?)",equipment,issue.trim(),start);
            execute(c,"UPDATE Equipments SET ServiceStatus='Under Repair' WHERE EquipmentID=?",equipment);
        });
    }
    public void finishMaintenance(int id, LocalDate end) throws Exception {
        if(end==null) throw new IllegalArgumentException("Enter a completion date");
        transaction(c->{
            int equipment;
            try(PreparedStatement p=c.prepareStatement("SELECT EquipmentID FROM MaintenanceRecords WHERE MaintenanceID=?")) {
                p.setInt(1,id); try(ResultSet r=p.executeQuery()) { if(!r.next()) throw new IllegalArgumentException("Maintenance record not found"); equipment=r.getInt(1); }
            }
            lockEquipment(c,equipment);
            LocalDate start;
            try(PreparedStatement p=c.prepareStatement("SELECT StartDate FROM MaintenanceRecords WHERE MaintenanceID=? AND EndDate IS NULL")) {
                p.setInt(1,id); try(ResultSet r=p.executeQuery()) { if(!r.next()) throw new IllegalArgumentException("This maintenance record is already complete"); start=r.getDate(1).toLocalDate(); }
            }
            dateOrder(start,end,"Completion date cannot be earlier than start date");
            execute(c,"UPDATE MaintenanceRecords SET EndDate=? WHERE MaintenanceID=? AND EndDate IS NULL",end,id);
            execute(c,"UPDATE Equipments SET ServiceStatus='Active' WHERE EquipmentID=?",equipment);
        });
    }
}