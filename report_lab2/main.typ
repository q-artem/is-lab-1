#import "template.typ": *

#show: template.with(
  title: "Лабораторная работа №2",
  subject: "Информационные системы",
  variant: "344441",
  author: "Пшеничников Артем Дмитриевич",
  group: "P3307",
  isu: "467205",
  teacher: "Демурчян Владимир Варламович"
)

#outline(title: "Содержание", depth: 2)

#pagebreak()
#set page(numbering: "1")
#counter(page).update(3)

= Текст задания

*Вариант:* 344441

Доработать информационную систему из лабораторной работы №1 следующим образом:

1. Добавить возможность массового добавления объектов `Vehicle` при помощи импорта файла через веб-интерфейс приложения:
   - формат импорта согласуется с преподавателем (в работе поддержаны YAML и CSV);
   - транзакция импорта должна быть реализована так, чтобы при ошибке на любой записи не был создан ни один объект;
   - при импорте выполняется проверка пользовательского ввода по всем ограничениям предметной области из ЛР №1;
   - значения полей вложенного объекта `Coordinates` задаются в той же записи, что и основной объект `Vehicle`.
2. Добавить интерфейс истории импорта: обычный пользователь (`USER`) видит только запущенные им операции, администратор (`ADMIN`) — все операции. В таблице отображаются `id` операции, статус завершения, пользователь, который ее запустил, и число добавленных объектов (только для успешно завершенных операций).
3. Добавить на программном уровне (в бизнес-логике, без `UNIQUE`-ограничений в БД) новые ограничения уникальности.
4. Реализовать сценарий Apache JMeter, имитирующий одновременную работу нескольких пользователей: создание, редактирование, удаление и импорт объектов, попытку одновременного обновления и удаления одного объекта двумя администраторами, а также одновременное создание объекта с одним и тем же уникальным значением. По итогам исследования скорректировать уровни изоляции транзакций там, где это требуется, и обосновать изменения.

= Архитектура и принятые решения

Система построена на стеке Jakarta EE 10 (CDI, JTA, JPA / EclipseLink 4.0.4, Jakarta Faces 4 + PrimeFaces 14, Jakarta WebSocket) и СУБД PostgreSQL. Для разбора импортируемых файлов подключены SnakeYAML 2.3 (с `SafeConstructor`) и Apache Commons CSV 1.12.0.

== Пользователи и разграничение доступа

Для атрибуции операций импорта добавлена сущность `AppUser` (таблица `app_user`) с ролями `USER` и `ADMIN`. Пароли хранятся в виде SHA-256 хеша (`PasswordUtil`). Сессионный бин `AuthBean` хранит текущего пользователя в HTTP-сессии, а сервлетный фильтр `AuthFilter` перенаправляет неавторизованные запросы к страницам `.xhtml` на форму входа `/login.xhtml`. Роль `ADMIN` открывает просмотр всей истории импорта; роль `USER` ограничивает выборку в `ImportHistoryService` записями текущего пользователя.

== Массовый импорт и история операций

Импорт реализован в формате YAML (список объектов `Vehicle` со вложенным словарем `coordinates: { x, y }`) и CSV (плоская таблица с колонками `x`, `y` в той же строке). Разбор и проверка типов, диапазонов Bean Validation и дубликатов внутри файла вынесены в `ImportParser`.

Чтобы сохранить запись о неудачном импорте (`status = FAILED`, `added_count = NULL`) при полном откате создаваемых объектов `Vehicle` и `Coordinates`, разделены границы транзакций:
- `ImportService.importFile` не открывает собственную транзакцию, а вызывает `TxExecutor.runSerializable(...)` с переходом в отдельный CDI-бин `TxBoundary` с `TxType.REQUIRES_NEW` для записи пакета объектов (отдельный бин исключает обход CDI-прокси при self-invocation). Любая ошибка на N-й строке откатывает всю транзакцию пакета;
- `ImportHistoryService.recordSuccess` и `recordFailure` работают в отдельных транзакциях `TxType.REQUIRES_NEW` и публикуют CDI-событие `DataChanged`, которое `UpdatesEndpoint` рассылает по WebSocket только в фазе `TransactionPhase.AFTER_SUCCESS`.

== Программные ограничения уникальности

В бизнес-логике введены два ограничения без добавления `UNIQUE`-констрейнтов в `schema.sql`:
1. Уникальность названия `Vehicle.name` без учета регистра и крайних пробелов (`VehicleRepository.existsByNameIgnoreCase`), проверяемая при создании, редактировании и импорте.
2. Уникальность пары координат `(x, y)` при управлении справочником координат в `CoordinatesService`; при создании или импорте `Vehicle` существующие координаты с теми же `(x, y)` переиспользуются (как внутри одного файла, так и из БД).

Для быстрого поиска в `schema.sql` созданы обычные не-уникальные индексы `idx_vehicle_name_lower` на `lower(btrim(name))` и `idx_coordinates_xy` на `(x, y)`.

= UML-диаграммы разработанного приложения

== Диаграмма пакетов

На рисунке 1 показана структура пакетов и состав компонентов доработанной системы.

#figure(
  image("uml_packages.svg", width: 95%),
  caption: [Диаграмма пакетов информационной системы (ЛР №2)]
)

== Диаграмма классов

На рисунке 2 приведена диаграмма классов с разделением на слой веб-контроллеров/бизнес-логики и слой репозиториев/модели.

#figure(
  image("uml_classes.svg", width: 100%),
  caption: [UML-диаграмма классов информационной системы (ЛР №2)]
)

= Исследование изоляции транзакций и сценарий JMeter

== Сценарий Apache JMeter

Подготовлен тестовый план `jmeter/lab2_concurrency.jmx` (Apache JMeter 5.6.3), работающий напрямую с JSF-интерфейсом через HTTP Cookie Manager и извлечение `jakarta.faces.ViewState`. В план включены 4 параллельные группы потоков и постпроверка:
1. Одновременная работа 4 пользователей (`admin`, `admin2`, `user1`, `user2`): авторизация, создание уникальных объектов `Vehicle`, загрузка валидных файлов `vehicles_valid.csv` и `vehicles_valid.yaml`, а также загрузка `vehicles_invalid.yaml` с ошибкой во второй строке для проверки отката.
2. Встречное обновление и удаление одного объекта двумя администраторами (`admin` и `admin2`) с синхронизацией на `Synchronizing Timer`.
3. Одновременная попытка 5 потоков создать объект с одинаковым уникальным именем `RaceUnique-*` (через `Synchronizing Timer`) с последующей проверкой, что в системе сохранен ровно 1 объект.
4. Одновременный импорт файла `vehicles_conflict.yaml` 3 потоками с пересекающимся уникальным именем.

Сценарий проверен на развернутом веб-приложении (GlassFish 7.0.26 Web Profile + PostgreSQL 16): выполнено 73 HTTP/AJAX-запроса со средней задержкой 66 мс (максимум 370 мс, 0% сетевых ошибок). По итогам прогона в таблице `vehicle` сохранены 4 уникальных объекта из группы 1, 4 объекта из успешных импортов CSV и YAML, ровно 1 запись `RaceUnique-*` из 5 конкурирующих запросов и ровно 1 запись `JMeter-Conflict-Ship` из 3 параллельных импортов. Вторая строка `vehicles_invalid.yaml` вызвала откат всей транзакции импорта без создания первой записи. При встречном обновлении и удалении `JMeterTarget-*` двумя администраторами объект удален без потери целостности. В таблице `import_operation` зафиксированы 3 операции `SUCCESS` (с `added_count` 2, 2 и 1) и 3 операции `FAILED` (`added_count = NULL`).

Дополнительно поведение уровней изоляции измерено на уровне EclipseLink 4.0.4 и PostgreSQL 16 в многопоточном тесте `IsolationConcurrencyTest`.

== Результаты замеров на PostgreSQL 16 и обоснование уровня изоляции

Эксперимент выполнялся с 5 параллельными потоками на барьере `CyclicBarrier(5)` при проверке отсутствия имени перед вставкой (`SELECT COUNT` + `INSERT`) и с 2 потоками при встречном `UPDATE` / `DELETE` одной записи `Vehicle`.

#figure(
  table(
    columns: (auto, auto, auto, 1fr),
    align: (left, center, center, left),
    [*Уровень изоляции*], [*Успешных вставок (из 5)*], [*Дубликаты в БД*], [*Наблюдаемое поведение*],
    [`READ COMMITTED`], [5 / 5], [Да (5 строк)], [Все потоки читают снимок до коммита конкурентов и вставляют дубликаты.],
    [`REPEATABLE READ`], [5 / 5], [Да (5 строк)], [Snapshot Isolation защищает от фантомов при повторном чтении, но допускает аномалию Write Skew при конкурентном `INSERT`.],
    [`SERIALIZABLE`], [1 / 5], [Нет (1 строка)], [Механизм SSI в PostgreSQL фиксирует rw-конфликт предикатов и откатывает 4 транзакции с кодом `SQLSTATE 40001`.]
  ),
  caption: [Результаты конкурентной вставки объекта с одинаковым именем на PostgreSQL 16]
)

При встречном изменении и удалении одного объекта под `SERIALIZABLE` ровно 1 поток завершается успешно (`succeeded=1`), а второй прерывается с конфликтом (`conflicts=1`).

По итогам проверки уровень изоляции для всех мутирующих операций (`VehicleService`, `CoordinatesService`, `ImportService`) переведен с базового `READ COMMITTED` на `SERIALIZABLE` в `TxExecutor.inSerializableTx` с автоматическим повтором до 3 попыток при получении `SQLSTATE 40001` (кроме `OptimisticLockException`). Так как в Jakarta Transactions аннотация `@Transactional` не принимает уровень изоляции параметром, перед первым запросом транзакции выполняется `SET TRANSACTION ISOLATION LEVEL SERIALIZABLE`. Для защиты от потерянного обновления между отдельными HTTP-запросами (когда редактирование открыто в браузере заранее) в сущности `Vehicle` и `Coordinates` добавлено поле `@Version`.

= Исходный код ключевых модулей

Исходный код проекта расположен в репозитории текущей лабораторной работы (`src/main/java/ru/ifmo/is/`). Ниже приведены основные фрагменты доработки.

== Управление уровнем `SERIALIZABLE` и повтором (`TxBoundary.java`, `TxExecutor.java`)

```java
@ApplicationScoped
public class TxBoundary {
    @PersistenceContext
    private EntityManager em;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public <T> T inSerializableTx(Supplier<T> action) {
        em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();
        T result = action.get();
        em.flush();
        return result;
    }
}

@ApplicationScoped
public class TxExecutor {
    @Inject
    private TxBoundary boundary;

    public <T> T runSerializable(Supplier<T> action) {
        int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return boundary.inSerializableTx(action);
            } catch (RuntimeException e) {
                if (isOptimisticLock(e)) {
                    throw new IllegalStateException("Объект был изменен или удален другим пользователем", e);
                }
                if (isSerializationFailure(e) && attempt < maxAttempts) {
                    continue;
                }
                throw e;
            }
        }
        throw new IllegalStateException("Не удалось выполнить транзакцию");
    }
}
```

== Массовый импорт и фиксация истории (`ImportService.java`, `ImportHistoryService.java`)

```java
public int importFile(String fileName, byte[] content, AppUser user) {
    String safeName = (fileName == null || fileName.isBlank()) ? "import" : fileName;
    try {
        List<Vehicle> parsed = ImportParser.parse(safeName, content);
        int count = tx.runSerializable(() -> persistBatch(parsed));
        history.recordSuccess(user.getId(), safeName, count);
        return count;
    } catch (RuntimeException e) {
        history.recordFailure(user.getId(), safeName, rootMessage(e));
        throw e;
    }
}
```

= Выводы по работе

1. Программная проверка уникальности без `UNIQUE`-ограничения в СУБД уязвима к состоянию гонки не только на уровне `READ COMMITTED`, но и на уровне `REPEATABLE READ` в PostgreSQL: при тестах на 5 параллельных потоках оба уровня допустили запись всех 5 дубликатов. Перевод транзакций записи на `SERIALIZABLE` устранил аномалию Write Skew и оставил в таблице ровно 1 запись.
2. Повторная попытка при `SQLSTATE 40001` в `TxExecutor` разделяет реальные бизнес-конфликты (на повторном проходе срабатывает проверка уникальности или `find == null`) и ложные срабатывания SSI на смежных записях. Для конфликтов редактирования поверх паузы между HTTP-запросами добавлен `@Version`, поскольку изоляция одиночной транзакции не охватывает время нахождения формы на экране пользователя.
3. Выделение `ImportHistoryService` в отдельные транзакции `REQUIRES_NEW` позволило сохранять записи `FAILED` с пустым полем `addedCount` даже при полном откате импортируемого пакета объектов.
4. Разделение `TxExecutor` и `TxBoundary` на два CDI-бина устранило проблему self-invocation в Jakarta EE: без вынесения `@Transactional(REQUIRES_NEW)` в отдельный бин внутренний вызов обходит прокси контейнера и `EntityManager` выполняется вне JTA-транзакции.
5. Живой прогон сценария `lab2_concurrency.jmx` в JMeter 5.6.3 против GlassFish 7.0.26 и PostgreSQL 16 (73 запроса, 0% ошибок) подтвердил корректность отката импорта, работы WebSocket/JSF-интерфейса, разграничения истории и защиты уникальности под параллельной нагрузкой.
