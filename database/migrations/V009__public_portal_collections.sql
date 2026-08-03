-- TASK-0034 / SP-01 public data and applicant collections.
CREATE TABLE public_school (
    id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(50) DEFAULT NULL,
    location VARCHAR(50) DEFAULT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_public_school_name (name),
    CONSTRAINT chk_public_school_name CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE public_major (
    id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(50) DEFAULT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_public_major_name (name),
    KEY idx_public_major_category_sort (category, sort_order, id),
    CONSTRAINT chk_public_major_name CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE school_blessing (
    id BIGINT NOT NULL AUTO_INCREMENT,
    content VARCHAR(200) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_school_blessing_content CHECK (CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 200)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE success_testimonial (
    id BIGINT NOT NULL AUTO_INCREMENT,
    avatar VARCHAR(255) NOT NULL,
    name VARCHAR(50) NOT NULL,
    title VARCHAR(100) NOT NULL,
    text TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_testimonial_sort (sort_order, id),
    CONSTRAINT chk_testimonial_avatar CHECK (CHAR_LENGTH(TRIM(avatar)) BETWEEN 1 AND 255),
    CONSTRAINT chk_testimonial_name CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 50),
    CONSTRAINT chk_testimonial_title CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 100),
    CONSTRAINT chk_testimonial_text CHECK (CHAR_LENGTH(TRIM(text)) BETWEEN 1 AND 2000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE applicant_company_follow (
    id BIGINT NOT NULL AUTO_INCREMENT,
    applicant_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_applicant_company_follow (applicant_id, company_id),
    KEY idx_applicant_company_follow_page (applicant_id, active, updated_at DESC, id DESC),
    KEY idx_applicant_company_follow_company (company_id),
    CONSTRAINT fk_applicant_company_follow_applicant FOREIGN KEY (applicant_id)
        REFERENCES applicant_account(id) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_applicant_company_follow_company FOREIGN KEY (company_id)
        REFERENCES company(id) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_applicant_company_follow_active CHECK (active IN (FALSE, TRUE))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE applicant_job_collection (
    id BIGINT NOT NULL AUTO_INCREMENT,
    applicant_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_applicant_job_collection (applicant_id, job_id),
    KEY idx_applicant_job_collection_page (applicant_id, active, updated_at DESC, id DESC),
    KEY idx_applicant_job_collection_job (job_id),
    CONSTRAINT fk_applicant_job_collection_applicant FOREIGN KEY (applicant_id)
        REFERENCES applicant_account(id) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_applicant_job_collection_job FOREIGN KEY (job_id)
        REFERENCES job_position(id) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_applicant_job_collection_active CHECK (active IN (FALSE, TRUE))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
