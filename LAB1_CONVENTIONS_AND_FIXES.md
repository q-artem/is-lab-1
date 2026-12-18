# Выжимка правок и предпочтений из Лабораторной №1 (для ЛР №2)

Этот файл собран по итогам разработки, деплоя и доработок ЛР №1 по «Информационным системам», чтобы сразу учесть все требования и не повторять прошлых ошибок.

---

## 1. Общий стиль работы, кода и Git

- **Без оверинжиниринга:** писать простой, понятный «студенческий» код чётко по заданию, который легко быстро прочитать и объяснить на защите. Не добавлять лишних абстракций, лишних проверок на `null` там, где его не может быть, и простыней комментариев.
- **Границы доступа:** работать строго внутри директории текущей лабы.
- **Git-коммиты:** максимально короткие сообщения в 2–3 слова (например: `init project`, `web socket`, `fix`, `dodep`).
- **Если просят «просто поменяй / ничего больше не делай / не проверяй»:** сделать только запрошенные правки в файлах — не запускать сборку, деплой и проверки сверх просьбы.

---

## 2. Сборка и среда (Arch Linux + JDK 27)

- **Lombok под JDK 27:** в системе по умолчанию активна **OpenJDK 27**. Старый Lombok (`1.18.36`) падает в `:compileJava` с `ExceptionInInitializerError` (`NoSuchFieldException: TypeTag :: UNKNOWN`).
  - Сразу ставить **Lombok `1.18.48`+** в `build.gradle` и `pom.xml`, чтобы `./gradlew war` собирался без необходимости передавать `JAVA_HOME`.
- **Сторонние папки со статикой (например, `src/main/media/`):** Gradle/Maven плагин `war` по умолчанию пакует только `src/main/webapp/`. Если добавляется папка вроде `src/main/media/`, нужно явно подключить её в `build.gradle` (`war { from('src/main/media') { into('media') } }`) и в `maven-war-plugin` в `pom.xml`.

---

## 3. Архитектура приложения, БД и реальное время

- **Синхронизация между клиентами — сразу на WebSocket (не `p:poll`):**
  - В ЛР №1 пришлось переделывать с `p:poll` на **Jakarta WebSocket** (`@ServerEndpoint("/ws/updates")`).
  - **Критично про транзакции:** сервисы помечены `@Transactional` (`JTA`). Чтобы другие клиенты не читали старые данные до коммита, в сервисах публикуется CDI-событие (`Event<DataChanged>`), а `UpdatesEndpoint` ловит его через `@Observes(during = TransactionPhase.AFTER_SUCCESS)` — пуш уходит строго после `COMMIT` в PostgreSQL.
  - На клиенте: общий JS-клиент `connectUpdatesWs(...)` с автореконнектом + PrimeFaces `<p:remoteCommand process="@this" global="false" update="...Table"/>`, обновляющий только таблицу (не затрагивая открытые диалоги).
- **EclipseLink L2-кэш:** обязательно отключать в `persistence.xml`:
  ```xml
  <shared-cache-mode>NONE</shared-cache-mode>
  ```
  Иначе при изменениях через нативные SQL-функции или внешние скрипты EclipseLink будет отдавать устаревшие объекты из памяти.

---

## 4. UI / PrimeFaces (что пришлось чинить руками)

- **Обрезка полей ввода справа в диалогах:** в PrimeFaces 14 `<p:panelGrid columns="3">` рендерит узкие колонки `ui-md-4`, из-за чего `<p:inputText>` и `<p:selectOneMenu>` вылезают за правый край ячейки и обрезаются. Сразу добавлять в общий CSS (`template.xhtml`):
  ```css
  .ui-dialog { max-width: 95vw; }
  .ui-dialog .ui-dialog-content { max-height: 78vh; overflow-y: auto; padding: 1.25rem !important; }
  .ui-dialog .ui-panelgrid { width: 100%; }
  .ui-dialog .ui-panelgrid-cell { min-width: 0; }
  .ui-dialog .ui-inputfield,
  .ui-dialog .ui-selectonemenu {
      width: 100% !important;
      min-width: 0 !important;
      box-sizing: border-box;
  }
  ```
- **Прокрутка длинных форм в модалке:** прокручиваться должна **только панель с полями слева** (`max-height: 70vh; overflow-y: auto;`), а кнопки футера и правая медиапанель (если есть) не должны уезжать при скролле; на `<p:dialog>` ставить `fitViewport="true"`.
- **Видео справа в диалогах создания/редактирования (если используется):**
  - Выносить `<video>` **наружу** от обновляемого `<p:outputPanel>` (иначе при ошибках валидации или AJAX видео перерисовывается/моргает).
  - Ставить `autoplay="autoplay" loop="loop" muted="muted" playsinline="playsinline"` (для валидности XHTML/Facelets значения атрибутов обязательны!) и `onShow`/`onHide` для запуска/паузы.
  - Не обрезать видео по бокам: учитывать его реальное соотношение сторон (например, для квадратного `320×320`: `height: 70vh; aspect-ratio: 1 / 1; object-fit: contain;`), делать окно достаточной ширины (`1080–1280px`) и равные отступы со всех сторон (`padding: 1.25rem`).
- **Фильтры по enum-колонкам в таблице:** вместо обычного текстового фильтра сразу ставить выпадающий список с возможностью печати/поиска:
  ```xml
  <p:column headerText="Тип" sortBy="#{v.type}" filterBy="#{v.type}" filterMatchMode="exact">
      <f:facet name="filter">
          <p:selectOneMenu onchange="PF('...Table').filter()" filter="true" filterMatchMode="contains"
                           style="width: 100%; min-width: 0; box-sizing: border-box;">
              <f:selectItem itemLabel="Все" itemValue="#{null}" noSelectionOption="true"/>
              <f:selectItems value="#{bean.types}"/>
          </p:selectOneMenu>
      </f:facet>
      ...
  </p:column>
  ```

---

## 5. Деплой на Гелиос (`helios.cs.ifmo.ru`) и работа с БД

- **Сервер приложений:** GlassFish 7 Web Profile (`~/glassfish7`, домен `helios`, `--portbase 24200` $\to$ HTTP/WS `24280`, Admin `24248`), так как EclipseLink и Tyrus WebSocket работают в нём из коробки (в WildFly по умолчанию Hibernate).
- **Особенности FreeBSD на Гелиосе:**
  - Без явного `-Xmx` Java падает при старте (`Could not reserve enough space`). В `~/glassfish7/bin/asadmin` прописано `-Xmx256m`, в домене — `-Xmx512m`; `keystore.jks`/`cacerts.jks` брать готовые из `domain1`, т.к. `keytool` без `-Xmx` при `create-domain` не отрабатывает.
  - JDBC-драйвер `postgresql-42.7.4.jar` должен лежать в `lib/` домена.
- **PostgreSQL (`pg:5432`, БД `studs`, пользователь `s467205`):**
  - Права у студента только в схеме `s467205` (`CREATE SCHEMA` запрещён). Перед накатыванием новой схемы проверять конфликтующие имена таблиц от прошлых лаб.
  - В `web.xml` для работы на самом Гелиосе указывать `<server-name>pg</server-name>` (для локального запуска через туннель — `localhost`).
  - Не пушить пароль БД из `web.xml` (взятый из `~/.pgpass` на Гелиосе) в публичный репозиторий.
- **Сеть и туннель (fish shell):**
  - Внешний файрвол ИТМО пропускает только порт `2222` (SSH) и отвечает `succeeded` на `nc` со стороны клиента даже на закрытые порты — занятость портов проверять только **изнутри Гелиоса** (`socket.bind` через `python3.11`).
  - Авто-туннель в `fish` для доступа по `http://localhost:8080/...`:
    ```fish
    while true
        ssh -N -o ServerAliveInterval=15 -o ServerAliveCountMax=3 -o ExitOnForwardFailure=yes -o ConnectTimeout=10 -L 127.0.0.1:8080:127.0.0.1:24280 -p 2222 s467205@helios.cs.ifmo.ru
        sleep 2
    end
    ```
- **Скрипты автоматизации:** сразу завести:
  - `deploy.sh` — сборка + `scp` + `asadmin --port 24248 deploy --force=true`;
  - `scripts/reset_db.sql` + `scripts/reset_db.sh` — `TRUNCATE ... RESTART IDENTITY CASCADE` + осмысленные/прикольные дефолтные данные, покрывающие все enum'ы, `NULL`-поля и кейсы для спецопераций.

---

## 6. Отчёт (Typst) и методички к защите (HTML)

- **UML-схемы в отчёте:**
  - Никаких «нейронных» пёстрых градиентов, скруглений и лишнего декора.
  - Строгие прямоугольные карточки в стиле `IS-course-work`, моноширинный шрифт, ортогональные стрелки и **строго два сдержанных цвета палитры** (`#f8e287` для логики/web/service и `#c5ecce` для данных/repo/entity).
- **Вёрстка отчёта (`main.typ`):** каждая глава начинается с новой страницы; на титульном листе колонка с автором прижата к правой стенке.
- **HTML-методички:**
  - Обязательно добавлять **переключатель светлой/тёмной темы** (`localStorage`) и проверять контраст **всех цветных callout/highlight-блоков** (`bg-amber-50`, `bg-emerald-50`, `bg-sky-50`, `bg-red-50`) в тёмной теме — подбирать тёмные подложки и светлый текст.
  - При подготовке ответов на вопросы защиты: всё, что используется в самой лабе (особенно **архитектурные и GoF-шаблоны с привязкой к конкретным классам**), разбирать максимально подробно; смежные технологии, которых нет в лабе (Jakarta Data, Spring / Boot / Data), давать компактнее и обзорно.
