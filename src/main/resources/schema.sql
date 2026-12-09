CREATE TABLE IF NOT EXISTS departments (
    dept_code VARCHAR(10) PRIMARY KEY,
    dept_name VARCHAR(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS users (
    user_id VARCHAR(20) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(64) NOT NULL,
    phone VARCHAR(20),
    user_type ENUM('STUDENT','INSTRUCTOR','STAFF') NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS programs (
    program_id INT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    dept_code VARCHAR(10) NOT NULL,
    total_credits INT NOT NULL,
    min_cgpa DECIMAL(3,2) NOT NULL,
    elective_credits INT NOT NULL,
    max_credits_per_semester INT NOT NULL,
    probation_max_credits INT NOT NULL,
    probation_cgpa DECIMAL(3,2) NOT NULL,
    number_of_levels INT NOT NULL,
    CHECK (min_cgpa BETWEEN 0 AND 4),
    CHECK (probation_cgpa BETWEEN 0 AND 4),
    FOREIGN KEY (dept_code) REFERENCES departments(dept_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS courses (
    course_code VARCHAR(10) PRIMARY KEY,
    course_name VARCHAR(100) NOT NULL,
    credit_hours INT NOT NULL CHECK (credit_hours > 0),
    dept_code VARCHAR(10) NOT NULL,
    FOREIGN KEY (dept_code) REFERENCES departments(dept_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS course_prerequisites (
    course_code VARCHAR(10) NOT NULL,
    prerequisite_code VARCHAR(10) NOT NULL,
    PRIMARY KEY (course_code, prerequisite_code),
    FOREIGN KEY (course_code) REFERENCES courses(course_code),
    FOREIGN KEY (prerequisite_code) REFERENCES courses(course_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS program_courses (
    program_id INT NOT NULL,
    course_code VARCHAR(10) NOT NULL,
    course_kind ENUM('REQUIRED','ELECTIVE') NOT NULL,
    PRIMARY KEY (program_id, course_code),
    FOREIGN KEY (program_id) REFERENCES programs(program_id),
    FOREIGN KEY (course_code) REFERENCES courses(course_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS staff_members (
    user_id VARCHAR(20) PRIMARY KEY,
    dept_code VARCHAR(10) NOT NULL,
    roles VARCHAR(60) NOT NULL DEFAULT '',
    FOREIGN KEY (user_id) REFERENCES users(user_id),
    FOREIGN KEY (dept_code) REFERENCES departments(dept_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS enrollments (
    enrollment_id INT PRIMARY KEY AUTO_INCREMENT,
    user_id VARCHAR(20) NOT NULL,
    section_id VARCHAR(30) NOT NULL,
    status ENUM('PENDING','ENROLLED','WITHDRAWN','COMPLETED','REJECTED') NOT NULL,
    score INT NULL CHECK (score BETWEEN 0 AND 100),
    enrolled_on DATE NOT NULL,
    withdrawn_on DATE NULL,
    reviewed_by VARCHAR(20) NULL,
    reviewed_at DATETIME NULL,
    INDEX idx_enrollments_section_status (section_id, status),
    INDEX idx_enrollments_user_status (user_id, status),
    FOREIGN KEY (user_id) REFERENCES students(user_id),
    FOREIGN KEY (section_id) REFERENCES course_sections(section_id),
    FOREIGN KEY (reviewed_by) REFERENCES staff_members(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notifications (
    notification_id INT PRIMARY KEY AUTO_INCREMENT,
    recipient_id VARCHAR(20) NOT NULL,
    message VARCHAR(500) NOT NULL,
    sent_at DATETIME NOT NULL,
    INDEX idx_notifications_recipient_sent (recipient_id, sent_at),
    FOREIGN KEY (recipient_id) REFERENCES users(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- MariaDB 10.1 ignores inline CHECK constraints, so enforce domain invariants via triggers.
DELIMITER //

DROP TRIGGER IF EXISTS trg_courses_bi //
CREATE TRIGGER trg_courses_bi BEFORE INSERT ON courses FOR EACH ROW
BEGIN
    IF NEW.credit_hours <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'credit_hours must be positive';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_courses_bu //
CREATE TRIGGER trg_courses_bu BEFORE UPDATE ON courses FOR EACH ROW
BEGIN
    IF NEW.credit_hours <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'credit_hours must be positive';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_course_prereqs_bi //
CREATE TRIGGER trg_course_prereqs_bi BEFORE INSERT ON course_prerequisites FOR EACH ROW
BEGIN
    IF NEW.course_code = NEW.prerequisite_code THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'course cannot be its own prerequisite';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_programs_bi //
CREATE TRIGGER trg_programs_bi BEFORE INSERT ON programs FOR EACH ROW
BEGIN
    IF NEW.total_credits <= 0 OR NEW.number_of_levels <= 0
       OR NEW.min_cgpa < 0 OR NEW.min_cgpa > 4
       OR NEW.probation_cgpa < 0 OR NEW.probation_cgpa > 4
       OR NEW.elective_credits < 0 OR NEW.elective_credits > NEW.total_credits
       OR NEW.probation_max_credits <= 0 OR NEW.probation_max_credits > NEW.max_credits_per_semester THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid program credit or CGPA thresholds';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_programs_bu //
CREATE TRIGGER trg_programs_bu BEFORE UPDATE ON programs FOR EACH ROW
BEGIN
    IF NEW.total_credits <= 0 OR NEW.number_of_levels <= 0
       OR NEW.min_cgpa < 0 OR NEW.min_cgpa > 4
       OR NEW.probation_cgpa < 0 OR NEW.probation_cgpa > 4
       OR NEW.elective_credits < 0 OR NEW.elective_credits > NEW.total_credits
       OR NEW.probation_max_credits <= 0 OR NEW.probation_max_credits > NEW.max_credits_per_semester THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid program credit or CGPA thresholds';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_semesters_bi //
CREATE TRIGGER trg_semesters_bi BEFORE INSERT ON semesters FOR EACH ROW
BEGIN
    IF NEW.end_date <= NEW.start_date
       OR NEW.registration_end < NEW.registration_start
       OR NEW.withdrawal_deadline < NEW.start_date
       OR NEW.withdrawal_deadline > NEW.end_date THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid semester date boundaries';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_semesters_bu //
CREATE TRIGGER trg_semesters_bu BEFORE UPDATE ON semesters FOR EACH ROW
BEGIN
    IF NEW.end_date <= NEW.start_date
       OR NEW.registration_end < NEW.registration_start
       OR NEW.withdrawal_deadline < NEW.start_date
       OR NEW.withdrawal_deadline > NEW.end_date THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'invalid semester date boundaries';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_sections_bi //
CREATE TRIGGER trg_sections_bi BEFORE INSERT ON course_sections FOR EACH ROW
BEGIN
    IF NEW.capacity <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'section capacity must be positive';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_sections_bu //
CREATE TRIGGER trg_sections_bu BEFORE UPDATE ON course_sections FOR EACH ROW
BEGIN
    IF NEW.capacity <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'section capacity must be positive';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_meetings_bi //
CREATE TRIGGER trg_meetings_bi BEFORE INSERT ON meeting_times FOR EACH ROW
BEGIN
    IF NEW.end_time <= NEW.start_time THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'meeting end_time must be after start_time';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_meetings_bu //
CREATE TRIGGER trg_meetings_bu BEFORE UPDATE ON meeting_times FOR EACH ROW
BEGIN
    IF NEW.end_time <= NEW.start_time THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'meeting end_time must be after start_time';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_enrollments_bi //
CREATE TRIGGER trg_enrollments_bi BEFORE INSERT ON enrollments FOR EACH ROW
BEGIN
    IF NEW.score IS NOT NULL AND (NEW.score < 0 OR NEW.score > 100) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'score must be between 0 and 100';
    END IF;
    IF NEW.status = 'COMPLETED' AND (NEW.score IS NULL OR NEW.withdrawn_on IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'COMPLETED enrollment requires score and no withdrawn_on';
    END IF;
    IF NEW.status = 'WITHDRAWN' AND (NEW.withdrawn_on IS NULL OR NEW.score IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'WITHDRAWN enrollment requires withdrawn_on and no score';
    END IF;
    IF NEW.status IN ('PENDING', 'ENROLLED', 'REJECTED') AND (NEW.score IS NOT NULL OR NEW.withdrawn_on IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'PENDING/ENROLLED/REJECTED cannot have score or withdrawn_on';
    END IF;
    IF NEW.status IN ('PENDING', 'ENROLLED') AND EXISTS (
        SELECT 1
        FROM enrollments e
        JOIN course_sections cs1 ON e.section_id = cs1.section_id
        JOIN course_sections cs2 ON cs2.section_id = NEW.section_id
        WHERE e.user_id = NEW.user_id
          AND e.status IN ('PENDING', 'ENROLLED')
          AND cs1.course_code = cs2.course_code
          AND cs1.semester_id = cs2.semester_id
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'duplicate active enrollment in same course and semester';
    END IF;
END //

DROP TRIGGER IF EXISTS trg_enrollments_bu //
CREATE TRIGGER trg_enrollments_bu BEFORE UPDATE ON enrollments FOR EACH ROW
BEGIN
    IF NEW.score IS NOT NULL AND (NEW.score < 0 OR NEW.score > 100) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'score must be between 0 and 100';
    END IF;
    IF NEW.status = 'COMPLETED' AND (NEW.score IS NULL OR NEW.withdrawn_on IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'COMPLETED enrollment requires score and no withdrawn_on';
    END IF;
    IF NEW.status = 'WITHDRAWN' AND (NEW.withdrawn_on IS NULL OR NEW.score IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'WITHDRAWN enrollment requires withdrawn_on and no score';
    END IF;
    IF NEW.status IN ('PENDING', 'ENROLLED', 'REJECTED') AND (NEW.score IS NOT NULL OR NEW.withdrawn_on IS NOT NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'PENDING/ENROLLED/REJECTED cannot have score or withdrawn_on';
    END IF;
    IF NEW.status IN ('PENDING', 'ENROLLED') AND EXISTS (
        SELECT 1
        FROM enrollments e
        JOIN course_sections cs1 ON e.section_id = cs1.section_id
        JOIN course_sections cs2 ON cs2.section_id = NEW.section_id
        WHERE e.user_id = NEW.user_id
          AND e.enrollment_id <> NEW.enrollment_id
          AND e.status IN ('PENDING', 'ENROLLED')
          AND cs1.course_code = cs2.course_code
          AND cs1.semester_id = cs2.semester_id
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'duplicate active enrollment in same course and semester';
    END IF;
END //

DELIMITER ;
