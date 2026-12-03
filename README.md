# Campus Equipment Manager

A local Java Swing application for tracking campus equipment, borrowers, loans, and maintenance using MySQL.

## Features

- Search equipment by name, asset tag, or category, and filter by availability or service status.
- Add and edit equipment, categories, and borrowers; search categories and borrowers.
- Check out available equipment, return it, and search loan history by person, equipment, status, and checkout date.
- Show overdue loans using the database server's current date.
- Start and complete maintenance, updating the equipment's status in the same transaction.
- Validate required fields, email format, and dates. The service locks each equipment row during checkout, return, and maintenance; database constraints also prevent duplicate active loans and duplicate active maintenance records.

This is a local application. It does not include user login, role-based access control, email reminders, or an automatic backup system. Do not expose the database to an untrusted network.

## Requirements

- JDK 21 and a graphical desktop environment.
- MySQL Community Server 8.4.
- The MySQL Connector/J JAR already included in `lib/`.
- The commands below use macOS or Linux shell syntax. `run.sh` and `test.sh` use a colon-separated Java classpath.

## Set up a new database

1. Start MySQL and sign in as an administrator. Create the database and tables with:

   ```sh
   mysql -u root -p < sql/schema.sql
   ```

2. Optionally load sample data into a **new, empty** database:

   ```sh
   mysql -u root -p < sql/seed.sql
   ```

   The seed script assumes the default generated IDs start at 1 and is not safe to run repeatedly or against an existing populated database.

3. Create a dedicated local application user and give it only the required permissions. Replace the example password with a strong password of your own:

   ```sql
   CREATE USER 'campus_app'@'localhost' IDENTIFIED BY 'replace-with-a-strong-password';
   GRANT SELECT, INSERT, UPDATE, DELETE ON campus_equipment.* TO 'campus_app'@'localhost';
   ```

   If the account already exists, configure it separately rather than recreating it. MySQL host matching depends on your server configuration; grant access for the host the server identifies for your local connection.

4. Set the connection values in your terminal and start the app:

   ```sh
   export DB_URL='jdbc:mysql://127.0.0.1:3306/campus_equipment'
   export DB_USER='campus_app'
   read -rs DB_PASSWORD
   export DB_PASSWORD
   ./run.sh
   ```

   Enter the password when prompted by `read`. Do not commit passwords or put them in the source code. If `DB_URL` is unset, the application defaults to `jdbc:mysql://localhost:3306/campus_equipment`.

## Upgrade an existing database from the original repository

Back up the database first. Do not run `schema.sql` or `seed.sql` again on existing data. Ensure the original `MaintenanceRecords` table exists; the original schema had a `DEFUALT` typo that prevented that table from being created.

Before applying the migration, both queries below must return no rows. Resolve any duplicates first:

```sql
SELECT EquipmentID, COUNT(*) FROM Loans WHERE ReturnDate IS NULL GROUP BY EquipmentID HAVING COUNT(*) > 1;
SELECT EquipmentID, COUNT(*) FROM MaintenanceRecords WHERE EndDate IS NULL GROUP BY EquipmentID HAVING COUNT(*) > 1;
```

Then apply `sql/migrations/001_unique_active_records.sql` **once** to the existing `campus_equipment` database. MySQL DDL commits independently: if a statement fails, inspect the database before retrying instead of blindly rerunning the entire migration. The migration changes the two equipment foreign keys from `ON UPDATE CASCADE` to `ON UPDATE RESTRICT`; equipment IDs are not edited by the application.

## Using the app

- **Equipment:** Search or filter the inventory. Select a row to edit it. Maintenance status is managed through the Maintenance tab.
- **Loans and returns:** Select Check out to create a loan, or select a loan row and choose Return. Filter history by status, search text, or checkout date range. Dates use `YYYY-MM-DD`; an item is overdue after its due date while it remains unreturned.
- **Maintenance:** Select Start maintenance for an available active item. Select an open record and choose Complete maintenance to return the item to active status.
- **Borrower / Category:** Search, add, or edit records. A unique asset tag, category name, and campus email are required.

Use Refresh or Search to reload a tab after changes made by another running instance. Closing the application does not stop MySQL.

## Testing

Use a dedicated test database with this schema, and set `DB_URL`, `DB_USER`, and `DB_PASSWORD` for it. Run:

```sh
./test.sh
```

The integration test creates uniquely named test records and removes them afterward. It checks CRUD, validation, concurrent checkout, database constraints, returns, maintenance, and retired items. If a run is interrupted, inspect and remove records prefixed with `test_` from the test database. Tests must not run against a production database.
