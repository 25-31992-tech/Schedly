-- Automated Scheduling System for Educational Institutions
-- SQLite Schema Specification (Group 3 OOP - Revised)
-- Fully compliant with all updated leader specifications (v0.2)

PRAGMA foreign_keys = ON;

-- 1. Persons Table (Teachers and Staff - title is NOT NULL)
CREATE TABLE IF NOT EXISTS persons (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    full_name TEXT NOT NULL,
    title TEXT NOT NULL CHECK (title IN ('Mr.', 'Ms.', 'Mrs.', 'Dr.', 'Prof.'))
);

-- 2. Rooms Table
CREATE TABLE IF NOT EXISTS rooms (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT UNIQUE NOT NULL,
    capacity INTEGER NOT NULL CHECK (capacity > 0)
);

-- 3. Time Slots Table (Slots may overlap for different subject lengths)
CREATE TABLE IF NOT EXISTS time_slots (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    start_time TEXT NOT NULL, -- HH:MM (zero-padded 24-hr)
    end_time TEXT NOT NULL,   -- HH:MM (zero-padded 24-hr)
    CHECK (end_time > start_time),
    UNIQUE (start_time, end_time)
);

-- 4. Subjects Table (Includes units 1-6)
CREATE TABLE IF NOT EXISTS subjects (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT UNIQUE NOT NULL,
    name TEXT NOT NULL,
    units INTEGER NOT NULL CHECK (units BETWEEN 1 AND 6)
);

-- 5. Sections Table (Size calculated dynamically via COUNT to satisfy 3NF)
CREATE TABLE IF NOT EXISTS sections (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT UNIQUE NOT NULL
);

-- 6. Students Table
CREATE TABLE IF NOT EXISTS students (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    student_number TEXT UNIQUE NOT NULL,
    full_name TEXT NOT NULL,
    section_id INTEGER NOT NULL,
    FOREIGN KEY (section_id) REFERENCES sections(id)
);

-- 7. Users Table (Authentication and Role Assignments)
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    salt TEXT NOT NULL,
    role TEXT NOT NULL CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT')),
    person_id INTEGER UNIQUE,
    student_id INTEGER UNIQUE,
    FOREIGN KEY (person_id) REFERENCES persons(id),
    FOREIGN KEY (student_id) REFERENCES students(id),
    CHECK (
        (role = 'ADMIN' AND person_id IS NULL AND student_id IS NULL) OR
        (role = 'TEACHER' AND person_id IS NOT NULL AND student_id IS NULL) OR
        (role = 'STUDENT' AND student_id IS NOT NULL AND person_id IS NULL)
    )
);

-- 8. Class Schedules Table (Updated: class_type added, room_id nullable for ONLINE, SUN added to day)
CREATE TABLE IF NOT EXISTS class_schedules (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    subject_id INTEGER NOT NULL,
    section_id INTEGER NOT NULL,
    teacher_id INTEGER NOT NULL,
    room_id INTEGER, -- Nullable for ONLINE classes
    day TEXT NOT NULL CHECK (day IN ('MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN')),
    time_slot_id INTEGER NOT NULL,
    class_type TEXT NOT NULL DEFAULT 'LECTURE' CHECK (class_type IN ('LECTURE', 'ONLINE', 'LABORATORY')),
    FOREIGN KEY (subject_id) REFERENCES subjects(id),
    FOREIGN KEY (section_id) REFERENCES sections(id),
    FOREIGN KEY (teacher_id) REFERENCES persons(id),
    FOREIGN KEY (room_id) REFERENCES rooms(id),
    FOREIGN KEY (time_slot_id) REFERENCES time_slots(id),
    UNIQUE (day, time_slot_id, room_id),
    UNIQUE (day, time_slot_id, teacher_id),
    UNIQUE (day, time_slot_id, section_id)
);

-- 9. Exams Table (Supports All-or-Nothing TBA Status)
CREATE TABLE IF NOT EXISTS exams (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    subject_id INTEGER NOT NULL,
    section_id INTEGER NOT NULL,
    exam_date TEXT NOT NULL, -- YYYY-MM-DD
    proctor_id INTEGER,
    room_id INTEGER,
    time_slot_id INTEGER,
    FOREIGN KEY (subject_id) REFERENCES subjects(id),
    FOREIGN KEY (section_id) REFERENCES sections(id),
    FOREIGN KEY (proctor_id) REFERENCES persons(id),
    FOREIGN KEY (room_id) REFERENCES rooms(id),
    FOREIGN KEY (time_slot_id) REFERENCES time_slots(id),
    UNIQUE (subject_id, section_id, exam_date),
    UNIQUE (exam_date, time_slot_id, room_id),
    UNIQUE (exam_date, time_slot_id, proctor_id),
    UNIQUE (exam_date, time_slot_id, section_id),
    CHECK (
        (proctor_id IS NULL AND room_id IS NULL AND time_slot_id IS NULL) OR
        (proctor_id IS NOT NULL AND room_id IS NOT NULL AND time_slot_id IS NOT NULL)
    )
);
