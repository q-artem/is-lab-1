-- Полная очистка таблиц (сброс автоинкремента ID на 1) и заполнение тестовыми данными
BEGIN;

TRUNCATE TABLE import_operation, vehicle, coordinates RESTART IDENTITY CASCADE;

INSERT INTO app_user (username, password_hash, role) VALUES
    ('admin',  '8c6976e5b5410415bde908bd4dee15dfb167a9c873fc4bb8a81f6f2ab448a918', 'ADMIN'),
    ('admin2', '1c142b2d01aa34e9a36bde480645a57fd69e14155dacfab5a3f9257b77fdc8d8', 'ADMIN'),
    ('user1',  '0a041b9462caa4a31bac3567e0b6e6fd9100787db2ab433d96f6d178cabfce90', 'USER'),
    ('user2',  '6025d18fe48abd45168528f18a82e265dd98d421a7084aa09f61b341703901a3', 'USER')
ON CONFLICT (username) DO NOTHING;

INSERT INTO coordinates (x, y) VALUES
    (53.5, 49),     -- 1: Тольятти (гараж Нивы)
    (-118.4, 34),   -- 2: Хилл-Вэлли (DeLorean)
    (-4.2, 57),     -- 3: Хогвартс (Нимбус 2001)
    (-3.0, 53),     -- 4: Ливерпульская гавань (Yellow Submarine)
    (18.1, 59),     -- 5: Крыша в Стокгольме (Карлсон)
    (0.0, 0);       -- 6: Свободная точка (никем не занята — удобно для теста удаления координат)

INSERT INTO vehicle (name, coordinates_id, creation_date, type, engine_power, number_of_wheels, capacity, distance_travelled, fuel_consumption, fuel_type) VALUES
    ('Нива 4x4',            1, now(), 'CAR',        83,   4,    5.0,  245000, 12, 'KEROSENE'),
    ('DeLorean DMC-12',     2, now(), 'CAR',        1210, 4,    2.0,  88000,  15, 'PLASMA'),
    ('Нимбус 2001',         3, now(), NULL,         150,  NULL, 1.0,  4200,   3,  'MANPOWER'),
    ('Nautilus',            4, now(), 'SUBMARINE',  2400, NULL, 30.0, 18500,  45, 'ELECTRICITY'),
    ('Millennium Falcon',   1, now(), 'SPACESHIP',  9999, NULL, 9.0,  777777, 18, 'PLASMA'),
    ('Карлсон-Мк2',         5, now(), 'HELICOPTER', 12,   2,    1.5,  1350,   8,  'MANPOWER'),
    ('Матиз прыжковой',     5, now(), 'HELICOPTER', 11,   4,    1.5,  1990,   8,  'KEROSENE');

COMMIT;
