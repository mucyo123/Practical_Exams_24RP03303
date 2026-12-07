SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
SET time_zone = "+00:00";

CREATE TABLE IF NOT EXISTS `USERS` (
    `user_id` INT NOT NULL AUTO_INCREMENT,
    `full_name` VARCHAR(100) NOT NULL,
    `username` VARCHAR(50) NOT NULL,
    `password_hash` VARCHAR(255) NOT NULL,
    `role` ENUM('staff_requester', 'print_operator') NOT NULL,
    PRIMARY KEY (`user_id`),
    UNIQUE KEY `uk_users_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `PRINT_REQUESTS` (
    `request_id` INT NOT NULL AUTO_INCREMENT,
    `requester_id` INT NOT NULL,
    `document_title` VARCHAR(255) NOT NULL,
    `page_count` INT NOT NULL,
    `copies` INT NOT NULL,
    `print_mode` ENUM('black_and_white', 'colour') NOT NULL,
    `file_path` VARCHAR(255) NOT NULL,
    `status` ENUM('pending', 'in_progress', 'ready') NOT NULL DEFAULT 'pending',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `deleted_at` DATETIME NULL DEFAULT NULL,
    PRIMARY KEY (`request_id`),
    KEY `idx_print_requests_requester` (`requester_id`),
    KEY `idx_print_requests_status_deleted` (`status`, `deleted_at`),
    CONSTRAINT `fk_print_requests_requester`
        FOREIGN KEY (`requester_id`)
        REFERENCES `USERS` (`user_id`)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `USERS` (`user_id`, `full_name`, `username`, `password_hash`, `role`) VALUES
(1, 'Alice Mukamana', 'staff1', '$2y$10$3xm4s8fG/HDBxSbLNhDJTuvgaPwgvcUxZO4ny3lPwflfjb5xqhxYa', 'staff_requester'),
(2, 'Jean Bosco Niyonsenga', 'operator1', '$2y$10$NcBVRdkA.rHHl51tXTAMZuC4jQDuHRXbmNb.LtaHN7FeA0FzLLOdC', 'print_operator')
ON DUPLICATE KEY UPDATE
    `full_name` = VALUES(`full_name`),
    `password_hash` = VALUES(`password_hash`),
    `role` = VALUES(`role`);
