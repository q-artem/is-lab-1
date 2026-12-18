package ru.ifmo.is.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.model.FuelType;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ImportParser {

    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();

    private ImportParser() {
    }

    public static List<Vehicle> parse(String fileName, byte[] content) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("Не указано имя файла");
        }
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Файл пустой");
        }

        String text = new String(content, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }

        String lower = fileName.toLowerCase(Locale.ROOT);
        List<Vehicle> result;
        if (lower.endsWith(".yaml") || lower.endsWith(".yml")) {
            result = parseYaml(text);
        } else if (lower.endsWith(".csv")) {
            result = parseCsv(text);
        } else {
            throw new IllegalArgumentException("Поддерживаются только файлы .yaml, .yml и .csv");
        }

        if (result.isEmpty()) {
            throw new IllegalArgumentException("Файл не содержит записей для импорта");
        }

        checkIntraFileDuplicates(result);
        return result;
    }

    private static List<Vehicle> parseYaml(String text) {
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
        Object root;
        try {
            root = yaml.load(text);
        } catch (Exception e) {
            throw new IllegalArgumentException("Ошибка разбора YAML: " + e.getMessage(), e);
        }

        if (root == null) {
            return List.of();
        }

        Object itemsObj = root;
        if (root instanceof Map<?, ?> rootMap) {
            if (!rootMap.containsKey("vehicles")) {
                throw new IllegalArgumentException("YAML должен быть списком объектов или содержать ключ 'vehicles'");
            }
            itemsObj = rootMap.get("vehicles");
        }

        if (!(itemsObj instanceof List<?> items)) {
            throw new IllegalArgumentException("Ожидается список транспортных средств в YAML");
        }

        List<Vehicle> result = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            String rowLabel = "Запись #" + (i + 1);
            if (!(items.get(i) instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException(rowLabel + ": ожидается объект с полями");
            }
            result.add(buildVehicleFromYamlMap(map, rowLabel));
        }
        return result;
    }

    private static Vehicle buildVehicleFromYamlMap(Map<?, ?> map, String rowLabel) {
        Object coordsObj = map.get("coordinates");
        if (!(coordsObj instanceof Map<?, ?> coordsMap)) {
            throw new IllegalArgumentException(rowLabel + ": вложенный объект coordinates обязателен");
        }

        Float x = readFloat(coordsMap.get("x"), rowLabel + ", coordinates.x", true);
        Long y = readLong(coordsMap.get("y"), rowLabel + ", coordinates.y", true);

        String name = readString(map.get("name"));
        VehicleType type = readEnum(map.get("type"), VehicleType.class, rowLabel + ", type");
        Long enginePower = readLong(map.get("enginePower"), rowLabel + ", enginePower", true);
        Long numberOfWheels = readLong(map.get("numberOfWheels"), rowLabel + ", numberOfWheels", false);
        Double capacity = readDouble(map.get("capacity"), rowLabel + ", capacity", true);
        Integer distanceTravelled = readInteger(map.get("distanceTravelled"), rowLabel + ", distanceTravelled", true);
        Long fuelConsumption = readLong(map.get("fuelConsumption"), rowLabel + ", fuelConsumption", true);
        FuelType fuelType = readEnum(map.get("fuelType"), FuelType.class, rowLabel + ", fuelType");

        return validateAndBuild(rowLabel, name, x, y, type, enginePower, numberOfWheels,
                capacity, distanceTravelled, fuelConsumption, fuelType);
    }

    private static List<Vehicle> parseCsv(String text) {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .setIgnoreEmptyLines(true)
                .build();

        try (CSVParser parser = format.parse(new StringReader(text))) {
            Map<String, Integer> headers = parser.getHeaderMap();
            requireCsvColumn(headers, "name");
            requireCsvColumn(headers, "x");
            requireCsvColumn(headers, "y");
            requireCsvColumn(headers, "enginePower");
            requireCsvColumn(headers, "capacity");
            requireCsvColumn(headers, "distanceTravelled");
            requireCsvColumn(headers, "fuelConsumption");

            List<Vehicle> result = new ArrayList<>();
            int row = 1;
            for (CSVRecord record : parser) {
                String rowLabel = "Строка " + row++;
                String name = getCsv(record, "name");
                Float x = readFloat(getCsv(record, "x"), rowLabel + ", x", true);
                Long y = readLong(getCsv(record, "y"), rowLabel + ", y", true);
                VehicleType type = readEnum(getCsv(record, "type"), VehicleType.class, rowLabel + ", type");
                Long enginePower = readLong(getCsv(record, "enginePower"), rowLabel + ", enginePower", true);
                Long numberOfWheels = readLong(getCsv(record, "numberOfWheels"), rowLabel + ", numberOfWheels", false);
                Double capacity = readDouble(getCsv(record, "capacity"), rowLabel + ", capacity", true);
                Integer distanceTravelled = readInteger(getCsv(record, "distanceTravelled"), rowLabel + ", distanceTravelled", true);
                Long fuelConsumption = readLong(getCsv(record, "fuelConsumption"), rowLabel + ", fuelConsumption", true);
                FuelType fuelType = readEnum(getCsv(record, "fuelType"), FuelType.class, rowLabel + ", fuelType");

                result.add(validateAndBuild(rowLabel, name, x, y, type, enginePower, numberOfWheels,
                        capacity, distanceTravelled, fuelConsumption, fuelType));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalArgumentException("Ошибка чтения CSV: " + e.getMessage(), e);
        }
    }

    private static Vehicle validateAndBuild(
            String rowLabel,
            String name,
            Float x,
            Long y,
            VehicleType type,
            Long enginePower,
            Long numberOfWheels,
            Double capacity,
            Integer distanceTravelled,
            Long fuelConsumption,
            FuelType fuelType
    ) {
        Coordinates coords = new Coordinates();
        coords.setX(x);
        coords.setY(y);

        Vehicle vehicle = new Vehicle();
        vehicle.setName(name);
        vehicle.setCoordinates(coords);
        vehicle.setType(type);
        vehicle.setEnginePower(enginePower);
        vehicle.setNumberOfWheels(numberOfWheels);
        vehicle.setCapacity(capacity);
        vehicle.setDistanceTravelled(distanceTravelled);
        vehicle.setFuelConsumption(fuelConsumption);
        vehicle.setFuelType(fuelType);

        Validator validator = VALIDATOR_FACTORY.getValidator();
        validateBean(validator, coords, rowLabel + " (coordinates)");
        validateBean(validator, vehicle, rowLabel);
        return vehicle;
    }

    private static <T> void validateBean(Validator validator, T bean, String rowLabel) {
        Set<ConstraintViolation<T>> violations = validator.validate(bean);
        if (!violations.isEmpty()) {
            ConstraintViolation<T> first = violations.iterator().next();
            throw new IllegalArgumentException(
                    rowLabel + ", " + first.getPropertyPath() + ": " + first.getMessage());
        }
    }

    private static void checkIntraFileDuplicates(List<Vehicle> list) {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < list.size(); i++) {
            String raw = list.get(i).getName();
            String key = raw.trim().toLowerCase(Locale.ROOT);
            if (!seen.add(key)) {
                throw new IllegalArgumentException(
                        "Дубликат названия в файле (запись #" + (i + 1) + "): '" + raw.trim() + "'");
            }
        }
    }

    private static void requireCsvColumn(Map<String, Integer> headers, String col) {
        if (headers == null || !headers.containsKey(col)) {
            throw new IllegalArgumentException("В CSV отсутствует обязательная колонка '" + col + "'");
        }
    }

    private static String getCsv(CSVRecord record, String col) {
        if (!record.isMapped(col)) {
            return null;
        }
        String val = record.get(col);
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private static String readString(Object val) {
        if (val == null) {
            return null;
        }
        return String.valueOf(val);
    }

    private static Float readFloat(Object val, String label, boolean required) {
        if (isBlank(val)) {
            if (required) {
                throw new IllegalArgumentException(label + ": поле обязательно");
            }
            return null;
        }
        try {
            float parsed = val instanceof Number n ? n.floatValue() : Float.parseFloat(val.toString().trim());
            if (!Float.isFinite(parsed)) {
                throw new IllegalArgumentException(label + ": некорректное число");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + ": ожидается число с плавающей точкой");
        }
    }

    private static Double readDouble(Object val, String label, boolean required) {
        if (isBlank(val)) {
            if (required) {
                throw new IllegalArgumentException(label + ": поле обязательно");
            }
            return null;
        }
        try {
            double parsed = val instanceof Number n ? n.doubleValue() : Double.parseDouble(val.toString().trim());
            if (!Double.isFinite(parsed)) {
                throw new IllegalArgumentException(label + ": некорректное число");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + ": ожидается число");
        }
    }

    private static Long readLong(Object val, String label, boolean required) {
        if (isBlank(val)) {
            if (required) {
                throw new IllegalArgumentException(label + ": поле обязательно");
            }
            return null;
        }
        try {
            BigDecimal bd = new BigDecimal(val.toString().trim());
            return bd.longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(label + ": ожидается целое число");
        }
    }

    private static Integer readInteger(Object val, String label, boolean required) {
        if (isBlank(val)) {
            if (required) {
                throw new IllegalArgumentException(label + ": поле обязательно");
            }
            return null;
        }
        try {
            BigDecimal bd = new BigDecimal(val.toString().trim());
            return bd.intValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(label + ": ожидается целое число");
        }
    }

    private static <E extends Enum<E>> E readEnum(Object val, Class<E> enumClass, String label) {
        if (isBlank(val)) {
            return null;
        }
        String text = val.toString().trim().toUpperCase(Locale.ROOT);
        try {
            return Enum.valueOf(enumClass, text);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(label + ": недопустимое значение '" + val + "'");
        }
    }

    private static boolean isBlank(Object val) {
        return val == null || val.toString().isBlank();
    }
}
