package test;

import data.EquipmentService;
import java.sql.*;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class IntegrationTest {
    @FunctionalInterface interface Checked { void run() throws Exception; }
    static void check(boolean value,String message) { if(!value) throw new AssertionError(message); }
    static void fails(Checked action, String message) throws Exception { try { action.run(); } catch(IllegalArgumentException | SQLIntegrityConstraintViolationException e) { return; } throw new AssertionError(message); }
    static int id(EquipmentService s,String sql,Object value) throws Exception { return ((Number)s.query(sql,value).rows().get(0)[0]).intValue(); }
    public static void main(String[] args) throws Exception {
        String url=System.getenv().getOrDefault("DB_URL","jdbc:mysql://localhost:3306/campus_equipment");
        String user=System.getenv("DB_USER"), pass=System.getenv("DB_PASSWORD");
        if(user==null || pass==null) throw new IllegalStateException("Set DB_USER and DB_PASSWORD");
        EquipmentService s=new EquipmentService(url,user,pass);
        String token="test_"+UUID.randomUUID().toString().substring(0,8), email=token+"@example.edu";
        Integer category=null, borrower=null, equipment=null; LocalDate today=LocalDate.now();
        try {
            s.saveCategory(null,token); category=id(s,"SELECT CategoryID FROM Categories WHERE CategoryName=?",token);
            s.saveBorrower(null,"Test "+token,email,"Student"); borrower=id(s,"SELECT BorrowerID FROM Borrowers WHERE CampusEmail=?",email);
            s.saveEquipment(null,category,token,"Test equipment","Active"); equipment=id(s,"SELECT EquipmentID FROM Equipments WHERE AssetTag=?",token);
            final int eq=equipment, bor=borrower, cat=category;
            s.saveCategory(cat,token+"_updated"); s.saveBorrower(bor,"Updated "+token,email,"Staff");
            s.saveEquipment(eq,cat,token,"Updated equipment","Active");
            fails(()->s.saveBorrower(null,"Invalid","bad-email","Student"),"Invalid email accepted");
            fails(()->s.saveEquipment(null,cat,token,"Duplicate","Active"),"Duplicate asset tag accepted");
            fails(()->s.checkout(bor,eq,today,today.minusDays(1)),"Invalid due date accepted");
            CountDownLatch gate=new CountDownLatch(1); AtomicInteger successes=new AtomicInteger(), rejected=new AtomicInteger();
            ExecutorService pool=Executors.newFixedThreadPool(2);
            try {
                Callable<Void> task=()->{ gate.await(); try { s.checkout(bor,eq,today,today.plusDays(1)); successes.incrementAndGet(); } catch(IllegalArgumentException | SQLIntegrityConstraintViolationException e) { rejected.incrementAndGet(); } return null; };
                Future<Void> a=pool.submit(task), b=pool.submit(task); gate.countDown(); a.get(); b.get();
            } finally { pool.shutdownNow(); }
            check(successes.get()==1 && rejected.get()==1,"Concurrent checkout should allow exactly one loan");
            int loan=id(s,"SELECT LoanID FROM Loans WHERE EquipmentID=? AND ReturnDate IS NULL",eq);
            fails(()->s.startMaintenance(eq,"Broken",today),"Borrowed item sent to repair");
            fails(()->s.saveEquipment(eq,cat,token,"Updated equipment","Retired"),"Borrowed item retired");
            fails(()->s.returnLoan(loan,today.minusDays(1)),"Invalid return date accepted");
            fails(()->{try(Connection c=s.connect(); PreparedStatement p=c.prepareStatement("INSERT INTO Loans(BorrowerID,EquipmentID,CheckoutDate,DueDate) VALUES (?,?,?,?)")) { p.setInt(1,bor);p.setInt(2,eq);p.setObject(3,today);p.setObject(4,today);p.executeUpdate(); }},"Database allowed duplicate open loan");
            s.returnLoan(loan,today); fails(()->s.returnLoan(loan,today),"Returned loan returned twice");
            s.startMaintenance(eq,"Testing repair",today);
            int repair=id(s,"SELECT MaintenanceID FROM MaintenanceRecords WHERE EquipmentID=? AND EndDate IS NULL",eq);
            fails(()->s.checkout(bor,eq,today,today),"Item in repair was borrowed");
            fails(()->s.startMaintenance(eq,"Duplicate",today),"Duplicate active repair accepted");
            fails(()->s.finishMaintenance(repair,today.minusDays(1)),"Invalid repair completion accepted");
            fails(()->{try(Connection c=s.connect(); PreparedStatement p=c.prepareStatement("INSERT INTO MaintenanceRecords(EquipmentID,IssueDescription,StartDate) VALUES (?,?,?)")) {p.setInt(1,eq);p.setString(2,"Duplicate");p.setObject(3,today);p.executeUpdate();}},"Database allowed duplicate active repair");
            s.finishMaintenance(repair,today);
            check("Active".equals(s.query("SELECT ServiceStatus FROM Equipments WHERE EquipmentID=?",eq).rows().get(0)[0]),"Repair did not restore status");
            s.saveEquipment(eq,cat,token,"Updated equipment","Retired");
            fails(()->s.checkout(bor,eq,today,today),"Retired item was borrowed");
            // delete test
            check(!s.deleteEquipmentById(eq).isEmpty(),"Item with history deleted");
            check(!s.deleteBorrowerById(bor).isEmpty(),"Borrower with loans deleted");
            check(!s.deleteCategoryById(cat).isEmpty(),"Category in use deleted");
            s.saveEquipment(null,cat,token+"_x","Disposable","Active");
            int disposable=id(s,"SELECT EquipmentID FROM Equipments WHERE AssetTag=?",token+"_x");
            check(s.deleteEquipmentById(disposable).isEmpty(),"Delete of unused item failed");
            System.out.println("PASS: CRUD, validation, simultaneous checkout, database constraints, returns, and maintenance");
        } finally {
            try(Connection c=s.connect()) {
                if(equipment!=null) { try(PreparedStatement p=c.prepareStatement("DELETE FROM Loans WHERE EquipmentID=?")) {p.setInt(1,equipment);p.executeUpdate();} try(PreparedStatement p=c.prepareStatement("DELETE FROM MaintenanceRecords WHERE EquipmentID=?")) {p.setInt(1,equipment);p.executeUpdate();} try(PreparedStatement p=c.prepareStatement("DELETE FROM Equipments WHERE EquipmentID=?")) {p.setInt(1,equipment);p.executeUpdate();} }
                if(borrower!=null) try(PreparedStatement p=c.prepareStatement("DELETE FROM Borrowers WHERE BorrowerID=?")) {p.setInt(1,borrower);p.executeUpdate();}
                if(category!=null) try(PreparedStatement p=c.prepareStatement("DELETE FROM Categories WHERE CategoryID=?")) {p.setInt(1,category);p.executeUpdate();}
            }
        }
    }
}
