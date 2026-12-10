-- Password for all seed users: Welkom123!
-- bonus_points: sum of the COMPLETED rides in ride.sql (user 3: ride 1 with 48 points)
INSERT INTO users (id, email, password_hash, bonus_points) VALUES (1, 'eigenaar1@carshare.nl', '$2a$10$FJmQ/8TwlXG/5f6Loeb9beWIe0k70teDRvMtxigj9d2nAt45IJFVa', 0);
INSERT INTO users (id, email, password_hash, bonus_points) VALUES (2, 'eigenaar2@carshare.nl', '$2a$10$FJmQ/8TwlXG/5f6Loeb9beWIe0k70teDRvMtxigj9d2nAt45IJFVa', 0);
INSERT INTO users (id, email, password_hash, bonus_points) VALUES (3, 'eigenaar3@carshare.nl', '$2a$10$FJmQ/8TwlXG/5f6Loeb9beWIe0k70teDRvMtxigj9d2nAt45IJFVa', 48);
INSERT INTO users (id, email, password_hash, bonus_points) VALUES (4, 'eigenaar4@carshare.nl', '$2a$10$FJmQ/8TwlXG/5f6Loeb9beWIe0k70teDRvMtxigj9d2nAt45IJFVa', 0);
