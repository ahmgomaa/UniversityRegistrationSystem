CREATE TABLE IF NOT EXISTS departments (
    dept_code VARCHAR(10) PRIMARY KEY,
    dept_name VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    user_id VARCHAR(20) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(64) NOT NULL,
    phone VARCHAR(20),
    user_type ENUM('STUDENT','INSTRUCTOR','STAFF') NOT NULL
);

CREATE TABLE IF NOT EXISTS programs (
    program_id INT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    dept_code VARCHAR(10) NOT NULL,
    total_credits INT NOT NULL,
    min_cgpa DOUBLE NOT NULL,
    elective_credits INT NOT NULL,
    max_credits_per_semester INT NOT NULL,
    probation_max_credits INT NOT NULL,
    probation_cgpa DOUBLE NOT NULL,
    number_of_levels INT NOT NULL,
    CHECK (min_cgpa BETWEEN 0 AND 4),
    CHECK (probation_cgpa BETWEEN 0 AND 4),
    FOREIGN KEY (dept_code) REFERENCES departments(dept_code)
);

CREATE TABLE IF NOT EXISTS courses (
    course_code VARCHAR(10) PRIMARY KEY,
    course_name VARCHAR(100) NOT NULL,
    credit_hours INT NOT NULL CHECK (credit_hours > 0),
    dept_code VARCHAR(10) NOT NULL,
    FOREIGN KEY (dept_code) REFERENCES departments(dept_code)
);

CREATE TABLE IF NOT EXISTS course_prerequisites (
    course_code VARCHAR(10) NOT NULL,
    prerequisite_code VARCHAR(10) NOT NULL,
    PRIMARY KEY (course_code, prerequisite_code),
    FOREIGN KEY (course_code) REFERENCES courses(course_code),
    FOREIGN KEY (prerequisite_code) REFERENCES courses(course_code)
);

CREATE TABLE IF NOT EXISTS program_courses (
    program_id INT NOT NULL,
    course_code VARCHAR(10) NOT NULL,
    course_kind ENUM('REQUIRED','ELECTIVE') NOT NULL,
    PRIMARY KEY (program_id, course_code),
    FOREIGN KEY (program_id) REFERENCES programs(program_id),
    FOREIGN KEY (course_code) REFERENCES courses(course_code)
);

CREATE TABLE IF NOT EXISTS staff_members (
    user_id VARCHAR(20) PRIMARY KEY,
    dept_code VARCHAR(10) NOT NULL,
    roles VARCHAR(60) NOT NULL DEFAULT '',
    FOREIGN KEY (user_id) REFERENCES users(user_id),
    FOREIGN KEY (dept_code) REFERENCES departments(dept_code)
);

CREATE TABLE IF NOT EXISTS students (
    user_id VARCHAR(20) PRIMARY KEY,
    student_number VARCHAR(20) NOT NULL UNIQUE,
    admission_year INT NOT NULL,
    academic_status ENUM('ACTIVE','PROBATION','SUSPENDED','GRADUATED') NOT NULL,
    program_id INT NOT NULL,
    advisor_id VARCHAR(20) NULL,
    FOREIGN KEY (user_id) REFERENCES users(user_id),
    FOREIGN KEY (program_id) REFERENCES programs(program_id),
    FOREIGN KEY (advisor_id) REFERENCES staff_members(user_id)
);

CREATE TABLE IF NOT EXISTS semesters (
    semester_id VARCHAR(20) PRIMARY KEY,
    term ENUM('SPRING','SUMMER','FALL') NOT NULL,
    year INT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    withdrawal_deadline DATE NOT NULL,
    registration_start DATE NOT NULL,
    registration_end DATE NOT NULL,
    UNIQUE (term, year),
    CHECK (end_date > start_date)
);

CREATE TABLE IF NOT EXISTS course_sections (
    section_id VARCHAR(30) PRIMARY KEY,
    course_code VARCHAR(10) NOT NULL,
    instructor_id VARCHAR(20) NOT NULL,
    semester_id VARCHAR(20) NOT NULL,
    section_no VARCHAR(5) NOT NULL,
    capacity INT NOT NULL CHECK (capacity > 0),
    UNIQUE (course_code, semester_id, section_no),
    FOREIGN KEY (course_code) REFERENCES courses(course_code),
    FOREIGN KEY (instructor_id) REFERENCES staff_members(user_id),
    FOREIGN KEY (semester_id) REFERENCES semesters(semester_id)
);

CREATE TABLE IF NOT EXISTS meeting_times (
    meeting_id INT PRIMARY KEY AUTO_INCREMENT,
    section_id VARCHAR(30) NOT NULL,
    meeting_day ENUM('MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY') NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    room VARCHAR(20) NOT NULL,
    UNIQUE (section_id, meeting_day, start_time),
    CHECK (end_time > start_time),
    FOREIGN KEY (section_id) REFERENCES course_sections(section_id)
);

CREATE TABLE IF NOT EXISTS enrollments (
    enrollment_id INT PRIMARY KEY AUTO_INCREMENT,
    user_id VARCHAR(20) NOT NULL,
    section_id VARCHAR(30) NOT NULL,
    status ENUM('PENDING','ENROLLED','WITHDRAWN','COMPLETED','REJECTED') NOT NULL,
    score INT NULL CHECK (score BETWEEN 0 AND 100),
    enrolled_on DATE NOT NULL,
    withdrawn_on DATE NULL,
    UNIQUE (user_id, section_id),
    FOREIGN KEY (user_id) REFERENCES students(user_id),
    FOREIGN KEY (section_id) REFERENCES course_sections(section_id)
);

CREATE TABLE IF NOT EXISTS notifications (
    notification_id INT PRIMARY KEY AUTO_INCREMENT,
    recipient_id VARCHAR(20) NOT NULL,
    message VARCHAR(255) NOT NULL,
    sent_at DATETIME NOT NULL,
    FOREIGN KEY (recipient_id) REFERENCES users(user_id)
);
