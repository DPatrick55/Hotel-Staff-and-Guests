-- V1__initial_schema.sql
-- Schema initiala Hotel Staff and Guests (MySQL 8.x)
-- Sursa: exportul hotel_staff_guests_schema.sql furnizat de utilizator.
-- Numai structura celor 11 tabele; fara DROP, date, sau dezactivarea FK.
-- Modificare ceruta ulterior de profesor: user_accounts.password
-- (parola in clar), diferita de specificatia originala password_hash.
-- Se aplica DOAR pe o schema goala, prin Flyway.

CREATE TABLE `hotels` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(150) NOT NULL,
  `address` varchar(255) NOT NULL,
  `phone` varchar(30) NOT NULL,
  `timezone` varchar(64) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `guests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `created_at` timestamp NOT NULL,
  `email` varchar(254) DEFAULT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `phone` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `room_types` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `base_rate` decimal(10,2) NOT NULL,
  `capacity` int NOT NULL,
  `name` varchar(80) NOT NULL,
  `hotel_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_room_types_hotel_name` (`hotel_id`,`name`),
  CONSTRAINT `fk_room_types_hotel` FOREIGN KEY (`hotel_id`) REFERENCES `hotels` (`id`),
  CONSTRAINT `room_types_chk_1` CHECK (((`capacity` > 0) and (`base_rate` >= 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `employees` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `department` varchar(25) NOT NULL,
  `email` varchar(254) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `phone` varchar(30) NOT NULL,
  `hotel_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_employees_hotel_email` (`hotel_id`,`email`),
  CONSTRAINT `fk_employees_hotel` FOREIGN KEY (`hotel_id`) REFERENCES `hotels` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `rooms` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cleaning_status` varchar(20) NOT NULL,
  `floor` int NOT NULL,
  `number` varchar(15) NOT NULL,
  `operational_status` varchar(20) NOT NULL,
  `version` bigint NOT NULL,
  `hotel_id` bigint NOT NULL,
  `room_type_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_rooms_hotel_number` (`hotel_id`,`number`),
  KEY `fk_rooms_room_type` (`room_type_id`),
  CONSTRAINT `fk_rooms_hotel` FOREIGN KEY (`hotel_id`) REFERENCES `hotels` (`id`),
  CONSTRAINT `fk_rooms_room_type` FOREIGN KEY (`room_type_id`) REFERENCES `room_types` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `user_accounts` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `password` varchar(255) NOT NULL,
  `role` varchar(20) NOT NULL,
  `username` varchar(80) NOT NULL,
  `employee_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_user_accounts_username` (`username`),
  UNIQUE KEY `UKsf996mhuo5sl5k6jeg88pb0fa` (`employee_id`),
  CONSTRAINT `fk_user_accounts_employee` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `reservations` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `check_in` date NOT NULL,
  `check_out` date NOT NULL,
  `checked_in_at` timestamp NULL DEFAULT NULL,
  `checked_out_at` timestamp NULL DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `guest_count` int NOT NULL,
  `nightly_rate` decimal(10,2) NOT NULL,
  `status` varchar(20) NOT NULL,
  `total_amount` decimal(12,2) NOT NULL,
  `version` bigint NOT NULL,
  `hotel_id` bigint NOT NULL,
  `primary_guest_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK3k6nqe848o7gihi40fgkmie37` (`hotel_id`),
  KEY `FK59r2xmlgf3flja6djb5awp6mo` (`primary_guest_id`),
  KEY `FKljt6q1tp205b0h26eiegc5mx6` (`room_id`),
  CONSTRAINT `FK3k6nqe848o7gihi40fgkmie37` FOREIGN KEY (`hotel_id`) REFERENCES `hotels` (`id`),
  CONSTRAINT `FK59r2xmlgf3flja6djb5awp6mo` FOREIGN KEY (`primary_guest_id`) REFERENCES `guests` (`id`),
  CONSTRAINT `FKljt6q1tp205b0h26eiegc5mx6` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`id`),
  CONSTRAINT `reservations_chk_1` CHECK (((`check_out` > `check_in`) and (`guest_count` > 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `reservation_guests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `registered_at` timestamp NOT NULL,
  `guest_id` bigint NOT NULL,
  `reservation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_reservation_guests_reservation_guest` (`reservation_id`,`guest_id`),
  KEY `fk_reservation_guests_guest` (`guest_id`),
  CONSTRAINT `fk_reservation_guests_guest` FOREIGN KEY (`guest_id`) REFERENCES `guests` (`id`),
  CONSTRAINT `fk_reservation_guests_reservation` FOREIGN KEY (`reservation_id`) REFERENCES `reservations` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` timestamp NOT NULL,
  `entity_id` bigint NOT NULL,
  `entity_type` varchar(30) NOT NULL,
  `payload_json` json NOT NULL,
  `read_at` timestamp NULL DEFAULT NULL,
  `type` varchar(40) NOT NULL,
  `recipient_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_notifications_recipient` (`recipient_id`),
  CONSTRAINT `fk_notifications_recipient` FOREIGN KEY (`recipient_id`) REFERENCES `user_accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `ai_interactions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` timestamp NOT NULL,
  `input_text` text NOT NULL,
  `model` varchar(100) NOT NULL,
  `status` varchar(20) NOT NULL,
  `suggestion_json` json DEFAULT NULL,
  `requested_by` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_ai_interactions_requested_by` (`requested_by`),
  KEY `fk_ai_interactions_room` (`room_id`),
  CONSTRAINT `fk_ai_interactions_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_accounts` (`id`),
  CONSTRAINT `fk_ai_interactions_room` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `tasks` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `completed_at` timestamp NULL DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `department` varchar(25) NOT NULL,
  `description` text NOT NULL,
  `due_at` timestamp NOT NULL,
  `priority` varchar(20) NOT NULL,
  `status` varchar(20) NOT NULL,
  `title` varchar(150) NOT NULL,
  `type` varchar(25) NOT NULL,
  `version` bigint NOT NULL,
  `ai_interaction_id` bigint DEFAULT NULL,
  `assigned_to` bigint DEFAULT NULL,
  `created_by` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  `source_reservation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKdnfqvhhen3u6qris46nji59y6` (`ai_interaction_id`),
  UNIQUE KEY `UK4v1hpy2vmjvqddtk7qf1do4ix` (`source_reservation_id`),
  KEY `fk_tasks_assigned_to` (`assigned_to`),
  KEY `fk_tasks_created_by` (`created_by`),
  KEY `fk_tasks_room` (`room_id`),
  CONSTRAINT `fk_tasks_ai_interaction` FOREIGN KEY (`ai_interaction_id`) REFERENCES `ai_interactions` (`id`),
  CONSTRAINT `fk_tasks_assigned_to` FOREIGN KEY (`assigned_to`) REFERENCES `employees` (`id`),
  CONSTRAINT `fk_tasks_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_accounts` (`id`),
  CONSTRAINT `fk_tasks_room` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`id`),
  CONSTRAINT `fk_tasks_source_reservation` FOREIGN KEY (`source_reservation_id`) REFERENCES `reservations` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
