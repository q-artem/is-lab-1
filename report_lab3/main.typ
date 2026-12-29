#import "template.typ": template

#show: template.with(
  title: "Лабораторная работа №3",
  description: "Информационные системы",
  author: [
    Выполнил: \
    Пшеничников Артем Дмитриевич \
    P3307 467205 \
    Преподаватель: \
    Демурчян Владимир Варламович
  ],
  variant: "91234"
)

#set page(paper: "a4", margin: (x: 1.8cm, top: 1.4cm, bottom: 1.6cm), numbering: none)
#set text(lang: "ru", size: 11pt, font: "New Computer Modern")
#outline(title: "Содержание", depth: 2)

#pagebreak()
#set page(numbering: "1")
#counter(page).update(3)
#set par(justify: true, leading: 0.58em, first-line-indent: 1cm, spacing: 0.65em)
#set heading(numbering: "1.")

#show heading.where(level: 1): it => block(above: 12pt, below: 6pt,
  text(size: 13pt, weight: "bold", it))
#show heading.where(level: 2): it => block(above: 9pt, below: 4pt,
  text(size: 11.5pt, weight: "bold", it))
#show heading: set block(sticky: true)

#show table: set text(size: 9pt)
#show table: set par(justify: false, first-line-indent: 0pt, leading: 0.5em)

#show raw.where(block: true): it => block(
  width: 100%, fill: rgb("#f6f6f6"), stroke: 0.5pt + rgb("#dddddd"),
  inset: (x: 7pt, y: 6pt), radius: 2pt, breakable: true,
  text(size: 7.8pt, it),
)
#show raw.where(block: true): set par(justify: false, first-line-indent: (amount: 0pt, all: true), leading: 0.45em)

= Текст задания

Вариант: 91234.

Доработать информационную систему из ЛР №2 следующим образом:

1. Подключить базу данных через пул соединений Apache Commons DBCP2 и описать параметры конфигурации пула в отчете.
2. Добавить L2 JPA-кэш Ehcache с возможностью включать и отключать логирование статистики (`cache hits`, `cache misses`) через CDI Interceptors; описать параметры кэша и их влияние на уровень хранения.
3. Сохранять загруженные файлы импорта в MinIO (или другом S3-совместимом хранилище) и дать возможность скачивать их из таблицы истории импорта.
4. Выполнять сохранение файлов в MinIO транзакционно со вставкой объектов в БД (рекомендуется двухфазный коммит на уровне бизнес-логики).
5. Продемонстрировать корректную работу распределенной транзакции при отказе файлового хранилища, при отказе БД, при `RuntimeException` между обращениями к разным источникам и при параллельных запросах (сценарий JMeter из ЛР №2 должен работать без сбоев).
6. В отчете привести примеры ситуаций при параллельных запросах нескольких пользователей и описать их обработку.
7. После демонстрации остановить приложение и запущенные элементы окружения.

Цель работы — освоить настройку пула соединений, L2-кэша с управляемым логированием и согласованную запись в БД и S3-совместимое хранилище по схеме двухфазного коммита.

= Используемый стек и конфигурация

Приложение собрано на Jakarta EE 10 (CDI, JPA / EclipseLink, Jakarta Faces 4, PrimeFaces 14, WebSocket) и PostgreSQL 16. В `build.gradle` и `pom.xml` добавлены зависимости `commons-dbcp2:2.12.0`, `ehcache:3.10.8` и `minio:8.5.17`. Локально стенд поднимается через `docker-compose.yml` (`postgres:16-alpine`, `pgsty/minio:latest` и GlassFish 7.0.26). На учебном сервере Helios (FreeBSD 14.5 без Docker) вместо MinIO запущен S3-совместимый SeaweedFS 4.59 на порту `24290`, с которым `MinioStorageService` работает без изменений кода.

== Параметры пула Apache Commons DBCP2

Конфигурация пула хранится в `src/main/resources/app.properties` и переопределяется переменными окружения или JVM-свойствами через `AppConfig`. В таблице 1 приведены основные параметры `DbcpDataSourceProvider`.

#figure(
  table(
    columns: (auto, auto, 1fr),
    align: (left, center, left),
    [*Параметр*], [*Значение*], [*Назначение*],
    [`initialSize` / `maxTotal`], [`5` / `20`], [Соединений на старте и максимум одновременно в пуле.],
    [`minIdle` / `maxIdle`], [`2` / `10`], [Диапазон простаивающих соединений.],
    [`maxWaitMs`], [`10000`], [Ожидание свободного соединения (10 с).],
    [`validationQuery`], [`SELECT 1`], [Проверка живости соединения перед выдачей (`testOnBorrow=true`) и в фоне (`testWhileIdle=true`).],
    [`timeBetweenEvictionRunsMs`], [`30000`], [Интервал фоновой проверки простаивающих соединений (30 с).],
    [`minEvictableIdleTimeMs`], [`300000`], [Время простоя до закрытия лишнего соединения (5 мин).],
    [`removeAbandonedOnBorrow`], [`true`], [Возврат зависших соединений через `60` с (`removeAbandonedTimeoutSec`).],
    [`poolPreparedStatements`], [`true`], [Кэш до `50` `PreparedStatement` на соединение.],
    [`defaultAutoCommit`], [`true`], [Оставляет соединение вне транзакции после проверочного `SELECT 1`.],
    [`enableAutoCommitOnReturn`], [`true`], [Сброс `autoCommit` при возврате в пул; `rollbackOnReturn=true` откатывает незавершенную транзакцию.],
    [`defaultTransactionIsolation`], [`READ_COMMITTED`], [Базовый уровень; для записи повышается до `SERIALIZABLE`.]
  ),
  caption: [Конфигурация пула соединений DBCP2]
)

== Параметры L2-кэша Ehcache 3

Собственный кэш EclipseLink отключен (`eclipselink.cache.shared.default=false`), чтобы данные не кэшировались дважды. Области кэша заданы в `src/main/resources/ehcache.xml` (таблица 2). Все четыре сущности помечены `@Cacheable` и реализуют `Serializable`.

#figure(
  table(
    columns: (auto, auto, auto, auto, auto, 1fr),
    align: (left, left, center, center, center, left),
    [*Кэш*], [*Тип*], [*Heap*], [*TTI*], [*TTL*], [*Назначение*],
    [`vehicleCache`], [`Integer -> Vehicle`], [`500`], [`5 мин`], [`10 мин`], [Список и просмотр транспорта.],
    [`coordinatesCache`], [`Long -> Coordinates`], [`200`], [`5 мин`], [`10 мин`], [Справочник координат.],
    [`userCache`], [`Long -> AppUser`], [`100`], [`5 мин`], [`15 мин`], [Учетные записи.],
    [`importOperationCache`], [`Long -> ImportOperation`], [`200`], [`5 мин`], [`10 мин`], [История импорта.]
  ),
  caption: [Области L2-кэша в `ehcache.xml`]
)

Параметр `heap` ограничивает число записей в памяти JVM и защищает от неконтролируемого роста расхода ОЗУ. `tti` (time-to-idle) выгружает объекты, к которым не обращались 5 минут, а `ttl` (time-to-live) ограничивает максимальное время жизни записи даже при частых чтениях.

= Ход работы

Из `web.xml` удален встроенный `<data-source>` GlassFish, а `persistence.xml` переведен в режим `RESOURCE_LOCAL`. Экземпляр `BasicDataSource` из `DbcpDataSourceProvider` передается в `JpaProducer` как `jakarta.persistence.nonJtaDataSource`, и его же использует `SchemaInitializer`. На первых прогонах выявилась проблема: при `defaultAutoCommit=false` и `testOnBorrow=true` запрос `SELECT 1` открывал в PostgreSQL транзакцию, из-за чего `SET TRANSACTION ISOLATION LEVEL SERIALIZABLE` падал с ошибкой `must be called before any query`. Переключение на `defaultAutoCommit=true` решило проблему; в `SchemaInitializer` добавлен явный `connection.setAutoCommit(false)` перед выполнением `schema.sql` и `commit()` после него.

Кэшем управляет `EhcacheManagerProvider`. При чтении и записи он копирует объекты через сериализацию, чтобы изменения в JSF-форме не портили закэшированный экземпляр. Во время транзакции записи (`tx.isWriteTxActive()`) репозитории читают напрямую из `EntityManager`, а `evict`/`clear` и рассылка WebSocket-события `DataChanged` срабатывают только после успешного `commit()`.

Для логирования попаданий и промахов добавлена связка `@LogCacheStats` и `CacheStatsInterceptor` (`@Interceptor @Priority(APPLICATION)`). Интерцептор оборачивает методы чтения репозиториев, сравнивает счетчики `DefaultStatisticsService` до и после вызова и пишет строку вида `L2 Cache [VehicleRepository.find()] +1 hit, +0 miss` в лог и в буфер последних 50 записей. На странице `/cache.xhtml` можно включать и отключать логирование без перезапуска, очищать кэш, смотреть метрики DBCP2 и доступность MinIO.

Для хранения файлов импорта в `import_operation` добавлен столбец `file_key VARCHAR(512)`. На `/import.xhtml` у каждой успешной операции появилась кнопка скачивания с проверкой прав (администратор видит и скачивает все файлы, обычный пользователь только свои). Для администратора также добавлен флажок `simulateFault`, который выбрасывает `RuntimeException` между БД и MinIO.

Согласованность между PostgreSQL и MinIO реализована в `TwoPhaseImportCoordinator` и интерфейсе `TwoPhaseParticipant`:

1. Каждой попытке импорта назначается `txId` (UUID) и два ключа: `staging/<txId>/<filename>` и `imports/<txId>/<filename>`.
2. `DbImportParticipant.prepare()` открывает транзакцию `SERIALIZABLE`, записывает `Vehicle`, `Coordinates` и `ImportOperation(SUCCESS, fileKey)` и вызывает `em.flush()`.
3. Если включен `simulateFault`, выбрасывается `RuntimeException`.
4. `MinioImportParticipant.prepare()` загружает файл в `stagingKey` и проверяет его через `statObject`.
5. `MinioImportParticipant.commit()` копирует объект в `finalKey` и удаляет `stagingKey`.
6. `DbImportParticipant.commit()` фиксирует транзакцию БД, после чего запускаются сброс кэша и WebSocket-уведомление.
7. При любом исключении координатор вызывает `rollback()` у всех подготовленных или зафиксированных участников: из MinIO удаляются оба ключа (`stagingKey` и `finalKey`), в БД выполняется откат, а в отдельной транзакции сохраняется запись `FAILED`.

Порядок `minio.commit()` перед `db.commit()` выбран намеренно. Если БД зафиксировать первой и потерять сеть до MinIO, в истории останется битая ссылка на несуществующий файл. В обратном порядке сбой `db.commit()` оставляет возможность идемпотентно удалить оба ключа из MinIO.

= UML-диаграммы

На рисунке 1 показана структура пакетов и связи приложения с PostgreSQL (через DBCP2), Ehcache 3 и MinIO.

#figure(
  image("uml_packages.svg", width: 96%),
  caption: [Диаграмма пакетов]
)

На рисунке 2 приведена диаграмма классов.

#figure(
  image("uml_classes.svg", width: 100%),
  caption: [Диаграмма классов]
)

= Исходный код

Исходный код проекта находится в каталоге `src/main/java/ru/ifmo/is/` локального репозитория (`git` ветка `master`, на удаленный GitHub коммиты ЛР №3 не отправлялись). Ниже приведена основная логика координатора двухфазного коммита (`TwoPhaseImportCoordinator.java`):

```java
public void execute(String txId, TwoPhaseParticipant dbPart,
                    TwoPhaseParticipant storagePart, boolean simulateServerFault) {
    boolean dbPrepared = false, storagePrepared = false, storageCommitted = false;
    try {
        dbPart.prepare();
        dbPrepared = true;
        if (simulateServerFault) {
            throw new RuntimeException(
                "Симулированная ошибка бизнес-логики между БД и файловым хранилищем");
        }
        storagePart.prepare();
        storagePrepared = true;

        storagePart.commit();
        storageCommitted = true;
        dbPart.commit();
    } catch (RuntimeException ex) {
        if (storageCommitted || storagePrepared) safeRollback(txId, storagePart);
        if (dbPrepared) safeRollback(txId, dbPart);
        throw ex;
    }
}
```

= Результаты

Модульные тесты `TwoPhaseImportCoordinatorTest` (5 сценариев с мок-участниками) и сборка `lab3.war` прошли успешно. Затем приложение проверено вживую на Docker-стеке (`postgres:16-alpine`, `pgsty/minio:latest`, GlassFish 7.0.26).

Проверка L2-кэша на `/cache.xhtml`: после очистки кэша и двух вызовов `openView` счетчики показали `Hits=3, Misses=2`, а в журнале появились записи `L2 Cache [VehicleRepository.find()] +0 hit, +1 miss` и `+1 hit, +0 miss`. После отключения логирования повторный `openView` новых строк не добавил (`4 -> 4`). На `/cache.xhtml` отображались `initialSize: 5`, `maxTotal: 20` и статус `MinIO: ДОСТУПЕН`.

В таблице 3 собраны результаты сквозной проверки 2PC. Для отказа БД именно на фазе `COMMIT` (уже после `flush()` и `minio.commit()`) использовался временный отложенный триггер `CONSTRAINT TRIGGER ... DEFERRABLE INITIALLY DEFERRED` на таблице `vehicle`; после теста он был удален.

#figure(
  table(
    columns: (1.2fr, 0.55fr, 0.55fr, 0.7fr, 1.6fr),
    align: (left, center, center, center, left),
    [*Сценарий*], [*БД*], [*MinIO*], [*Статус*], [*Результат*],
    [Успешный импорт YAML], [`7 -> 9`], [`0 -> 1`], [`SUCCESS`], [Файл сохранен в `imports/<txId>/vehicles_valid.yaml`; скачивание вернуло 417 байт.],
    [`RuntimeException` между БД и MinIO], [`9 -> 9`], [`1 -> 1`], [`FAILED`], [Транзакция БД откачена, обращение к MinIO не выполнялось.],
    [Остановка MinIO (`lab3-minio`)], [`9 -> 9`], [`—`], [`FAILED`], [Ошибка `No route to host` на `prepare()` (ожидание таймаута ~60 с), 0 строк добавлено.],
    [Отказ БД на фазе `COMMIT`], [`9 -> 9`], [`1 -> 1`], [`FAILED`], [Триггер сработал после `minio.commit()`; `rollback()` удалил оба ключа, сирот нет.]
  ),
  caption: [Результаты проверки распределенной транзакции]
)

При параллельной работе нескольких пользователей возникают четыре типовые ситуации:

- Гонка уникальности (Write Skew) при одновременном создании `Vehicle` с одинаковым именем без `UNIQUE` в БД. Все операции записи идут в `SERIALIZABLE`; при `SQLSTATE 40001` транзакция повторяется до 3 раз (`TxExecutor`, `ImportService`), и повторный проход возвращает бизнес-ошибку дубликата.
- Одновременное изменение и удаление одной записи. Внутри транзакции конфликт ловит `SERIALIZABLE`, а между HTTP-запросами (пока форма открыта) срабатывает оптимистичная блокировка `@Version` без автоматического повтора.
- Параллельный импорт одного файла (`vehicles_conflict.yaml`). У каждого потока свой UUID `txId` в ключах `staging/` и `imports/`, поэтому откатившийся поток не удаляет файл победителя.
- Чтение кэша во время незафиксированной записи. Пишущие транзакции обходят Ehcache, а `evict`/`clear` вызываются только после `commit()`.

Сценарий Apache JMeter `lab2_concurrency.jmx` запущен против `/lab3` без изменений: `73` HTTP-запроса за `5 с` (`13.4/с`), среднее время `60 мс`, минимум `11 мс`, максимум `203 мс`, `0` ошибок (`105` строк в JTL со средним `56.3 мс`). В таблице `vehicle` остались `2` записи из YAML, `2` из CSV, `0` из невалидного YAML, ровно `1` запись `RaceUnique-20261221221541` и ровно `1` `JMeter-Conflict-Ship`. В `import_operation` зафиксированы `3 SUCCESS` и `3 FAILED`, в MinIO лежат `3` файла в `imports/` и `0` в `staging/`.

На Helios приложение также развернуто и проверено через временный SSH-туннель с SeaweedFS: `/lab3/cache.xhtml` показал доступность S3, тестовый YAML импортировался и скачался без искажений (`210` байт), `simulateFault` откатил операцию. Тестовые строки были удалены. После локальных проверок все временные Docker-контейнеры (`lab3-pg`, `lab3-minio`, `lab3-gf`) и сеть `lab3-net` удалены.

#pagebreak()

= Вывод

1. Перевод `persistence.xml` в `RESOURCE_LOCAL` позволяет направить все обращения JPA и инициализацию схемы через DBCP2, но требует согласованной работы `defaultAutoCommit` и `validationQuery`: при `defaultAutoCommit=false` проверочный `SELECT 1` в PostgreSQL блокирует последующий `SET TRANSACTION ISOLATION LEVEL SERIALIZABLE`.
2. Использование Ehcache 3 с отключенным кэшем EclipseLink и ограниченными `heap`, `tti` и `ttl` дает предсказуемый расход памяти и корректные метрики `hits`/`misses`, если пишущие транзакции обходят кэш, а инвалидация выполняется после `commit()`.
3. Выполнение `minio.commit()` перед `db.commit()` и разделение ключей на `staging/<txId>/` и `imports/<txId>/` исключают битые ссылки в БД и коллизии при параллельном импорте. Ограничение схемы проявляется при жесткой остановке JVM (`kill -9`) между шагами `commit()`: блок `catch` не выполнится, и в S3 останется файл без ссылки в БД. В таком случае нужен фоновый сборщик мусора, сверяющий ключи бакета с `import_operation.file_key`.
4. При остановке MinIO клиент OkHttp по умолчанию ждет таймаут около 60 секунд до возврата `No route to host`; для быстрого отказа на стенде стоит задать короткие `connectTimeout` и `readTimeout`.
5. Прогон сценария JMeter из ЛР №2 прошел без ошибок (`73` запроса, среднее `60 мс`, `0%` ошибок) с полным совпадением `3` успешных операций импорта и `3` объектов в MinIO.
