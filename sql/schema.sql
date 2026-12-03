CREATE DATABASE IF NOT EXISTS campus_equipment;
USE campus_equipment;

-- Borrowers
CREATE TABLE IF NOT EXISTS Borrowers (
    BorrowerID INT AUTO_INCREMENT PRIMARY KEY,
    Name VARCHAR(100) NOT NULL,
    CampusEmail VARCHAR(100) NOT NULL UNIQUE,
    BorrowerType ENUM('Student', 'Faculty', 'Staff') NOT NULL
);

-- Categories
CREATE TABLE IF NOT EXISTS Categories (
    CategoryID INT AUTO_INCREMENT PRIMARY KEY,
    CategoryName VARCHAR(100) NOT NULL UNIQUE
);

-- Equipments
CREATE TABLE IF NOT EXISTS Equipments (
    EquipmentID INT AUTO_INCREMENT PRIMARY KEY,
    CategoryID INT NOT NULL,
    AssetTag VARCHAR(50) NOT NULL UNIQUE,
    ItemName VARCHAR(100) NOT NULL,
    ServiceStatus ENUM('Active', 'Under Repair', 'Retired') NOT NULL DEFAULT 'Active',
    CONSTRAINT fk_equipments_category
        FOREIGN KEY (CategoryID) REFERENCES Categories(CategoryID)
        ON DELETE RESTRICT ON UPDATE CASCADE
);

-- Loans
CREATE TABLE IF NOT EXISTS Loans (
    LoanID INT AUTO_INCREMENT PRIMARY KEY,
    BorrowerID INT NOT NULL,
    EquipmentID INT NOT NULL,
    CheckoutDate DATE NOT NULL,
    DueDate DATE NOT NULL,
    ReturnDate DATE,
    ActiveEquipmentID INT GENERATED ALWAYS AS (CASE WHEN ReturnDate IS NULL THEN EquipmentID ELSE NULL END) STORED,
    CONSTRAINT uq_active_loan_equipment UNIQUE (ActiveEquipmentID),
    CONSTRAINT chk_loan_dates CHECK (DueDate >= CheckoutDate AND (ReturnDate IS NULL OR ReturnDate >= CheckoutDate)),
    CONSTRAINT fk_loans_borrower
        FOREIGN KEY (BorrowerID) REFERENCES Borrowers(BorrowerID)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_loans_equipment
        FOREIGN KEY (EquipmentID) REFERENCES Equipments(EquipmentID)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);
-- Maintenance Records
CREATE TABLE IF NOT EXISTS MaintenanceRecords (
    MaintenanceID INT AUTO_INCREMENT PRIMARY KEY,
    EquipmentID INT NOT NULL,
    IssueDescription TEXT NOT NULL,
    StartDate DATE NOT NULL,
    EndDate DATE NULL DEFAULT NULL,
    ActiveEquipmentID INT GENERATED ALWAYS AS (CASE WHEN EndDate IS NULL THEN EquipmentID ELSE NULL END) STORED,
    CONSTRAINT uq_active_maintenance_equipment UNIQUE (ActiveEquipmentID),
    CONSTRAINT chk_maint_dates CHECK (EndDate IS NULL OR EndDate >= StartDate),
    CONSTRAINT fk_maint_equipment
        FOREIGN KEY (EquipmentID) REFERENCES Equipments(EquipmentID)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);
