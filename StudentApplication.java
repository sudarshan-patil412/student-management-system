package com.college.sms;

import java.sql.Date;
import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class StudentApplication {

    private final JdbcTemplate db;

    public StudentApplication(JdbcTemplate db) {
        this.db = db;
    }

    public static void main(String[] args) {
        String password = System.getenv("MYSQL_PASSWORD");

        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                "MYSQL_PASSWORD is not set. Set it in the terminal before running."
            );
        }

        System.setProperty(
            "spring.datasource.url",
            "jdbc:mysql://localhost:3306/student_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
        );
        System.setProperty("spring.datasource.username", "root");
        System.setProperty("spring.datasource.password", password);

        SpringApplication.run(StudentApplication.class, args);
    }

    // Create database tables automatically
    @Bean
    CommandLineRunner createTables() {
        return args -> {
            db.execute("""
                CREATE TABLE IF NOT EXISTS students (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    roll_no VARCHAR(50) NOT NULL UNIQUE,
                    name VARCHAR(100) NOT NULL,
                    email VARCHAR(150),
                    course VARCHAR(100),
                    study_year VARCHAR(30),
                    marks INT DEFAULT 0
                )
            """);

            db.execute("""
                CREATE TABLE IF NOT EXISTS attendance (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    student_id INT NOT NULL,
                    attendance_date DATE NOT NULL,
                    status VARCHAR(20) NOT NULL,
                    UNIQUE KEY unique_attendance
                    (student_id, attendance_date),
                    FOREIGN KEY (student_id)
                    REFERENCES students(id) ON DELETE CASCADE
                )
            """);

            System.out.println("Database tables are ready!");
        };
    }

    // Dashboard page
    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public String home() {
        return PAGE;
    }

    // Get all students
    @GetMapping("/api/students")
    public List<Map<String, Object>> getStudents() {
        return db.queryForList(
            "SELECT * FROM students ORDER BY id DESC"
        );
    }

    // Add student
    @PostMapping("/api/students")
    public ResponseEntity<?> addStudent(
            @RequestBody Map<String, Object> data) {

        try {
            String roll = required(data, "rollNo");
            String name = required(data, "name");

            db.update("""
                INSERT INTO students
                (roll_no, name, email, course, study_year, marks)
                VALUES (?, ?, ?, ?, ?, ?)
            """,
                roll,
                name,
                value(data, "email"),
                value(data, "course"),
                value(data, "year"),
                number(data.get("marks"))
            );

            return ResponseEntity.ok(
                Map.of("message", "Student added successfully!")
            );

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(
                Map.of("error", e.getMessage())
            );
        }
    }

    // Update student
    @PutMapping("/api/students/{id}")
    public ResponseEntity<?> updateStudent(
            @PathVariable int id,
            @RequestBody Map<String, Object> data) {

        try {
            db.update("""
                UPDATE students SET
                roll_no=?, name=?, email=?,
                course=?, study_year=?, marks=?
                WHERE id=?
            """,
                required(data, "rollNo"),
                required(data, "name"),
                value(data, "email"),
                value(data, "course"),
                value(data, "year"),
                number(data.get("marks")),
                id
            );

            return ResponseEntity.ok(
                Map.of("message", "Student updated successfully!")
            );

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(
                Map.of("error", e.getMessage())
            );
        }
    }

    // Delete student
    @DeleteMapping("/api/students/{id}")
    public ResponseEntity<?> deleteStudent(@PathVariable int id) {
        db.update("DELETE FROM students WHERE id=?", id);

        return ResponseEntity.ok(
            Map.of("message", "Student deleted successfully!")
        );
    }

    // Get date-wise attendance
    @GetMapping("/api/attendance")
    public List<Map<String, Object>> getAttendance(
            @RequestParam String date) {

        Date attendanceDate = Date.valueOf(date);

        return db.queryForList("""
            SELECT s.id, s.roll_no, s.name,
                   a.status
            FROM students s
            LEFT JOIN attendance a
            ON s.id = a.student_id
            AND a.attendance_date = ?
            ORDER BY s.id
        """, attendanceDate);
    }

    // Save attendance
    @PostMapping("/api/attendance")
    public ResponseEntity<?> saveAttendance(
            @RequestParam String date,
            @RequestBody List<Map<String, Object>> records) {

        try {
            Date attendanceDate = Date.valueOf(date);

            for (Map<String, Object> record : records) {
                int studentId = number(record.get("studentId"));
                String status = value(record, "status");

                if (!status.equals("Present")
                        && !status.equals("Absent")) {
                    throw new IllegalArgumentException(
                        "Invalid attendance status"
                    );
                }

                db.update("""
                    INSERT INTO attendance
                    (student_id, attendance_date, status)
                    VALUES (?, ?, ?)
                    ON DUPLICATE KEY UPDATE status=VALUES(status)
                """, studentId, attendanceDate, status);
            }

            return ResponseEntity.ok(
                Map.of("message", "Attendance saved successfully!")
            );

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(
                Map.of("error", e.getMessage())
            );
        }
    }

    private String value(Map<String, Object> data, String key) {
        Object v = data.get(key);
        return v == null ? "" : v.toString().trim();
    }

    private String required(Map<String, Object> data, String key) {
        String v = value(data, key);
        if (v.isBlank()) {
            throw new IllegalArgumentException(key + " is required");
        }
        return v;
    }

    private int number(Object value) {
        if (value == null || value.toString().isBlank()) {
            return 0;
        }
        return Integer.parseInt(value.toString());
    }

    // Complete HTML + CSS + JavaScript
    private static final String PAGE = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Student Management System</title>

<style>
* {
    box-sizing: border-box;
    margin: 0;
    padding: 0;
    font-family: Arial, sans-serif;
}

body {
    background: #f1f5f9;
    color: #1e293b;
}

header {
    background: #172554;
    color: white;
    padding: 22px;
    text-align: center;
}

.container {
    max-width: 1150px;
    margin: 25px auto;
    padding: 15px;
}

.cards {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
    gap: 15px;
    margin-bottom: 25px;
}

.card {
    background: white;
    padding: 22px;
    border-radius: 12px;
    box-shadow: 0 3px 12px #0001;
}

.card h2 {
    color: #2563eb;
    margin-top: 12px;
}

.panel {
    background: white;
    padding: 22px;
    border-radius: 12px;
    margin-bottom: 22px;
    box-shadow: 0 3px 12px #0001;
}

h2 {
    margin-bottom: 18px;
}

input, select {
    padding: 12px;
    border: 1px solid #cbd5e1;
    border-radius: 7px;
    width: 100%;
    margin-bottom: 12px;
}

.form-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
    gap: 12px;
}

button {
    padding: 11px 16px;
    border: none;
    border-radius: 7px;
    background: #2563eb;
    color: white;
    cursor: pointer;
    margin: 4px;
}

button:hover {
    opacity: .85;
}

.delete {
    background: #dc2626;
}

.edit {
    background: #0891b2;
}

.green {
    background: #15803d;
}

table {
    width: 100%;
    border-collapse: collapse;
    min-width: 700px;
}

th, td {
    padding: 13px;
    border-bottom: 1px solid #e2e8f0;
    text-align: left;
}

th {
    background: #eff6ff;
}

.table-wrap {
    overflow-x: auto;
}

.message {
    margin: 12px 0;
    color: #15803d;
}

@media(max-width:600px) {
    .container {
        padding: 8px;
    }
}
</style>
</head>

<body>

<header>
    <h1>Student Management System</h1>
    <p>College Student Dashboard</p>
</header>

<div class="container">

    <div class="cards">
        <div class="card">
            Total Students
            <h2 id="total">0</h2>
        </div>

        <div class="card">
            Average Marks
            <h2 id="average">0</h2>
        </div>

        <div class="card">
            Passed Students
            <h2 id="passed">0</h2>
        </div>
    </div>

    <div class="panel">
        <h2 id="formTitle">Add New Student</h2>

        <input type="hidden" id="studentId">

        <div class="form-grid">
            <input id="rollNo" placeholder="Roll Number">
            <input id="name" placeholder="Student Name">
            <input id="email" type="email" placeholder="Email">
            <input id="course" placeholder="Course">
            <select id="year">
                <option value="">Select Year</option>
                <option>First Year</option>
                <option>Second Year</option>
                <option>Third Year</option>
                <option>Fourth Year</option>
            </select>
            <input id="marks" type="number" min="0" max="100"
                   placeholder="Marks (0-100)">
        </div>

        <button onclick="saveStudent()">Save Student</button>
        <button class="delete" onclick="resetForm()">Clear</button>

        <p class="message" id="message"></p>
    </div>

    <div class="panel">
        <h2>Student Records</h2>

        <input id="search" placeholder="Search student..."
               oninput="renderStudents()">

        <button class="green" onclick="exportCSV()">Export CSV</button>

        <div class="table-wrap">
            <table>
                <thead>
                    <tr>
                        <th>Roll No</th>
                        <th>Name</th>
                        <th>Email</th>
                        <th>Course</th>
                        <th>Year</th>
                        <th>Marks</th>
                        <th>Grade</th>
                        <th>Actions</th>
                    </tr>
                </thead>
                <tbody id="studentTable"></tbody>
            </table>
        </div>
    </div>

    <div class="panel">
        <h2>Student Attendance</h2>

        <input type="date" id="attendanceDate">

        <button onclick="loadAttendance()">Load Attendance</button>

        <div class="table-wrap">
            <table>
                <thead>
                    <tr>
                        <th>Roll No</th>
                        <th>Student Name</th>
                        <th>Attendance</th>
                    </tr>
                </thead>
                <tbody id="attendanceTable"></tbody>
            </table>
        </div>

        <button class="green" onclick="saveAttendance()">
            Save Attendance
        </button>
    </div>

</div>

<script>
let students = [];
let attendanceRecords = [];

const $ = id => document.getElementById(id);

async function api(url, options = {}) {
    const response = await fetch(url, {
        ...options,
        headers: {
            "Content-Type": "application/json",
            ...(options.headers || {})
        }
    });

    const data = await response.json();

    if (!response.ok) {
        throw new Error(data.error || "Something went wrong");
    }

    return data;
}

function grade(marks) {
    if (marks >= 90) return "A+";
    if (marks >= 80) return "A";
    if (marks >= 70) return "B";
    if (marks >= 60) return "C";
    if (marks >= 40) return "D";
    return "Fail";
}

async function loadStudents() {
    try {
        students = await api("/api/students");
        renderStudents();
        updateDashboard();
    } catch (error) {
        alert(error.message);
    }
}

function updateDashboard() {
    $("total").textContent = students.length;

    const average = students.length
        ? students.reduce((sum, s) => sum + Number(s.marks || 0), 0)
          / students.length
        : 0;

    $("average").textContent = average.toFixed(1);

    $("passed").textContent =
        students.filter(s => Number(s.marks) >= 40).length;
}

function renderStudents() {
    const search = $("search").value.toLowerCase();

    const filtered = students.filter(s =>
        String(s.name).toLowerCase().includes(search) ||
        String(s.roll_no).toLowerCase().includes(search) ||
        String(s.course).toLowerCase().includes(search)
    );

    $("studentTable").innerHTML = filtered.map(s => `
        <tr>
            <td>${escapeHTML(s.roll_no)}</td>
            <td>${escapeHTML(s.name)}</td>
            <td>${escapeHTML(s.email)}</td>
            <td>${escapeHTML(s.course)}</td>
            <td>${escapeHTML(s.study_year)}</td>
            <td>${s.marks}</td>
            <td>${grade(Number(s.marks))}</td>
            <td>
                <button class="edit" onclick="editStudent(${s.id})">
                    Edit
                </button>
                <button class="delete" onclick="deleteStudent(${s.id})">
                    Delete
                </button>
            </td>
        </tr>
    `).join("");
}

function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, char => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    })[char]);
}

async function saveStudent() {
    const id = $("studentId").value;

    const marks = Number($("marks").value || 0);

    if (!$("rollNo").value.trim() || !$("name").value.trim()) {
        alert("Roll Number and Name are required!");
        return;
    }

    if (!Number.isInteger(marks) || marks < 0 || marks > 100) {
        alert("Marks must be between 0 and 100!");
        return;
    }

    const student = {
        rollNo: $("rollNo").value.trim(),
        name: $("name").value.trim(),
        email: $("email").value.trim(),
        course: $("course").value.trim(),
        year: $("year").value,
        marks: marks
    };

    try {
        if (id) {
            await api("/api/students/" + id, {
                method: "PUT",
                body: JSON.stringify(student)
            });
        } else {
            await api("/api/students", {
                method: "POST",
                body: JSON.stringify(student)
            });
        }

        $("message").textContent = "Student saved successfully!";
        resetForm();
        await loadStudents();

    } catch (error) {
        alert(error.message);
    }
}

function editStudent(id) {
    const s = students.find(x => x.id === id);
    if (!s) return;

    $("studentId").value = s.id;
    $("rollNo").value = s.roll_no;
    $("name").value = s.name;
    $("email").value = s.email || "";
    $("course").value = s.course || "";
    $("year").value = s.study_year || "";
    $("marks").value = s.marks || 0;

    $("formTitle").textContent = "Edit Student";
    window.scrollTo({top: 0, behavior: "smooth"});
}

async function deleteStudent(id) {
    if (!confirm("Are you sure you want to delete this student?")) {
        return;
    }

    try {
        await api("/api/students/" + id, {method: "DELETE"});
        await loadStudents();
    } catch (error) {
        alert(error.message);
    }
}

function resetForm() {
    $("studentId").value = "";
    $("rollNo").value = "";
    $("name").value = "";
    $("email").value = "";
    $("course").value = "";
    $("year").value = "";
    $("marks").value = "";
    $("formTitle").textContent = "Add New Student";
}

async function loadAttendance() {
    const date = $("attendanceDate").value;

    if (!date) {
        alert("Please select date");
        return;
    }

    try {
        attendanceRecords = await api(
            "/api/attendance?date=" + encodeURIComponent(date)
        );

        $("attendanceTable").innerHTML =
            attendanceRecords.map(s => `
                <tr>
                    <td>${escapeHTML(s.roll_no)}</td>
                    <td>${escapeHTML(s.name)}</td>
                    <td>
                        <select id="att-${s.id}">
                            <option value="Present"
                                ${s.status === "Present" ? "selected" : ""}>
                                Present
                            </option>
                            <option value="Absent"
                                ${s.status === "Absent" ? "selected" : ""}>
                                Absent
                            </option>
                        </select>
                    </td>
                </tr>
            `).join("");

    } catch (error) {
        alert(error.message);
    }
}

async function saveAttendance() {
    const date = $("attendanceDate").value;

    if (!date) {
        alert("Please select date");
        return;
    }

    const records = attendanceRecords.map(s => ({
        studentId: s.id,
        status: $("att-" + s.id).value
    }));

    try {
        await api(
            "/api/attendance?date=" + encodeURIComponent(date),
            {
                method: "POST",
                body: JSON.stringify(records)
            }
        );

        alert("Attendance saved successfully!");

    } catch (error) {
        alert(error.message);
    }
}

function exportCSV() {
    const header = [
        "Roll No", "Name", "Email", "Course", "Year", "Marks"
    ];

    const rows = students.map(s => [
        s.roll_no, s.name, s.email, s.course,
        s.study_year, s.marks
    ]);

    const csv = [header, ...rows].map(row =>
        row.map(value =>
            '"' + String(value ?? "").replace(/"/g, '""') + '"'
        ).join(",")
    ).join("\\n");

    const blob = new Blob([csv], {type: "text/csv"});
    const link = document.createElement("a");

    link.href = URL.createObjectURL(blob);
    link.download = "students.csv";
    link.click();

    URL.revokeObjectURL(link.href);
}

$("attendanceDate").value =
    new Date().toISOString().slice(0, 10);

loadStudents();
</script>

</body>
</html>
""";
}