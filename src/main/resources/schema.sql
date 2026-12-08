CREATE TABLE IF NOT EXISTS coordinates (
    id BIGSERIAL PRIMARY KEY,
    x  REAL   NOT NULL CHECK (x > -340),
    y  BIGINT NOT NULL CHECK (y > -535)
);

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
    fuel_type          VARCHAR(32)      CHECK (fuel_type IN ('KEROSENE', 'ELECTRICITY', 'MANPOWER', 'PLASMA'))
);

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
