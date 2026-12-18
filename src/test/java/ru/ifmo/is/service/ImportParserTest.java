package ru.ifmo.is.service;

import org.junit.jupiter.api.Test;
import ru.ifmo.is.model.FuelType;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ImportParserTest {

    @Test
    void parsesYamlListWithNestedCoordinates() {
        String yaml = """
                - name: "Лада Веста"
                  coordinates:
                    x: 10.5
                    y: 20
                  type: CAR
                  enginePower: 106
                  numberOfWheels: 4
                  capacity: 5.0
                  distanceTravelled: 12000
                  fuelConsumption: 8
                  fuelType: KEROSENE
                - name: "Комета"
                  coordinates:
                    x: -100.0
                    y: -500
                  enginePower: 500
                  capacity: 12.5
                  distanceTravelled: 900
                  fuelConsumption: 25
                """;
        List<Vehicle> list = ImportParser.parse("vehicles.yaml", yaml.getBytes(StandardCharsets.UTF_8));
        assertEquals(2, list.size());
        assertEquals("Лада Веста", list.get(0).getName());
        assertEquals(10.5f, list.get(0).getCoordinates().getX());
        assertEquals(20L, list.get(0).getCoordinates().getY());
        assertEquals(VehicleType.CAR, list.get(0).getType());
        assertEquals(FuelType.KEROSENE, list.get(0).getFuelType());
        assertNull(list.get(1).getType());
        assertNull(list.get(1).getNumberOfWheels());
        assertNull(list.get(1).getFuelType());
    }

    @Test
    void parsesCsvWithBomAndOptionalColumns() {
        String csv = "\uFEFFname,x,y,type,enginePower,numberOfWheels,capacity,distanceTravelled,fuelConsumption,fuelType\n"
                + "Волга,12.5,33,CAR,95,4,5.0,50000,11,KEROSENE\n"
                + "Метеор,-10.0,15,,800,,20.0,1500,40,\n";
        List<Vehicle> list = ImportParser.parse("data.csv", csv.getBytes(StandardCharsets.UTF_8));
        assertEquals(2, list.size());
        assertEquals("Волга", list.get(0).getName());
        assertEquals(12.5f, list.get(0).getCoordinates().getX());
        assertEquals(33L, list.get(0).getCoordinates().getY());
        assertNull(list.get(1).getType());
        assertNull(list.get(1).getNumberOfWheels());
        assertNull(list.get(1).getFuelType());
    }

    @Test
    void rejectsOutOfRangeCoordinates() {
        String yaml = """
                - name: "BadCoords"
                  coordinates:
                    x: -340
                    y: 0
                  enginePower: 10
                  capacity: 1.0
                  distanceTravelled: 10
                  fuelConsumption: 1
                """;
        assertThrows(IllegalArgumentException.class,
                () -> ImportParser.parse("bad.yml", yaml.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsIntraFileDuplicateNamesCaseInsensitive() {
        String csv = """
                name,x,y,enginePower,capacity,distanceTravelled,fuelConsumption
                Rocket,1.0,2,100,2.0,10,5
                 rocket ,3.0,4,120,3.0,20,6
                """;
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ImportParser.parse("dup.csv", csv.getBytes(StandardCharsets.UTF_8)));
        assertTrue(ex.getMessage().contains("Дубликат"));
    }

    @Test
    void rejectsUnsupportedExtension() {
        assertThrows(IllegalArgumentException.class,
                () -> ImportParser.parse("bad.json", "[]".getBytes(StandardCharsets.UTF_8)));
    }
}
