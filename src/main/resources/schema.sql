CREATE TABLE IF NOT EXISTS coordinates (
    id      BIGSERIAL PRIMARY KEY,
    x       REAL   NOT NULL CHECK (x > -340),
    y       BIGINT NOT NULL CHECK (y > -535),
    version BIGINT NOT NULL DEFAULT 0
);

ALTER TABLE coordinates ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_coordinates_xy ON coordinates (x, y);

CREATE TABLE IF NOT EXISTS vehicle (
    id                 SERIAL PRIMARY KEY,
    name               VARCHAR(255)     NOT NULL CHECK (length(trim(name)) > 0),
    coordinates_id     BIGINT           NOT NULL REFERENCES coordinates (id),
    creation_date      TIMESTAMP        NOT NULL,
    type               VARCHAR(32)      CHECK (type IN ('CAR', 'HELICOPTER', 'SUBMARINE', 'SPACESHIP')),
    engine_power       BIGINT           NOT NULL CHECK (engine_power > 0),
    number_of_wheels   BIGINT           CHECK (number_of_wheels > 0),
    capacity           DOUBLE PRECISION NOT NULL CHECK (capacity > 0),
    distance_travelled INTEGER          NOT NULL CHECK (distance_travelled > 0),
    fuel_consumption   BIGINT           NOT NULL CHECK (fuel_consumption > 0),
    fuel_type          VARCHAR(32)      CHECK (fuel_type IN ('KEROSENE', 'ELECTRICITY', 'MANPOWER', 'PLASMA')),
    version            BIGINT           NOT NULL DEFAULT 0
);

ALTER TABLE vehicle ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_vehicle_name_lower ON vehicle (lower(btrim(name)));

CREATE TABLE IF NOT EXISTS app_user (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(64) NOT NULL,
    role          VARCHAR(16) NOT NULL CHECK (role IN ('USER', 'ADMIN'))
);

INSERT INTO app_user (username, password_hash, role) VALUES
    ('admin',  '8c6976e5b5410415bde908bd4dee15dfb167a9c873fc4bb8a81f6f2ab448a918', 'ADMIN'),
    ('admin2', '1c142b2d01aa34e9a36bde480645a57fd69e14155dacfab5a3f9257b77fdc8d8', 'ADMIN'),
    ('user1',  '0a041b9462caa4a31bac3567e0b6e6fd9100787db2ab433d96f6d178cabfce90', 'USER'),
    ('user2',  '6025d18fe48abd45168528f18a82e265dd98d421a7084aa09f61b341703901a3', 'USER')
ON CONFLICT (username) DO NOTHING;

CREATE TABLE IF NOT EXISTS import_operation (
    id            BIGSERIAL PRIMARY KEY,
    status        VARCHAR(16)  NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
    user_id       BIGINT       NOT NULL REFERENCES app_user (id),
    added_count   INTEGER,
    file_name     VARCHAR(255) NOT NULL,
    file_key      VARCHAR(512),
    error_message TEXT,
    created_at    TIMESTAMP    NOT NULL
);

ALTER TABLE import_operation ADD COLUMN IF NOT EXISTS file_key VARCHAR(512);

CREATE INDEX IF NOT EXISTS idx_import_operation_user ON import_operation (user_id, id DESC);

CREATE OR REPLACE FUNCTION delete_vehicles_by_fuel_consumption(fc BIGINT) RETURNS INTEGER AS $$
DECLARE
    cnt INTEGER;
BEGIN
    DELETE FROM vehicle WHERE fuel_consumption = fc;
    GET DIAGNOSTICS cnt = ROW_COUNT;
    RETURN cnt;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION count_vehicles_fuel_consumption_gt(fc BIGINT) RETURNS BIGINT AS $$
    SELECT count(*) FROM vehicle WHERE fuel_consumption > fc;
$$ LANGUAGE sql;

CREATE OR REPLACE FUNCTION find_vehicles_fuel_consumption_gt(fc BIGINT) RETURNS SETOF vehicle AS $$
    SELECT * FROM vehicle WHERE fuel_consumption > fc ORDER BY id;
$$ LANGUAGE sql;

CREATE OR REPLACE FUNCTION find_vehicles_by_type(vt VARCHAR) RETURNS SETOF vehicle AS $$
    SELECT * FROM vehicle WHERE type = vt ORDER BY id;
$$ LANGUAGE sql;

CREATE OR REPLACE FUNCTION find_vehicles_by_wheels_range(min_wheels BIGINT, max_wheels BIGINT) RETURNS SETOF vehicle AS $$
    SELECT * FROM vehicle WHERE number_of_wheels BETWEEN min_wheels AND max_wheels ORDER BY id;
$$ LANGUAGE sql;
