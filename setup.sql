-- Fresh, dedicated schema. The original railease schema is untouched.
CREATE DATABASE railease_app CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE railease_app;
CREATE TABLE users (
 user_id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100) NOT NULL,
 email VARCHAR(100) NOT NULL UNIQUE, password VARCHAR(255) NOT NULL,
 role ENUM('PASSENGER','ADMIN') NOT NULL DEFAULT 'PASSENGER', active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE stations (
 station_id INT AUTO_INCREMENT PRIMARY KEY, station_code VARCHAR(10) NOT NULL UNIQUE,
 station_name VARCHAR(100) NOT NULL, city VARCHAR(100) NOT NULL
);
CREATE TABLE trains (
 train_id INT AUTO_INCREMENT PRIMARY KEY, train_number VARCHAR(20) NOT NULL UNIQUE,
 train_name VARCHAR(100) NOT NULL, train_type VARCHAR(50) NOT NULL
);
CREATE TABLE train_routes (
 route_id INT AUTO_INCREMENT PRIMARY KEY, train_id INT NOT NULL, station_id INT NOT NULL,
 stop_number INT NOT NULL CHECK(stop_number > 0), arrival_time TIME, departure_time TIME,
 UNIQUE(train_id,stop_number), UNIQUE(train_id,station_id),
 FOREIGN KEY(train_id) REFERENCES trains(train_id), FOREIGN KEY(station_id) REFERENCES stations(station_id)
);
CREATE TABLE train_schedules (
 schedule_id INT AUTO_INCREMENT PRIMARY KEY, train_id INT NOT NULL, journey_date DATE NOT NULL,
 source_station_id INT NOT NULL, destination_station_id INT NOT NULL,
 departure_time DATETIME NOT NULL, arrival_time DATETIME NOT NULL,
 fare DECIMAL(10,2) NOT NULL CHECK(fare BETWEEN 0 AND 100000),
 status ENUM('SCHEDULED','CANCELLED','COMPLETED') NOT NULL DEFAULT 'SCHEDULED',
 UNIQUE(train_id,journey_date), UNIQUE(schedule_id,train_id),
 INDEX (source_station_id,destination_station_id,journey_date),
 CHECK (arrival_time > departure_time AND DATE(departure_time)=journey_date AND source_station_id <> destination_station_id),
 FOREIGN KEY(train_id) REFERENCES trains(train_id),
 FOREIGN KEY(source_station_id) REFERENCES stations(station_id),
 FOREIGN KEY(destination_station_id) REFERENCES stations(station_id)
);
CREATE TABLE seats (
 seat_id INT AUTO_INCREMENT PRIMARY KEY, train_id INT NOT NULL, coach_number VARCHAR(10) NOT NULL,
 seat_number VARCHAR(10) NOT NULL, berth_type ENUM('LOWER','MIDDLE','UPPER','SIDE_LOWER','SIDE_UPPER','SEAT') NOT NULL,
 UNIQUE(train_id,coach_number,seat_number), UNIQUE(seat_id,train_id),
 FOREIGN KEY(train_id) REFERENCES trains(train_id)
);
CREATE TABLE bookings (
 booking_id INT AUTO_INCREMENT PRIMARY KEY, user_id INT NOT NULL, schedule_id INT NOT NULL,
 train_id INT NOT NULL, booking_reference VARCHAR(20) NOT NULL UNIQUE, booking_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 total_amount DECIMAL(10,2) NOT NULL, status ENUM('CONFIRMED','CANCELLED','PENDING') NOT NULL,
 UNIQUE(booking_id,schedule_id,train_id), FOREIGN KEY(user_id) REFERENCES users(user_id),
 FOREIGN KEY(schedule_id,train_id) REFERENCES train_schedules(schedule_id,train_id)
);
CREATE TABLE booking_passengers (
 booking_passenger_id INT AUTO_INCREMENT PRIMARY KEY, booking_id INT NOT NULL, schedule_id INT NOT NULL,
 train_id INT NOT NULL, passenger_name VARCHAR(100) NOT NULL, age INT NOT NULL CHECK(age BETWEEN 0 AND 125),
 gender ENUM('MALE','FEMALE','OTHER') NOT NULL, seat_id INT NOT NULL, active BOOLEAN NOT NULL,
 active_seat INT GENERATED ALWAYS AS (IF(active,seat_id,NULL)) STORED,
 UNIQUE(schedule_id,active_seat), UNIQUE(booking_id,seat_id),
 FOREIGN KEY(booking_id,schedule_id,train_id) REFERENCES bookings(booking_id,schedule_id,train_id),
 FOREIGN KEY(seat_id,train_id) REFERENCES seats(seat_id,train_id)
);
CREATE TABLE payments (
 payment_id INT AUTO_INCREMENT PRIMARY KEY, booking_id INT NOT NULL UNIQUE, transaction_id VARCHAR(50) NOT NULL UNIQUE,
 amount DECIMAL(10,2) NOT NULL, payment_method ENUM('UPI','CARD','NET_BANKING') NOT NULL,
 payment_status ENUM('SUCCESS','FAILED','PENDING','REFUNDED') NOT NULL,
 payment_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(booking_id) REFERENCES bookings(booking_id)
);
CREATE TABLE booking_status_history (
 history_id INT AUTO_INCREMENT PRIMARY KEY, booking_id INT NOT NULL, actor_id INT NOT NULL,
 old_status ENUM('PENDING','CONFIRMED','CANCELLED'), new_status ENUM('PENDING','CONFIRMED','CANCELLED') NOT NULL,
 remarks VARCHAR(255) NOT NULL, action_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(booking_id) REFERENCES bookings(booking_id), FOREIGN KEY(actor_id) REFERENCES users(user_id)
);
START TRANSACTION;
INSERT INTO stations(station_code,station_name,city) VALUES
 ('NDLS','New Delhi Railway Station','New Delhi'),('CDG','Chandigarh Railway Station','Chandigarh'),
 ('LDH','Ludhiana Junction','Ludhiana'),('ASR','Amritsar Junction','Amritsar'),
 ('UMB','Ambala Cantt Junction','Ambala'),('JUC','Jalandhar City Junction','Jalandhar'),
 ('AGC','Agra Cantt','Agra'),('MMCT','Mumbai Central','Mumbai'),('DLI','Old Delhi Railway Station','New Delhi');
INSERT INTO trains(train_number,train_name,train_type) VALUES
 ('12011','Kalka Shatabdi','Shatabdi'),('12925','Paschim Express','Express'),
 ('12424','New Delhi Dibrugarh Rajdhani','Rajdhani'),('12951','Mumbai Rajdhani','Rajdhani');
INSERT INTO train_routes(train_id,station_id,stop_number,arrival_time,departure_time)
 SELECT t.train_id,s.station_id,r.stop,r.arrival,r.departure FROM (
 SELECT '12011' num,'NDLS' code,1 stop,NULL arrival,'06:00:00' departure UNION ALL
 SELECT '12011','CDG',2,'09:00:00','09:10:00' UNION ALL
 SELECT '12011','LDH',3,'11:30:00','11:40:00' UNION ALL
 SELECT '12011','ASR',4,'13:00:00',NULL UNION ALL
 SELECT '12925','NDLS',1,NULL,'07:00:00' UNION ALL SELECT '12925','ASR',2,'14:30:00',NULL UNION ALL
 SELECT '12424','NDLS',1,NULL,'16:00:00' UNION ALL SELECT '12424','AGC',2,'19:00:00',NULL UNION ALL
 SELECT '12951','NDLS',1,NULL,'17:00:00' UNION ALL SELECT '12951','MMCT',2,'08:00:00',NULL
 ) r JOIN trains t ON t.train_number=r.num JOIN stations s ON s.station_code=r.code;
INSERT INTO train_schedules(train_id,journey_date,source_station_id,destination_station_id,departure_time,arrival_time,fare)
 SELECT t.train_id, DATE_ADD(CURRENT_DATE,INTERVAL d.day_offset DAY),src.station_id,dst.station_id,
 TIMESTAMP(DATE_ADD(CURRENT_DATE,INTERVAL d.day_offset DAY),src.departure_time),
 TIMESTAMP(DATE_ADD(CURRENT_DATE,INTERVAL (d.day_offset + (dst.arrival_time < src.departure_time)) DAY),dst.arrival_time),
 CASE t.train_number WHEN '12011' THEN 850 WHEN '12925' THEN 950 WHEN '12424' THEN 1800 ELSE 2100 END
 FROM trains t JOIN train_routes src ON src.train_id=t.train_id AND src.stop_number=1
 JOIN train_routes dst ON dst.train_id=t.train_id AND dst.departure_time IS NULL
 CROSS JOIN (SELECT 1 day_offset UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 7 UNION ALL SELECT 14 UNION ALL SELECT 30) d;
INSERT INTO seats(train_id,coach_number,seat_number,berth_type)
 SELECT t.train_id, CONCAT(IF(t.train_number='12011','C','A'),c.coach),n.seat,
 CASE WHEN t.train_number='12011' THEN 'SEAT' ELSE ELT(1+MOD(n.seat-1,5),'LOWER','MIDDLE','UPPER','SIDE_LOWER','SIDE_UPPER') END
 FROM trains t CROSS JOIN (SELECT 1 coach UNION ALL SELECT 2) c
 CROSS JOIN (SELECT 1 seat UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10 UNION ALL SELECT 11 UNION ALL SELECT 12) n;
COMMIT;
