#import "template.typ": *

#show: template.with(
  title: "Лабораторная работа №3",
  subject: "Информационные системы",
  variant: "91234",
  author: "Пшеничников Артем Дмитриевич",
  group: "P3307",
  isu: "467205",
  teacher: "Демурчян Владимир Варламович"
)

#outline(title: "Содержание", depth: 2)

#pagebreak()
#set page(numbering: "1")
#counter(page).update(3)
#show table: set text(size: 9.2pt)
#show table: set par(justify: false, first-line-indent: 0pt, leading: 0.55em)
#show raw.where(block: true): set text(size: 8pt)
#show raw.where(block: true): set par(justify: false, first-line-indent: (amount: 0pt, all: true), leading: 0.48em)

= Текст задания

*Вариант:* 91234

Доработать информационную систему из лабораторной работы №2 следующим образом:

1. Осуществить подключение к базе данных через Connection Pool:
   - использовать Apache Commons DBCP2;
   - в отчете описать параметры конфигурации, которые использовались для настройки пула соединений.
2. Добавить L2 JPA Cache:
   - в качестве реализации использовать Ehcache;
   - реализовать в приложении возможность включения и отключения логирования статистики использования L2-кэша (`cache hits`, `cache misses`) при помощи CDI Interceptors (для Jakarta EE);
   - в отчете описать параметры конфигурации L2-кэша и их влияние на уровень хранения.
3. Реализовать сохранение загруженных для импорта файлов в файловом хранилище MinIO (или другом S3-совместимом хранилище). Поднять и настроить MinIO самостоятельно; загруженные файлы должны быть доступны для скачивания из таблицы истории импорта.
4. Сохранение файлов в MinIO должно выполняться транзакционно по отношению к вставке объектов в БД при импорте (рекомендуется собственная реализация двухфазного коммита на уровне бизнес-логики).
5. Продемонстрировать корректность распределенной транзакции в условиях:
   - отказа файлового хранилища (БД продолжает работать);
   - отказа БД (файловое хранилище продолжает работать);
   - ошибки бизнес-логики сервера (`RuntimeException` между запросами в разные источники данных);
   - параллельных запросов нескольких пользователей (сценарий JMeter из ЛР №2 должен корректно отрабатывать).
6. В отчете привести примеры ситуаций при параллельных запросах нескольких пользователей и описать, как реализация их обрабатывает.
7. После демонстрации остановить приложение и все запущенные элементы окружения.

= Архитектура и конфигурация подсистем хранения

Система построена на стеке Jakarta EE 10 (CDI, JPA / EclipseLink, Jakarta Faces 4 + PrimeFaces 14, Jakarta WebSocket), PostgreSQL 16 и S3-совместимом хранилище MinIO (`pgsty/minio`). Все новые зависимости добавлены в `build.gradle` и `pom.xml`: `commons-dbcp2:2.12.0`, `ehcache:3.10.8`, `minio:8.5.17`.

== Пул соединений Apache Commons DBCP2

В ЛР №2 использовался встроенный пул контейнера GlassFish, описанный через `<data-source>` в `web.xml`. В ЛР №3 `<data-source>` удален, а единица постоянства `studs` в `persistence.xml` переведена в режим `transaction-type="RESOURCE_LOCAL"`. `DbcpDataSourceProvider` создает единый экземпляр `BasicDataSource`, который передается как `jakarta.persistence.nonJtaDataSource` в `JpaProducer` и используется в `SchemaInitializer` при накате `schema.sql`. Таким образом, все обращения приложения к PostgreSQL проходят через Apache Commons DBCP2.

Конфигурация вынесена в `src/main/resources/app.properties` с возможностью переопределения через переменные окружения (`AppConfig`).

#figure(
  table(
    columns: (auto, auto, 1fr),
    align: (left, center, left),
    [*Параметр*], [*Значение*], [*Назначение*],
    [`initialSize`], [`5`], [Число соединений, открываемых при старте пула; снижает задержку первых запросов.],
    [`maxTotal`], [`20`], [Максимальное число одновременно занятых и простаивающих соединений в пуле.],
    [`minIdle` / `maxIdle`], [`2` / `10`], [Целевой диапазон простаивающих соединений: не менее 2 горячих и не более 10 без закрытия.],
    [`maxWaitMs`], [`10000`], [Максимальное ожидание свободного соединения (10 с) до выброса исключения.],
    [`validationQuery`], [`SELECT 1`], [Легкий SQL-запрос для проверки живости соединения PostgreSQL.],
    [`testOnBorrow`], [`true`], [Проверять соединение перед выдачей приложению; защищает от оборванных сокетов.],
    [`testWhileIdle`], [`true`], [Периодическая проверка простаивающих соединений фоновым потоком eviction.],
    [`timeBetweenEvictionRunsMs`], [`30000`], [Интервал запуска фоновой проверки пула (30 с).],
    [`minEvictableIdleTimeMs`], [`300000`], [Порог простоя (5 мин), после которого лишнее соединение закрывается.],
    [`removeAbandonedOnBorrow`], [`true`], [Принудительный возврат «утекших» соединений при нехватке мест в пуле.],
    [`removeAbandonedTimeoutSec`], [`60`], [Таймаут, после которого занятое соединение считается брошенным (60 с).],
    [`poolPreparedStatements`], [`true`], [Кэширование `PreparedStatement` на уровне соединений пула.],
    [`maxOpenPreparedStatements`], [`50`], [Максимум кэшируемых подготовленных выражений на одно соединение.],
    [`defaultAutoCommit`], [`true`], [Обязательно `true` для связки `testOnBorrow=true` + PostgreSQL: проверочный `SELECT 1` не оставляет открытую транзакцию до `SET TRANSACTION ISOLATION LEVEL SERIALIZABLE`.],
    [`enableAutoCommitOnReturn`], [`true`], [Возвращает соединение в режим `autoCommit=true` при возврате в пул.],
    [`rollbackOnReturn`], [`true`], [Автоматически откатывает незавершенную транзакцию при возврате соединения.],
    [`defaultTransactionIsolation`], [`READ_COMMITTED`], [Базовый уровень изоляции; для мутирующих операций явно повышается до `SERIALIZABLE`.]
  ),
  caption: [Параметры конфигурации пула соединений Apache Commons DBCP2]
)

Во время сквозного тестирования выявилась важная особенность работы DBCP2 с PostgreSQL: при `defaultAutoCommit=false` и `testOnBorrow=true` проверочный запрос `SELECT 1` неявно открывает транзакцию, из-за чего следующий вызов `SET TRANSACTION ISOLATION LEVEL SERIALIZABLE` завершается ошибкой `must be called before any query`. Переключение на `defaultAutoCommit=true` вместе с `enableAutoCommitOnReturn=true` и `rollbackOnReturn=true` полностью устранило проблему; в `SchemaInitializer` при этом добавлен явный вызов `connection.setAutoCommit(false)` перед выполнением скрипта и `connection.commit()` после него.

== L2 JPA-кэш Ehcache 3 и CDI-интерцептор

Встроенный общий кэш EclipseLink отключен (`eclipselink.cache.shared.default=false`), чтобы исключить двойное кэширование и расхождение данных. Вместо него подключен Ehcache 3.10.8, настраиваемый файлом `src/main/resources/ehcache.xml`, а все четыре сущности помечены `@Cacheable` и реализуют `Serializable`.

#figure(
  table(
    columns: (auto, auto, 0.7fr, 0.7fr, 0.7fr, 1.5fr),
    align: (left, left, center, center, center, left),
    [*Имя кэша*], [*Ключ / Значение*], [*Heap*], [*TTI*], [*TTL*], [*Назначение*],
    [`vehicleCache`], [`Integer` / `Vehicle`], [`500`], [`5 мин`], [`10 мин`], [Самая частая сущность в таблице, просмотре и проверках.],
    [`coordinatesCache`], [`Long` / `Coordinates`], [`200`], [`5 мин`], [`10 мин`], [Справочник координат, переиспользуемый множеством объектов.],
    [`userCache`], [`Long` / `AppUser`], [`100`], [`5 мин`], [`15 мин`], [Редко меняющиеся учетные записи пользователей.],
    [`importOperationCache`], [`Long` / `ImportOperation`], [`200`], [`5 мин`], [`10 мин`], [Записи истории импорта.]
  ),
  caption: [Конфигурация областей L2-кэша в `ehcache.xml`]
)

Влияние параметров на уровень хранения:
- `heap unit="entries"` жестко ограничивает число записей в памяти JVM и предотвращает неограниченный рост потребления ОЗУ (при переполнении Ehcache вытесняет записи по политике LRU/LFU, увеличивая счетчик `evictions`).
- `tti` (time-to-idle) освобождает редко запрашиваемые объекты, если к ним не обращались 5 минут.
- `ttl` (time-to-live) задает максимальное время жизни записи даже при постоянном чтении, ограничивая окно возможного устаревания.
- `EhcacheManagerProvider` выполняет глубокое копирование объектов через сериализацию при чтении и записи, чтобы правки объекта в UI-форме не портили кэшированный экземпляр.
- Во время транзакции записи (`tx.isWriteTxActive() == true`) репозитории читают напрямую из `EntityManager`, обходя кэш. Инвалидация (`evict` / `clear`) выполняется строго в `afterCommitCallbacks` после успешного `commit()`, поэтому откатившаяся транзакция не загрязняет кэш.

Для логирования статистики `cache hits` и `cache misses` создан CDI-интерцептор `CacheStatsInterceptor` (`@Interceptor @LogCacheStats @Priority(APPLICATION)`), оборачивающий методы чтения репозиториев (`VehicleRepository`, `CoordinatesRepository`, `ImportOperationRepository`, `UserRepository`). До и после вызова метода интерцептор снимает дельту счетчиков из `DefaultStatisticsService`, пишет строку вида `L2 Cache [VehicleRepository.find()] +1 hit, +0 miss | total hits=..., misses=...` в серверный лог и в кольцевой буфер (последние 50 записей). Включение и отключение выполняется без перезапуска на странице `/cache.xhtml` через `CacheStatsBean` (`AtomicBoolean loggingEnabled`). На этой же странице отображаются метрики DBCP2 (`active`, `idle`, `initialSize`, `minIdle`, `maxIdle`, `maxTotal`) и статус MinIO.

== Хранилище MinIO и двухфазная фиксация (2PC)

Для хранения исходных YAML/CSV-файлов используется S3-совместимое хранилище MinIO (бакет `lab3-imports`, настраивается через `app.properties` или переменные `MINIO_ENDPOINT`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, `MINIO_BUCKET`). В таблицу `import_operation` добавлен столбец `file_key VARCHAR(512)` (миграция через `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`). На странице `/import.xhtml` для каждой успешной операции отображается кнопка скачивания, отдающая файл потоком через PrimeFaces `<p:fileDownload>` с проверкой роли (`ADMIN` скачивает все файлы, `USER` — только свои).

Чтобы исключить появление «висячих» файлов в MinIO при откате БД и пустых ссылок в БД при сбое MinIO, реализован собственный протокол двухфазного коммита на уровне бизнес-логики (`TwoPhaseImportCoordinator` и интерфейс `TwoPhaseParticipant` с двумя участниками — `DbImportParticipant` и `MinioImportParticipant`):

1. Каждая попытка импорта получает уникальный идентификатор `txId = UUID.randomUUID()` и пару ключей: временный `staging/<txId>/<filename>` и финальный `imports/<txId>/<filename>`. Это исключает коллизии при одновременной загрузке одного и того же файла и скрывает неподготовленные файлы.
2. *Фаза 1 (PREPARE) — БД:* открывается транзакция `SERIALIZABLE` (`openPreparedSerializable`), вставляются все `Vehicle`, `Coordinates` и запись `ImportOperation(SUCCESS, fileKey = finalKey)`, выполняется `em.flush()` (проверяются ограничения БД, триггеры, бизнес-правила уникальности).
3. *Точка симуляции сбоя:* при включенном флажке `simulateFault` (доступен только `ADMIN` на `/import.xhtml`) между БД и MinIO выбрасывается `RuntimeException`.
4. *Фаза 1 (PREPARE) — MinIO:* файл загружается во временный ключ `stagingKey` (`putObject`) и перечитывается метаданными (`statObject`) для подтверждения доступности.
5. *Фаза 2 (COMMIT) — MinIO:* объект копируется из `stagingKey` в `finalKey` (`copyObject`), затем `stagingKey` удаляется (`removeObject`).
6. *Фаза 2 (COMMIT) — БД:* выполняется `em.getTransaction().commit()`, после чего запускаются `afterCommitCallbacks` (инвалидация кэша Ehcache) и рассылается событие WebSocket `DataChanged.ALL`.
7. *Откат (ROLLBACK):* при любом исключении на любом шаге координатор вызывает `rollback()` у всех подготовленных или зафиксированных участников: у MinIO удаляются оба ключа (`stagingKey` и `finalKey`) через `removeQuietly`, у БД откатывается и закрывается транзакция. Запись `FAILED` (`added_count = NULL`, `file_key = NULL`) сохраняется отдельной транзакцией через `ImportHistoryService.recordFailureQuietly`.

Выбор порядка `minio.commit()` перед `db.commit()` обусловлен тем, что клиент MinIO может идемпотентно удалить временный и финальный объекты при сбое фиксации БД, тогда как если зафиксировать БД первой, последующий сбой сети к MinIO оставил бы в БД битую ссылку на несуществующий файл.

= UML-диаграммы разработанного приложения

== Диаграмма пакетов

На рисунке 1 показана структура пакетов и взаимодействие приложения с PostgreSQL (через DBCP2), Ehcache 3 и MinIO.

#figure(
  image("uml_packages.svg", width: 98%),
  caption: [Диаграмма пакетов информационной системы (ЛР №3)]
)

== Диаграмма классов

На рисунке 2 приведена диаграмма классов с разделением на слой управления/бизнес-логики/2PC/CDI-интерцепторов и слой хранения/репозиториев/доменной модели.

#figure(
  image("uml_classes.svg", width: 100%),
  caption: [UML-диаграмма классов информационной системы (ЛР №3)]
)

= Результаты тестирования и анализ параллельной работы

== Проверка пула, L2-кэша и сценариев отказов 2PC

Сборка проверялась модульными тестами `TwoPhaseImportCoordinatorTest` (5 сценариев на мок-участниках: успешный проход, сбой `minio.prepare()`, симулированный `RuntimeException` между БД и MinIO, сбой `db.commit()`, сбой `db.prepare()`), после чего приложение было развернуто в изолированных Docker-контейнерах (`postgres:16-alpine`, `pgsty/minio:latest`, GlassFish 7.0.26).

Проверка L2-кэша и CDI-интерцептора на странице `/cache.xhtml` и `/index.xhtml`:
- очистка кэша и два последовательных открытия диалога просмотра (`openView`): `Hits=3, Misses=2`, в логе и в кольцевом буфере зафиксированы записи `L2 Cache [VehicleRepository.find()] +0 hit, +1 miss` и `+1 hit, +0 miss`;
- отключение переключателя логирования на `/cache.xhtml`: повторный вызов `openView` не добавил новых строк (счетчик записей остался `4 -> 4`);
- `cache.xhtml` корректно отобразил параметры DBCP2 (`initialSize: 5`, `maxTotal: 20`) и статус `MinIO: ДОСТУПЕН`.

#figure(
  table(
    columns: (1.1fr, 0.6fr, 0.6fr, 0.8fr, 1.6fr),
    align: (left, center, center, center, left),
    [*Сценарий*], [*Строки в БД*], [*Файлы в MinIO*], [*Статус в истории*], [*Наблюдаемый результат*],
    [Успешный импорт YAML], [`7 -> 9`], [`0 -> 1`], [`SUCCESS` (`added=2`)], [Файл создан в `imports/<txId>/vehicles_valid.yaml`; скачивание через кнопку вернуло точные 417 байт.],
    [Ошибка сервера между БД и MinIO (`simulateFault`)], [`9 -> 9`], [`1 -> 1`], [`FAILED`], [Выброшено `RuntimeException`, транзакция БД откачена, обращение к MinIO не выполнялось.],
    [Отказ MinIO (остановка контейнера `lab3-minio`)], [`9 -> 9`], [`—`], [`FAILED`], [Ошибка `No route to host` на `minio.prepare()`, БД полностью откачена, 0 созданных объектов.],
    [Отказ БД на фазе `COMMIT` (отложенный триггер `CONSTRAINT TRIGGER`)], [`9 -> 9`], [`1 -> 1`], [`FAILED`], [Триггер упал уже после `minio.commit()`; координатор вызвал `minio.rollback()` и удалил оба ключа — 0 «сирот» в MinIO.]
  ),
  caption: [Результаты сквозной проверки распределенной транзакции 2PC]
)

Для реального воспроизведения отказа БД именно на фазе `COMMIT` (а не на `flush`) использовался временный отложенный триггер `DEFERRABLE INITIALLY DEFERRED` на таблице `vehicle`: оба `prepare()` и `minio.commit()` завершились успешно, после чего `db.commit()` выбросил исключение и координатор удалил загруженный файл из MinIO. После проверки триггер был удален.

== Конфликтные ситуации при параллельных запросах пользователей

При одновременной работе нескольких пользователей в системе возникают четыре типовых класса конфликтов:

1. *Гонка уникальности при вставке (Write Skew).* Два пользователя одновременно создают `Vehicle` с одинаковым именем без `UNIQUE`-ограничения в БД. Под `READ COMMITTED` и `REPEATABLE READ` обе транзакции не видят друг друга и сохраняют дубликат. Обработка: все мутирующие операции выполняются в `SERIALIZABLE`; PostgreSQL SSI прерывает одну из транзакций с `SQLSTATE 40001`. При автоматическом повторе (до 3 попыток в `TxExecutor` и `ImportService`) повторный проход видит уже сохраненный объект и возвращает понятную ошибку бизнес-логики.
2. *Встречное изменение и удаление одного объекта.* Первый администратор открывает форму редактирования (`openEdit`) и сохраняет изменения, пока второй удаляет или правит ту же запись. Обработка: внутри одной транзакции конфликт ловит `SERIALIZABLE`, а между отдельными HTTP-запросами (пока форма открыта в браузере) срабатывает оптимистичная блокировка `@Version` (`OptimisticLockException`), которая не повторяется в цикле и сразу сообщает пользователю, что объект изменен или удален.
3. *Параллельный импорт одного и того же файла с пересекающимися объектами.* Несколько пользователей одновременно загружают `vehicles_conflict.yaml`. Без изоляции ключей файлы перезаписывали бы друг друга в MinIO, а откатывающийся поток удалил бы файл победителя. Обработка: каждый поток получает свой `txId` (`staging/<txId>/...` и `imports/<txId>/...`), а уникальность объекта защищается `SERIALIZABLE` + откатом 2PC. В итоге сохраняется ровно один объект и ровно один файл в MinIO.
4. *Чтение из L2-кэша во время незафиксированной записи.* Пока один поток обновляет или откатывает объект, другой может прочитать старое или, что хуже, незафиксированное состояние. Обработка: пишущие транзакции полностью обходят Ehcache (`isWriteTxActive()`), а `evict`/`clear` и WebSocket-события `DataChanged` отправляются только из `afterCommitCallbacks` после успешного `commit()`.

== Прогон сценария Apache JMeter против ЛР №3

Тестовый план `jmeter/lab2_concurrency.jmx` из ЛР №2 запущен без изменений в CLI-режиме с параметром `-Jctx=/lab3` против связки GlassFish 7.0.26 + DBCP2 + Ehcache 3 + PostgreSQL 16 + MinIO:
- итог summariser (HTTP-сэмплеры): `73` запроса за `5 с` (`13.4/с`), среднее время `60 мс`, минимум `11 мс`, максимум `203 мс`, *0 (0.00%) ошибок* (быстрее, чем в ЛР №2 — `66 мс` / `370 мс`);
- всего строк в JTL (с учетом вложенных `Transaction Controller`): `105`, ошибок `0 (0.0%)`, среднее `56.3 мс`;
- в таблице `vehicle` сохранены: 2 объекта из `vehicles_valid.yaml`, 2 из `vehicles_valid.csv`, 0 из `vehicles_invalid.yaml` (откат сработал), ровно 1 запись `RaceUnique-20261221221541` из 5 параллельных потоков и ровно 1 `JMeter-Conflict-Ship` из 3 параллельных импортов;
- в `import_operation`: `3 SUCCESS` (каждая со своим UUID `file_key`) и `3 FAILED` (`added_count = NULL`, `file_key = NULL`);
- в MinIO: ровно `3` файла в `imports/` (строгое соответствие 1:1 с `SUCCESS`) и `0` оставшихся файлов в `staging/`.

После завершения проверок все временные контейнеры (`lab3-pg`, `lab3-minio`, `lab3-gf`) и сеть `lab3-net` были остановлены и удалены.

= Исходный код ключевых модулей

Исходный код находится в репозитории текущей лабораторной работы (`src/main/java/ru/ifmo/is/`). Для локального запуска окружения в корне добавлен `docker-compose.yml`.

== Координатор двухфазной фиксации (`TwoPhaseImportCoordinator.java`)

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
        if (storageCommitted || storagePrepared) {
            safeRollback(txId, storagePart);
        }
        if (dbPrepared) {
            safeRollback(txId, dbPart);
        }
        throw ex;
    }
}
```

== CDI-интерцептор логирования L2-кэша (`CacheStatsInterceptor.java`)

```java
@Interceptor
@LogCacheStats
@Priority(Interceptor.Priority.APPLICATION)
public class CacheStatsInterceptor {
    @Inject
    private EhcacheManagerProvider cacheProvider;

    @AroundInvoke
    public Object logStats(InvocationContext ctx) throws Exception {
        if (!cacheProvider.isLoggingEnabled()) {
            return ctx.proceed();
        }
        var before = cacheProvider.getTotals();
        try {
            return ctx.proceed();
        } finally {
            var after = cacheProvider.getTotals();
            long dHits = after.hits() - before.hits();
            long dMisses = after.misses() - before.misses();
            if (dHits != 0 || dMisses != 0) {
                String msg = String.format(
                    "L2 Cache [%s.%s()] +%d hit, +%d miss | total hits=%d, misses=%d (%.1f%%)",
                    ctx.getMethod().getDeclaringClass().getSimpleName(),
                    ctx.getMethod().getName(), dHits, dMisses,
                    after.hits(), after.misses(), after.hitRatio());
                LOG.info(msg);
                cacheProvider.addLogEntry(msg);
            }
        }
    }
}
```

= Выводы

1. Перевод `persistence.xml` на `RESOURCE_LOCAL` и внедрение Apache Commons DBCP2 направили все запросы JPA и стартовую инициализацию схемы через единый настраиваемый пул. При интеграции с PostgreSQL выявлен и устранен конфликт `defaultAutoCommit=false` + `testOnBorrow=true`, из-за которого `SELECT 1` мешал установке уровня `SERIALIZABLE`.
2. Подключение Ehcache 3 с отключенным собственным кэшем EclipseLink и ограниченными областями памяти (`heap`, `tti`, `ttl`) обеспечило повторное использование сущностей без риска устаревания и загрязнения откатившимися записями. CDI-интерцептор `@LogCacheStats` позволяет включать и отключать логирование `hits`/`misses` прямо в работающем приложении.
3. Интеграция MinIO с собственной реализацией двухфазного коммита (`staging` -> `imports`, порядок `minio.commit()` перед `db.commit()`) гарантировала согласованность между PostgreSQL и объектным хранилищем во всех проверенных сценариях отказов: при падении MinIO, ошибке `RuntimeException` между хранилищами и отказе БД на фазе `COMMIT` (проверено отложенным триггером).
4. Сценарий JMeter из ЛР №2 успешно отработал без ошибок (`73` HTTP-запроса, `0%` ошибок, среднее время `60 мс`), подтвердив сохранение строго 1 записи и 1 файла при конкурентных операциях. Все временные контейнеры остановлены и удалены.
