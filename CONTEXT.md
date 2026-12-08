# ИС, лаба 1, вариант 96823 — контекст для продолжения

## Что это
Jakarta EE 10 веб-приложение: CRUD для `Vehicle` и `Coordinates`, хранение в PostgreSQL через JPA/EclipseLink,
UI на JSF (Jakarta Faces 4) + PrimeFaces 14. Текст задания — в `Информационные_системы_...pdf` рядом.

## Что сделано и проверено
- `mvn package` проходит, получается `target/lab1.war`.
- `schema.sql` (таблицы с CHECK/FK + 5 функций) прогнан на локальном Postgres 16: функции возвращают верные
  результаты, ограничения срабатывают, повторный запуск идемпотентен.
- JPA-маппинг и нативные вызовы функций (`SELECT * FROM fn(?1)` с result class) проверены EclipseLink 4.0.4
  в RESOURCE_LOCAL режиме на той же базе. Bean Validation с русскими сообщениями работает.
- XHTML well-formed, все `p:`-теги есть в taglib PrimeFaces 14.

## Что НЕ проверялось
- Деплой на сервер приложений и работа UI в браузере. Ни разу не поднималось.
- Подключение к кафедральной БД.

## Структура
```
pom.xml                               war, Java 17, PrimeFaces 14 (jakarta), postgresql, lombok
src/main/java/ru/ifmo/is/
  model/        Vehicle, Coordinates, VehicleType, FuelType   (JPA-сущности, Bean Validation)
  repository/   VehicleRepository, CoordinatesRepository     (EntityManager, JPQL, native-запросы к функциям)
  service/      VehicleService, CoordinatesService           (@Transactional, проверки перед удалением)
  web/          VehicleBean, CoordinatesBean, OperationsBean (@Named @ViewScoped), Messages (growl-хелпер)
  config/       SchemaInitializer                            (применяет schema.sql при старте приложения)
src/main/resources/
  META-INF/persistence.xml   PU "studs", JTA, datasource java:app/jdbc/studs, ddl-generation=none
  schema.sql                 таблицы + функции
  ValidationMessages.properties  русские тексты ошибок валидации
src/main/webapp/
  WEB-INF/web.xml            FacesServlet, <data-source> с логином/паролем к БД  <-- ЗАПОЛНИТЬ
  WEB-INF/beans.xml, WEB-INF/template.xhtml (меню + growl)
  index.xhtml                таблица Vehicle (пагинация/сортировка/фильтры), диалоги создания/редактирования/просмотра
  coordinates.xhtml          таблица Coordinates + диалог
  operations.xhtml           5 спецопераций, каждая в своей форме
```

## Как запустить
1. Сервер: **Payara 6 Community** (full или web) или GlassFish 7 — в них EclipseLink и Faces из коробки.
   WildFly не брать: там Hibernate, EclipseLink придётся прикручивать отдельно.
2. В `web.xml` в `<data-source>` вписать `<user>` и `<password>` (логин от helios).
   Хост `pg` виден только с helios. Для локальной разработки — туннель:
   `ssh -L 5432:pg:5432 sXXXXXX@helios.cs.ifmo.ru -p 2222` и в web.xml `<server-name>localhost</server-name>`.
3. `mvn package` → `asadmin deploy target/lab1.war` (или через консоль http://localhost:4848).
4. http://localhost:8080/lab1/

Схема применяется автоматически при старте (`SchemaInitializer`, лог: "schema.sql applied").
Если не применилась — руками: `psql -h pg -d studs -U sXXXXXX -f src/main/resources/schema.sql`.

## Принятые решения
- `Coordinates` — отдельная сущность/таблица, `Vehicle -> Coordinates` ManyToOne. В форме Vehicle можно выбрать
  существующие координаты из списка или поставить галку и ввести новые x/y.
- Правило "нельзя удалить, если есть связанные объекты" реализовано для Coordinates: если на них ссылается
  хоть один Vehicle, `CoordinatesService.delete` бросает исключение, пользователь видит сообщение.
  Удаление Vehicle всегда разрешено (на него никто не ссылается). FK в БД подстраховывает.
- id генерирует БД (`SERIAL`/`BIGSERIAL`, `GenerationType.IDENTITY`), creationDate ставится в `@PrePersist`.
- `ddl-generation=none`: таблицы создаются из `schema.sql`, потому что EclipseLink не умеет CHECK-ограничения,
  а они нужны "на уровне БД" по заданию.
- `shared-cache-mode=NONE`: чтобы native-удаление через функцию и правки других пользователей не давали
  устаревших данных из кэша второго уровня.
- Синхронизация между клиентами — `p:poll interval="3"` на страницах с таблицами (не WebSocket).
- Фильтрация/сортировка/пагинация — средствами `p:dataTable`, список грузится целиком (не LazyDataModel).
- Визуализация объектов (область с отрисовкой) не делалась — в задании "при её реализации".
- Lombok для геттеров/сеттеров. Для UML в IntelliJ нужен плагин Lombok (обычно уже стоит).
- Примитивные поля (`capacity`, `distanceTravelled`, `fuelConsumption`) помечены `required="true"` в XHTML,
  иначе пустой ввод превращается в 0 и ошибка приходит только из БД.
- Дробные числа в форме вводятся через точку (стандартные JSF-конвертеры не зависят от локали).

## Что проверить первым после деплоя
1. Лог сервера: деплой без ошибок, "schema.sql applied".
2. Создать Coordinates на странице "Координаты", создать Vehicle с выбором существующих и с новыми координатами.
3. Невалидный ввод: пустое имя, enginePower=0, x=-340, y=-535 — сообщения рядом с полями, диалог не закрывается.
4. Удалить используемые координаты — должна быть ошибка в growl.
5. Все пять спецопераций.
6. Две вкладки браузера: изменение в одной появляется в другой через ~3 с.
7. Фильтр по названию (неполное совпадение), сортировка, пагинация при >10 записях.

## Возможные грабли
- Payara не находит `PGSimpleDataSource`: положить `postgresql-42.7.4.jar` в `glassfish/domains/domain1/lib/`
  и перезапустить домен (сейчас драйвер лежит внутри WAR, обычно этого достаточно).
- Диалог закрывается после ошибки сохранения или не показывает ошибки: проверить, что обновляется
  `vehicleContent`, а не сам `p:dialog`.
- Фильтр таблицы сбрасывается при poll — перейти на `LazyDataModel` или убрать `update` таблицы из poll
  и обновлять через `p:remoteCommand`.
- `@ViewScoped` должен быть из `jakarta.faces.view`, не из `jakarta.faces.bean`.
- Если EclipseLink ругается на BV при старте — убедиться, что на сервере есть Hibernate Validator (в Payara есть).

## Для отчёта
- UML классов и пакетов: IntelliJ → ПКМ по пакету `ru.ifmo.is` → Diagrams → Show Diagram.
- Вопросы к защите — в pdf задания (шаблоны, Jakarta EE, CDI, ORM/EclipseLink vs Hibernate, JPA, Jakarta Data,
  Spring/Spring Boot/Spring Data).
