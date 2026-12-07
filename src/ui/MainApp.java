package ui;

import data.EquipmentService;
import data.EquipmentService.Choice;
import data.EquipmentService.Data;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class MainApp extends JFrame {
    private final EquipmentService service;
    private final JTable equipment=new JTable(), categories=new JTable(), borrowers=new JTable(), loans=new JTable(), maintenance=new JTable();
    private final JTextField equipmentSearch=new JTextField(14), loanSearch=new JTextField(12), loanFrom=new JTextField(9), loanTo=new JTextField(9);
    private final JTextField borrowerSearch=new JTextField(16), categorySearch=new JTextField(16);
    private final JComboBox<String> equipmentFilter=new JComboBox<>(new String[]{"All","Available","On loan","Under repair","Retired"});
    private final JComboBox<String> loanFilter=new JComboBox<>(new String[]{"All","On loan","Overdue","Returned"});
    @FunctionalInterface interface Action { void run() throws Exception; }

    private MainApp(EquipmentService service) {
        super("Campus Equipment Manager"); this.service=service;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); setSize(1120,680); setLocationRelativeTo(null);
        JTabbedPane tabs=new JTabbedPane();
        tabs.add("Equipment",equipmentPanel()); tabs.add("Loans and returns",loanPanel()); tabs.add("Maintenance",maintenancePanel());
        tabs.add("Borrower",borrowerPanel()); tabs.add("Category",categoryPanel());
        setContentPane(tabs); attempt(this::refreshAll);
    }
    private static JButton button(String label, Action action) {
        JButton b=new JButton(label); b.addActionListener(e->attempt(action)); return b;
    }
    private static void attempt(Action action) {
        try { action.run(); }
        catch(Exception e) {
            String msg=e.getMessage();
            if(e instanceof SQLException sql && "23000".equals(sql.getSQLState())) msg="Duplicate data, missing related data, or a database constraint violation. Check the asset tag, email, and current status.";
            if(msg==null || msg.isBlank()) msg=e.toString();
            JOptionPane.showMessageDialog(null,msg,"Operation failed",JOptionPane.ERROR_MESSAGE);
        }
    }
    private static JPanel panel(JTable table, JPanel top) {
        table.setAutoCreateRowSorter(true); table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel result=new JPanel(new BorderLayout(5,5)); result.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        result.add(top,BorderLayout.NORTH); result.add(new JScrollPane(table),BorderLayout.CENTER); return result;
    }
    private JPanel equipmentPanel() {
        JPanel top=new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search name / tag / category")); top.add(equipmentSearch); top.add(equipmentFilter);
        top.add(button("Search",this::refreshEquipment)); top.add(button("Add",()->equipmentDialog(false))); top.add(button("Edit",()->equipmentDialog(true))); top.add(button("Delete",this::deleteEquipment));
        return panel(equipment,top);
    }
    private JPanel loanPanel() {
        JPanel top=new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Name / email / equipment")); top.add(loanSearch); top.add(loanFilter);
        top.add(new JLabel("Checkout dates")); top.add(loanFrom); top.add(new JLabel("to")); top.add(loanTo);
        top.add(button("Search",this::refreshLoans)); top.add(button("Check out",this::checkoutDialog)); top.add(button("Return",this::returnDialog));
        JPanel p=panel(loans,top); p.add(new JLabel("Date format: YYYY-MM-DD. Overdue status uses the database server date."),BorderLayout.SOUTH); return p;
    }
    private JPanel maintenancePanel() {
        JPanel top=new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(button("Refresh",this::refreshMaintenance)); top.add(button("Start maintenance",this::maintenanceDialog)); top.add(button("Complete maintenance",this::finishDialog));
        return panel(maintenance,top);
    }
    private JPanel borrowerPanel() {
        JPanel top=new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Name / email")); top.add(borrowerSearch); top.add(button("Search",this::refreshBorrowers)); top.add(button("Add borrower",()->borrowerDialog(false))); top.add(button("Edit borrower",()->borrowerDialog(true))); top.add(button("Delete", this::deleteBorrower));
        return panel(borrowers,top);
    }
    private JPanel categoryPanel() {
        JPanel top=new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Category name")); top.add(categorySearch); top.add(button("Search",this::refreshCategories)); top.add(button("Add category",()->categoryDialog(false))); top.add(button("Edit category",()->categoryDialog(true))); top.add(button("Delete", this::deleteCategory));
        return panel(categories,top);
    }
    private static void setData(JTable table, Data data) {
        DefaultTableModel model=new DefaultTableModel(data.columns().toArray(),0) { @Override public boolean isCellEditable(int row,int col) { return false; } };
        for(Object[] row:data.rows()) model.addRow(row); table.setModel(model);
    }
    private void refreshAll() throws SQLException { refreshEquipment(); refreshLoans(); refreshMaintenance(); refreshBorrowers(); refreshCategories(); }
    private void refreshEquipment() throws SQLException {
        String filter=(String)equipmentFilter.getSelectedItem(); String condition=switch(filter) {
            case "Available" -> " AND e.ServiceStatus='Active' AND l.LoanID IS NULL AND m.MaintenanceID IS NULL";
            case "On loan" -> " AND l.LoanID IS NOT NULL"; case "Under repair" -> " AND e.ServiceStatus='Under Repair'"; case "Retired" -> " AND e.ServiceStatus='Retired'"; default -> "";
        };
        String term="%"+equipmentSearch.getText().trim()+"%";
        setData(equipment,service.query("SELECT e.EquipmentID AS 'ID', e.CategoryID AS 'Category ID', c.CategoryName AS 'Category', e.AssetTag AS 'Asset tag', e.ItemName AS 'Name', e.ServiceStatus AS 'Equipment status', CASE WHEN l.LoanID IS NOT NULL THEN 'On loan' WHEN e.ServiceStatus='Active' AND m.MaintenanceID IS NULL THEN 'Available' ELSE 'Unavailable' END AS 'Availability' FROM Equipments e JOIN Categories c ON c.CategoryID=e.CategoryID LEFT JOIN Loans l ON l.EquipmentID=e.EquipmentID AND l.ReturnDate IS NULL LEFT JOIN MaintenanceRecords m ON m.EquipmentID=e.EquipmentID AND m.EndDate IS NULL WHERE (e.ItemName LIKE ? OR e.AssetTag LIKE ? OR c.CategoryName LIKE ?)"+condition+" ORDER BY e.EquipmentID",term,term,term));
    }
    private void refreshCategories() throws SQLException { setData(categories,service.query("SELECT CategoryID AS 'ID', CategoryName AS 'Category name' FROM Categories WHERE CategoryName LIKE ? ORDER BY CategoryName","%"+categorySearch.getText().trim()+"%")); }
    private void refreshBorrowers() throws SQLException { String term="%"+borrowerSearch.getText().trim()+"%"; setData(borrowers,service.query("SELECT BorrowerID AS 'ID', Name AS 'Name', CampusEmail AS 'Email', BorrowerType AS 'Type' FROM Borrowers WHERE Name LIKE ? OR CampusEmail LIKE ? ORDER BY Name",term,term)); }
    private void refreshLoans() throws SQLException {
        StringBuilder sql=new StringBuilder("SELECT l.LoanID AS 'ID', b.Name AS 'Borrower', b.CampusEmail AS 'Email', e.AssetTag AS 'Asset tag', e.ItemName AS 'Equipment', l.CheckoutDate AS 'Checkout date', l.DueDate AS 'Due date', l.ReturnDate AS 'Return date', CASE WHEN l.ReturnDate IS NOT NULL THEN 'Returned' WHEN l.DueDate < CURRENT_DATE THEN 'Overdue' ELSE 'On loan' END AS 'Status' FROM Loans l JOIN Borrowers b ON b.BorrowerID=l.BorrowerID JOIN Equipments e ON e.EquipmentID=l.EquipmentID WHERE (b.Name LIKE ? OR b.CampusEmail LIKE ? OR e.ItemName LIKE ? OR e.AssetTag LIKE ?)");
        String term="%"+loanSearch.getText().trim()+"%"; List<Object> args=new ArrayList<>(List.of(term,term,term,term));
        switch((String)loanFilter.getSelectedItem()) { case "On loan" -> sql.append(" AND l.ReturnDate IS NULL"); case "Overdue" -> sql.append(" AND l.ReturnDate IS NULL AND l.DueDate<CURRENT_DATE"); case "Returned" -> sql.append(" AND l.ReturnDate IS NOT NULL"); }
        LocalDate from=optionalDate(loanFrom.getText()), to=optionalDate(loanTo.getText());
        if(from!=null && to!=null && to.isBefore(from)) throw new IllegalArgumentException("End date cannot be earlier than start date");
        if(from!=null) { sql.append(" AND l.CheckoutDate>=?"); args.add(from); }
        if(to!=null) { sql.append(" AND l.CheckoutDate<=?"); args.add(to); }
        sql.append(" ORDER BY l.LoanID DESC"); setData(loans,service.query(sql.toString(),args.toArray()));
    }
    private void refreshMaintenance() throws SQLException { setData(maintenance,service.query("SELECT m.MaintenanceID AS 'ID', e.AssetTag AS 'Asset tag', e.ItemName AS 'Equipment', m.IssueDescription AS 'Issue', m.StartDate AS 'Start date', m.EndDate AS 'Completion date', CASE WHEN m.EndDate IS NULL THEN 'Under repair' ELSE 'Completed' END AS 'Status' FROM MaintenanceRecords m JOIN Equipments e ON e.EquipmentID=m.EquipmentID ORDER BY m.MaintenanceID DESC")); }
    private static int rowId(JTable table) { int row=table.getSelectedRow(); if(row<0) throw new IllegalArgumentException("Select a record first"); return ((Number)table.getValueAt(row,0)).intValue(); }
    private static Object cell(JTable table,int column) { return table.getValueAt(table.getSelectedRow(),column); }
    private static LocalDate optionalDate(String text) { if(text==null || text.isBlank()) return null; try { return LocalDate.parse(text.trim()); } catch(DateTimeParseException e) { throw new IllegalArgumentException("Date format must be YYYY-MM-DD"); } }
    private static LocalDate date(String text) { LocalDate d=optionalDate(text); if(d==null) throw new IllegalArgumentException("Enter a date in YYYY-MM-DD format"); return d; }
    private static JComboBox<Choice> combo(List<Choice> choices) { return new JComboBox<>(choices.toArray(Choice[]::new)); }
    private static int selected(JComboBox<Choice> combo) { Choice c=(Choice)combo.getSelectedItem(); if(c==null) throw new IllegalArgumentException("No options are available; add the required data first"); return c.id(); }
    private static void select(JComboBox<Choice> combo,int id) { for(int i=0;i<combo.getItemCount();i++) if(combo.getItemAt(i).id()==id) { combo.setSelectedIndex(i); return; } }
    private static boolean form(String title, Object... fields) {
        JPanel p=new JPanel(new GridLayout(0,2,8,8)); for(int i=0;i<fields.length;i+=2) { p.add(new JLabel((String)fields[i])); p.add((Component)fields[i+1]); }
        return JOptionPane.showConfirmDialog(null,p,title,JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION;
    }
    private void categoryDialog(boolean edit) throws Exception {
        Integer id=edit?rowId(categories):null; JTextField name=new JTextField(edit?String.valueOf(cell(categories,1)):"");
        if(form(edit?"Edit category":"Add category","Category name",name)) { service.saveCategory(id,name.getText()); refreshAll(); }
    }
    private void borrowerDialog(boolean edit) throws Exception {
        Integer id=edit?rowId(borrowers):null; JTextField name=new JTextField(edit?String.valueOf(cell(borrowers,1)):""); JTextField email=new JTextField(edit?String.valueOf(cell(borrowers,2)):"");
        JComboBox<String> type=new JComboBox<>(new String[]{"Student","Faculty","Staff"}); if(edit) type.setSelectedItem(cell(borrowers,3));
        if(form(edit?"Edit borrower":"Add borrower","Name",name,"Email",email,"Type",type)) { service.saveBorrower(id,name.getText(),email.getText(),(String)type.getSelectedItem()); refreshAll(); }
    }
    private void equipmentDialog(boolean edit) throws Exception {
        Integer id=edit?rowId(equipment):null; JComboBox<Choice> category=combo(service.choices("SELECT CategoryID,CategoryName FROM Categories ORDER BY CategoryName"));
        JTextField tag=new JTextField(edit?String.valueOf(cell(equipment,3)):""); JTextField name=new JTextField(edit?String.valueOf(cell(equipment,4)):"");
        JComboBox<String> status=new JComboBox<>(new String[]{"Active","Under Repair","Retired"});
        if(edit) { select(category,((Number)cell(equipment,1)).intValue()); status.setSelectedItem(cell(equipment,5)); }
        if(form(edit?"Edit equipment":"Add equipment","Category",category,"Asset tag",tag,"Equipment name",name,"Equipment status",status)) { service.saveEquipment(id,selected(category),tag.getText(),name.getText(),(String)status.getSelectedItem()); refreshAll(); }
    }
    private void checkoutDialog() throws Exception {
        JComboBox<Choice> borrower=combo(service.choices("SELECT BorrowerID,CONCAT(Name,' (',CampusEmail,')') FROM Borrowers ORDER BY Name"));
        JComboBox<Choice> item=combo(service.choices("SELECT e.EquipmentID,CONCAT(e.AssetTag,' — ',e.ItemName) FROM Equipments e WHERE e.ServiceStatus='Active' AND NOT EXISTS (SELECT 1 FROM Loans l WHERE l.EquipmentID=e.EquipmentID AND l.ReturnDate IS NULL) AND NOT EXISTS (SELECT 1 FROM MaintenanceRecords m WHERE m.EquipmentID=e.EquipmentID AND m.EndDate IS NULL) ORDER BY e.ItemName"));
        JTextField start=new JTextField(LocalDate.now().toString()), due=new JTextField(LocalDate.now().plusDays(7).toString());
        if(form("Check out equipment","Borrower",borrower,"Equipment",item,"Checkout date",start,"Due date",due)) { service.checkout(selected(borrower),selected(item),date(start.getText()),date(due.getText())); refreshAll(); }
    }
    private void returnDialog() throws Exception {
        int id=rowId(loans); JTextField end=new JTextField(LocalDate.now().toString());
        if(form("Return loan #"+id,"Return date",end)) { service.returnLoan(id,date(end.getText())); refreshAll(); }
    }
    private void maintenanceDialog() throws Exception {
        JComboBox<Choice> item=combo(service.choices("SELECT e.EquipmentID,CONCAT(e.AssetTag,' — ',e.ItemName) FROM Equipments e WHERE e.ServiceStatus='Active' AND NOT EXISTS (SELECT 1 FROM Loans l WHERE l.EquipmentID=e.EquipmentID AND l.ReturnDate IS NULL) AND NOT EXISTS (SELECT 1 FROM MaintenanceRecords m WHERE m.EquipmentID=e.EquipmentID AND m.EndDate IS NULL) ORDER BY e.ItemName"));
        JTextField issue=new JTextField(), start=new JTextField(LocalDate.now().toString());
        if(form("Start maintenance","Equipment",item,"Issue description",issue,"Start date",start)) { service.startMaintenance(selected(item),issue.getText(),date(start.getText())); refreshAll(); }
    }
    private void finishDialog() throws Exception {
        int id=rowId(maintenance); JTextField end=new JTextField(LocalDate.now().toString());
        if(form("Complete maintenance #"+id,"Completion date",end)) { service.finishMaintenance(id,date(end.getText())); refreshAll(); }
    }
    private static boolean confirmDelete(String what) {
        return JOptionPane.showConfirmDialog(null,"Delete "+what+"? This cannot be undone.","Confirm delete",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)==JOptionPane.YES_OPTION;
    }
    private void showDeleteResult(String message) { // helper
        if (message.isEmpty()) {
            try { refreshAll(); }
            catch (SQLException se) { JOptionPane.showMessageDialog(null,se.getMessage(),"Operation failed",JOptionPane.ERROR_MESSAGE); }
        } else {
            JOptionPane.showMessageDialog(null,message,"Operation failed",JOptionPane.ERROR_MESSAGE);
        }
    }
    private void deleteCategory() {
        int id=rowId(categories);
        if(confirmDelete("category \""+cell(categories,1)+"\"")) { showDeleteResult(service.deleteCategoryById(id)); }
    }
    private void deleteBorrower() {
        int id=rowId(borrowers);
        if(confirmDelete("borrower \""+cell(borrowers,1)+"\"")) { showDeleteResult(service.deleteBorrowerById(id)); }
    }
    private void deleteEquipment() {
        int id=rowId(equipment);
        if(confirmDelete("equipment \""+cell(equipment,3)+"\"")) { showDeleteResult(service.deleteEquipmentById(id)); }
    }
    public static void main(String[] args) {
        String url=System.getenv().getOrDefault("DB_URL","jdbc:mysql://localhost:3306/campus_equipment");
        String user=System.getenv("DB_USER"), password=System.getenv("DB_PASSWORD");
        if(user==null || user.isBlank() || password==null) { System.err.println("Set DB_USER and DB_PASSWORD"); System.exit(1); }
        EquipmentService s=new EquipmentService(url,user,password);
        try(var connection=s.connect()) { } catch(SQLException e) { System.err.println("Database connection failed: "+e.getMessage()); System.exit(1); }
        SwingUtilities.invokeLater(()->new MainApp(s).setVisible(true));
    }
}
