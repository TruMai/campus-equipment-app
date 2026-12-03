-- Apply once to databases created from the original schema, after checking for duplicates.
ALTER TABLE Loans DROP FOREIGN KEY fk_loans_equipment;
ALTER TABLE Loans
    ADD COLUMN ActiveEquipmentID INT GENERATED ALWAYS AS (CASE WHEN ReturnDate IS NULL THEN EquipmentID ELSE NULL END) STORED,
    ADD CONSTRAINT uq_active_loan_equipment UNIQUE (ActiveEquipmentID),
    ADD CONSTRAINT fk_loans_equipment FOREIGN KEY (EquipmentID) REFERENCES Equipments(EquipmentID) ON DELETE RESTRICT ON UPDATE RESTRICT;

ALTER TABLE MaintenanceRecords DROP FOREIGN KEY fk_maint_equipment;
ALTER TABLE MaintenanceRecords
    ADD COLUMN ActiveEquipmentID INT GENERATED ALWAYS AS (CASE WHEN EndDate IS NULL THEN EquipmentID ELSE NULL END) STORED,
    ADD CONSTRAINT uq_active_maintenance_equipment UNIQUE (ActiveEquipmentID),
    ADD CONSTRAINT fk_maint_equipment FOREIGN KEY (EquipmentID) REFERENCES Equipments(EquipmentID) ON DELETE RESTRICT ON UPDATE RESTRICT;
