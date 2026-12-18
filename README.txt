STUDENT MANAGEMENT SYSTEM - SETUP

Requirements:
- JDK 17 or later
- Maven 3.9+
- MySQL Server running

1. Open this folder in VS Code.
2. In MySQL Workbench, run database.sql (creates student_db).
3. Open VS Code Terminal in this folder.
4. PowerShell:
   $env:MYSQL_PASSWORD = "YOUR_ACTUAL_MYSQL_ROOT_PASSWORD"
   mvn spring-boot:run
   (Replace the example value locally. Do not share your password.)
5. Open http://localhost:8080

The Java app creates students and attendance tables automatically.
If the terminal says 'mvn is not recognized', install Apache Maven and reopen VS Code.
If MySQL service is stopped, start the MySQL80/MySQL service from Windows Services first.

Features in this version:
- Add, edit, delete, search students
- Dashboard total, average marks, passed count
- Grade calculation
- Date-wise attendance
- CSV export

No login/authentication is included.
