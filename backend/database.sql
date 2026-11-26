-- LUNVA — Defined by Elegance (Luxury Fashion E-Commerce Database Schema)
-- Database: MySQL 8.0+
-- Note: Spring Boot JPA (ddl-auto=update) and DataInitializer automatically create and synchronize
-- the full LUNVA fashion catalog, 10 canonical departments, coupons, banners, and payment tables.

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;

CREATE TABLE IF NOT EXISTS `events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `booked_seats` int NOT NULL DEFAULT 0,
  `contact_info` varchar(255) DEFAULT NULL,
  `current_bookings` int DEFAULT 0,
  `description` text,
  `end_date` date NOT NULL,
  `event_date` datetime(6) NOT NULL,
  `event_name` varchar(255) NOT NULL,
  `event_type` varchar(255) DEFAULT NULL,
  `image_url` varchar(500) DEFAULT NULL,
  `location` varchar(255) NOT NULL,
  `max_capacity` int DEFAULT NULL,
  `name` varchar(255) NOT NULL,
  `organizer` varchar(255) DEFAULT NULL,
  `price` decimal(38,2) DEFAULT NULL,
  `start_date` date NOT NULL,
  `venue` varchar(255) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `bookings` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `booking_name` varchar(255) NOT NULL,
  `number_of_seats` int NOT NULL,
  `event_id` bigint NOT NULL,
  `booking_date` datetime(6) NOT NULL,
  `status` varchar(50) DEFAULT 'CONFIRMED',
  PRIMARY KEY (`id`),
  KEY `event_id` (`event_id`),
  CONSTRAINT `bookings_ibfk_1` FOREIGN KEY (`event_id`) REFERENCES `events` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `payments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` double NOT NULL,
  `card_holder_name` varchar(255) NOT NULL,
  `payment_reference` varchar(160) DEFAULT NULL,
  `payment_method` varchar(32) DEFAULT NULL,
  `payment_channel` varchar(20) DEFAULT 'ONLINE',
  `provider` varchar(32) DEFAULT 'INTERNAL',
  `currency` varchar(8) DEFAULT 'LKR',
  `payment_date` datetime(6) NOT NULL,
  `payment_status` varchar(255) NOT NULL,
  `transaction_id` varchar(255) NOT NULL,
  `booking_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK_nuscjm6x127hkb15kcb8n56wo` (`booking_id`),
  CONSTRAINT `FKc52o2b1jkxttngufqp3t7jr3h` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `email` varchar(255) NOT NULL,
  `first_name` varchar(255) NOT NULL,
  `is_active` bit(1) DEFAULT b'1',
  `last_name` varchar(255) NOT NULL,
  `password` varchar(255) NOT NULL,
  `phone_number` varchar(255) DEFAULT NULL,
  `role` varchar(50) DEFAULT 'ROLE_CUSTOMER',
  `loyalty_points` int DEFAULT 100,
  `membership_tier` varchar(50) DEFAULT 'SILVER',
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK_6dotkott2kjsp8vw4d0m25fb7` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
