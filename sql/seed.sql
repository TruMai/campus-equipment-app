USE campus_equipment;

-- 1. Borrowers
INSERT INTO Borrowers (Name, CampusEmail, BorrowerType) VALUES
    ('Alice River', 'alice.river@sjsu.edu', 'Student'),
    ('Jordan Lee', 'jordan.lee@sjsu.edu', 'Faculty'),
    ('Jacob Nguyen', 'jacob.nguyen@sjsu.edu', 'Staff'),
    ('Chris Patel', 'chris.patel@sjsu.edu', 'Student'),
    ('Casey Kim', 'casey.kim@sjsu.edu', 'Student'),
    ('Riley Santos', 'riley.santos@sjsu.edu', 'Faculty'),
    ('Jamie Chen', 'jamie.chen@sjsu.edu', 'Student'),
    ('Avery Brooks', 'avery.brooks@sjsu.edu', 'Staff'),
    ('Quinn Morales', 'quinn.morales@sjsu.edu', 'Student'),
    ('Dakota Missouri', 'dakota.missouri@sjsu.edu', 'Student'),
    ('John Paul', 'john.paul@sjsu.edu', 'Faculty'),
    ('Jean Paul', 'jean.paul@sjsu.edu', 'Student'),
    ('Bennett Bidoof', 'bennett.bidoof@sjsu.edu', 'Staff'),
    ('Chen Penn', 'chen.penn@sjsu.edu', 'Student'),
    ('Drew Peanut', 'drew.peanut@sjsu.edu', 'Student');

-- 2. Categories
INSERT INTO Categories (CategoryName) VALUES
    ('Laptops'),
    ('Cameras'),
    ('Projectors'),
    ('Audio Recorders'),
    ('Microphones'),
    ('Tripods & Stabilizers'),
    ('Tablets & Drawing Pads'),
    ('VR Headsets'),
    ('Networking Gear'),
    ('Lighting Kits'),
    ('Headphones'),
    ('Monitors'),
    ('External Storage'),
    ('Calculators'),
    ('Webcams');

-- 3. Equipments
INSERT INTO Equipments (CategoryID, AssetTag, ItemName, ServiceStatus) VALUES
    (1, 'LAP-1001', 'Dell Latitude 5440', 'Active'),
    (1, 'LAP-1002', 'MacBook Pro 14 M3', 'Active'),
    (2, 'CAM-2001', 'Canon EOS R50', 'Active'),
    (2, 'CAM-2002', 'Sony Alpha a6400', 'Active'),
    (3, 'PRJ-3001', 'Epson PowerLite 1781W', 'Under Repair'),
    (3, 'PRJ-3002', 'BenQ MH535FHD', 'Active'),
    (4, 'AUD-4001', 'Zoom H6 Handy Recorder', 'Active'),
    (5, 'MIC-5001', 'Shure SM7B Dynamic Mic', 'Active'),
    (6, 'TRP-6001', 'Manfrotto Befree Advanced Tripod', 'Active'),
    (7, 'TAB-7001', 'iPad Air 11-inch M2', 'Active'),
    (8, 'VRH-8001', 'Meta Quest 3 Headset', 'Under Repair'),
    (9, 'NET-9001', 'Netgear Nighthawk M6 Hotspot', 'Active'),
    (10, 'LGT-1010', 'Neewer 660 LED Panel Kit', 'Active'),
    (12, 'MON-1201', 'ASUS ZenScreen 15.6 Portable', 'Retired'),
    (15, 'WBC-1501', 'Logitech Brio 4K Pro Webcam', 'Active');

-- 4. Loans
INSERT INTO Loans (BorrowerID, EquipmentID, CheckoutDate, DueDate, ReturnDate) VALUES
    (1, 3, '2026-11-20', '2026-11-27', NULL),          -- Active & Overdue (CAM-2001)
    (2, 1, '2026-11-01', '2026-11-08', '2026-11-07'),  -- Returned
    (3, 2, '2026-11-03', '2026-11-10', '2026-11-10'),  -- Returned
    (4, 7, '2026-11-22', '2026-11-29', NULL),          -- Active & Overdue (AUD-4001)
    (5, 4, '2026-11-29', '2026-12-06', NULL),          -- Active, not yet due (CAM-2002)
    (6, 6, '2026-11-05', '2026-11-12', '2026-11-11'),  -- Returned
    (7, 8, '2026-11-08', '2026-11-15', '2026-11-14'),  -- Returned
    (8, 9, '2026-11-10', '2026-11-17', '2026-11-17'),  -- Returned
    (9, 10, '2026-11-30', '2026-12-07', NULL),         -- Active, not yet due (TAB-7001)
    (10, 12, '2026-12-01', '2026-12-08', NULL),        -- Active, not yet due (NET-9001)
    (11, 13, '2026-11-12', '2026-11-19', '2026-11-18'),-- Returned
    (12, 15, '2026-11-14', '2026-11-21', '2026-11-20'),-- Returned
    (13, 1, '2026-11-15', '2026-11-22', '2026-11-21'), -- Returned
    (14, 2, '2026-11-18', '2026-11-25', '2026-11-24'), -- Returned
    (15, 6, '2026-11-20', '2026-11-27', '2026-11-26'); -- Returned

-- 5. MaintenanceRecords
INSERT INTO MaintenanceRecords (EquipmentID, IssueDescription, StartDate, EndDate) VALUES
    (5, 'HDMI input port loose, image flickering', '2026-11-28', NULL),
    (11, 'Left controller tracking sensor unresponsive', '2026-11-29', NULL),
    (1, 'Replaced swollen battery', '2026-10-02', '2026-10-05'),
    (2, 'Cleaned cooling fan', '2026-10-06', '2026-10-08'),
    (3, 'Sensor dust cleaning', '2026-10-10', '2026-10-12'),
    (4, 'Replaced cracked rear LCD screen protector', '2026-10-14', '2026-10-17'),
    (6, 'Replaced projector lamp module', '2026-10-18', '2026-10-20'),
    (7, 'Repaired XLR input channel 2', '2026-10-21', '2026-10-24'),
    (8, 'Replaced worn foam windscreen', '2026-10-25', '2026-10-26'),
    (9, 'Lubricated ball head', '2026-10-27', '2026-10-28'),
    (10, 'Factory reset', '2026-10-29', '2026-10-30'),
    (12, 'Replaced SIM tray pin', '2026-11-01', '2026-11-02'),
    (13, 'Replaced faulty AC power adapter brick', '2026-11-03', '2026-11-04'),
    (14, 'USB-C display port shorted', '2026-11-05', '2026-11-09'),
    (15, 'Cleaned lens assembly', '2026-11-10', '2026-11-11');