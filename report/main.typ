#import "template.typ": *

#show: template.with(
  title: "Лабораторная работа №1",
  subject: "Информационные системы",
  variant: "96823",
  author: "Пшеничников Артём Дмитриевич",
  group: "P3307",
  isu: "467205",
  teacher: "Демурчян Владимир Варламович"
)

#outline(title: "Содержание", depth: 2)

= Текст задания

*Вариант:* 96823

Реализовать информационную систему, которая позволяет взаимодействовать с объектами класса `Vehicle`:

```java
public class Vehicle {
    private Integer id; // > 0, уникальное, генерируется автоматически
    private String name; // не null, не пустое
    private Coordinates coordinates; // не null
    private java.time.LocalDateTime creationDate; // не null, автогенерация
    private VehicleType type; // может быть null
    private Long enginePower; // не null, > 0
    private Long numberOfWheels; // может быть null, > 0
    private double capacity; // > 0
    private int distanceTravelled; // > 0
    private long fuelConsumption; // > 0
    private FuelType fuelType; // может быть null
}

public class Coordinates {
    private Float x; // не null, > -340
    private Long y; // не null, > -535
}

public enum VehicleType { CAR, HELICOPTER, SUBMARINE, SPACESHIP; }
public enum FuelType { KEROSENE, ELECTRICITY, MANPOWER, PLASMA; }
```

== Основные требования к системе:
- Реализация CRUD-операций (`Create`, `Read`, `Update`, `Delete`) над объектами `Vehicle` и `Coordinates` в отдельных интерфейсах/окнах.
- Отображение списка объектов на главном экране в виде таблицы со всеми атрибутами, поддержкой пагинации, фильтрации (по неполному совпадению) и сортировки по колонкам.
- Синхронизация изменений между авторизованными клиентами в реальном времени.
- Защита целостности связей: при попытке удаления координат, с которыми связан хотя бы один транспортный объект, операция блокируется с понятным сообщением об ошибке.
- Реализация 5 специальных операций на уровне хранимых функций СУБД (PostgreSQL), вызываемых из бизнес-логики:
  1. Удалить все объекты с заданным `fuelConsumption`.
  2. Вернуть количество объектов с `fuelConsumption > X`.
  3. Вернуть список объектов с `fuelConsumption > X`.
  4. Найти все транспортные средства заданного типа (`VehicleType`).
  5. Найти все транспортные средства с числом колёс в заданном диапазоне $[min, max]$.
- Стек технологий: Jakarta EE 10, CDI beans, JPA + EclipseLink, PostgreSQL, JSF 4 + PrimeFaces 14.

= Архитектура приложения и технические решения

Приложение построено в соответствии с многоуровневой архитектурой корпоративных систем:

1. *Уровень представления (Presentation Layer / Web):*
   Реализован на базе Jakarta Faces 4 (JSF) и библиотеки компонентов PrimeFaces 14. Контроллеры (`VehicleBean`, `CoordinatesBean`, `OperationsBean`) являются CDI-бинами со скоупом `@ViewScoped`, что обеспечивает сохранение состояния на время взаимодействия пользователя с конкретным экраном. Для оповещения об изменениях и синхронизации между клиентами используется компонент `p:poll` с интервалом опроса 3 секунды.

2. *Уровень бизнес-логики (Service Layer):*
   Представлен классами `VehicleService` и `CoordinatesService` с аннотациями `@ApplicationScoped` и `@Transactional`. Сервисный слой инкапсулирует бизнес-правила (включая проверку отсутствия связей перед удалением координат) и управляет границами JTA-транзакций.

3. *Уровень доступа к данным (Repository / DAO Layer):*
   Классы `VehicleRepository` и `CoordinatesRepository` взаимодействуют с `EntityManager` (провайдер EclipseLink). Для типовых операций применяются методы `persist`, `merge`, `remove`, `find` и JPQL-запросы, а для специальных операций — нативные вызовы хранимых функций PostgreSQL (`createNativeQuery`).

4. *Уровень хранения данных (Database Layer):*
   Реляционная СУБД PostgreSQL. Ограничения целостности (`CHECK`, `NOT NULL`, `REFERENCES`) дублируются на уровнях Bean Validation и DDL-схемы. Автогенерация первичных ключей возложена на базу данных (`IDENTITY` / `SERIAL`).

= UML-диаграммы разработанного приложения

== Диаграмма пакетов

На рисунке 1 представлена модульная структура разработанного приложения, отображающая разделение на логические уровни и зависимости между пакетами.

#figure(
  image("uml_packages.svg", width: 90%),
  caption: [Диаграмма пакетов информационной системы]
)

== Диаграмма классов

На рисунке 2 представлена детальная UML-диаграмма классов системы, включающая сущности, репозитории, сервисы и веб-компоненты.

#figure(
  image("uml_classes.svg", width: 100%),
  caption: [UML-диаграмма классов информационной системы]
)

= Описание реализации и исходный код

Проект имеет стандартную структуру Maven / Gradle для Jakarta EE Web Archive (`war`).

== Структура проекта

```text
lab1/
├── build.gradle / pom.xml
├── src/
│   ├── main/
│   │   ├── java/ru/ifmo/is/
│   │   │   ├── config/SchemaInitializer.java
│   │   │   ├── model/Vehicle.java, Coordinates.java, ...
│   │   │   ├── repository/VehicleRepository.java, CoordinatesRepository.java
│   │   │   ├── service/VehicleService.java, CoordinatesService.java
│   │   │   └── web/VehicleBean.java, CoordinatesBean.java, OperationsBean.java, Messages.java
│   │   ├── resources/
│   │   │   ├── META-INF/persistence.xml
│   │   │   ├── schema.sql
│   │   │   └── ValidationMessages.properties
│   │   └── webapp/
│   │       ├── WEB-INF/web.xml, beans.xml, template.xhtml
│   │       ├── index.xhtml
│   │       ├── coordinates.xhtml
│   │       └── operations.xhtml
```

== Схема базы данных и хранимые функции (`schema.sql`)

```sql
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

CREATE OR REPLACE FUNCTION find_vehicles_by_wheels_range(min_w BIGINT, max_w BIGINT) RETURNS SETOF vehicle AS $$
    SELECT * FROM vehicle WHERE number_of_wheels BETWEEN min_w AND max_w ORDER BY id;
$$ LANGUAGE sql;
```

== Сущность `Vehicle`

```java
@Entity
@Table(name = "vehicle")
@Getter @Setter
public class Vehicle implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @NotNull
    @ManyToOne(optional = false)
    @JoinColumn(name = "coordinates_id", nullable = false)
    private Coordinates coordinates;

    @Column(name = "creation_date", nullable = false, updatable = false)
    private LocalDateTime creationDate;

    @Enumerated(EnumType.STRING)
    private VehicleType type;

    @NotNull @Positive
    @Column(name = "engine_power", nullable = false)
    private Long enginePower;

    @Positive
    @Column(name = "number_of_wheels")
    private Long numberOfWheels;

    @Positive
    @Column(nullable = false)
    private double capacity;

    @Positive
    @Column(name = "distance_travelled", nullable = false)
    private int distanceTravelled;

    @Positive
    @Column(name = "fuel_consumption", nullable = false)
    private long fuelConsumption;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type")
    private FuelType fuelType;

    @PrePersist
    void onCreate() {
        creationDate = LocalDateTime.now();
    }
}
```

== Вызов функций БД в `VehicleRepository`

```java
public int deleteByFuelConsumption(long value) {
    Object result = em.createNativeQuery("SELECT delete_vehicles_by_fuel_consumption(?1)")
            .setParameter(1, value)
            .getSingleResult();
    return ((Number) result).intValue();
}

public List<Vehicle> findFuelConsumptionGreaterThan(long value) {
    return em.createNativeQuery("SELECT * FROM find_vehicles_fuel_consumption_gt(?1)", Vehicle.class)
            .setParameter(1, value)
            .getResultList();
}
```

= Выводы по работе

В ходе выполнения лабораторной работы была спроектирована и реализована многоуровневая корпоративная информационная система на базе платформы Jakarta EE 10.

В процессе разработки:
1. Освоены принципы создания слабосвязанных архитектур с разделением ответственности между слоями представления (JSF + PrimeFaces), бизнес-логики (`@Transactional` сервисы), доступа к данным (JPA/EclipseLink репозитории) и реляционного хранилища (PostgreSQL).
2. Реализована объектно-реляционная модель с валидацией как на уровне JPA сущностей (Bean Validation), так и на уровне DDL-ограничений СУБД (`CHECK`, `REFERENCES`, `NOT NULL`).
3. Разработаны и интегрированы хранимые процедуры PostgreSQL на языках SQL и PL/pgSQL для выполнения специализированных операций выборки и модификации данных с маппингом результатов на JPA-сущности.
4. Обеспечена согласованность пользовательских интерфейсов при параллельной работе клиентов с помощью автоматического опроса сервера и валидации состояния сущностей при операциях обновления и удаления.
