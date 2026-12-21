#!/usr/bin/env python3
"""Генерация UML-диаграмм классов и пакетов для ЛР №3."""

import html
import os


def escape(s):
    return html.escape(str(s))


COLOR_LOGIC_BG = "#f8e287"
COLOR_LOGIC_EDGE = "#534600"

COLOR_DATA_BG = "#c5ecce"
COLOR_DATA_EDGE = "#2c4e38"

NEUTRAL_CARD_BG = "#f8fafc"
NEUTRAL_BORDER = "#64748b"
DIVIDER_COLOR = "#94a3b8"
TEXT_TITLE = "#0f4c81"
TEXT_BODY = "#1e293b"
LINE_COLOR = "#64748b"


def render_card(x, y, w, title, stereotype="", rows=None, header_accent=None, font_size=10.5, row_h=16):
    rows = rows or []
    parts = []
    header_h = 34 if stereotype else 26
    body_h = len(rows) * row_h + (8 if rows else 0)
    total_h = header_h + body_h

    parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="{total_h}" fill="{NEUTRAL_CARD_BG}" stroke="{NEUTRAL_BORDER}" stroke-width="1.3"/>')
    if header_accent:
        bg_col, edge_col = header_accent
        parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="5" fill="{bg_col}" stroke="{edge_col}" stroke-width="0.8"/>')

    if stereotype:
        parts.append(f'<text x="{x + w/2}" y="{y + 15}" font-size="9" font-style="italic" fill="#475569" text-anchor="middle">&lt;&lt;{escape(stereotype)}&gt;&gt;</text>')
        parts.append(f'<text x="{x + w/2}" y="{y + 28}" font-size="11.8" font-weight="bold" fill="{TEXT_TITLE}" text-anchor="middle">{escape(title)}</text>')
    else:
        parts.append(f'<text x="{x + w/2}" y="{y + 18}" font-size="11.8" font-weight="bold" fill="{TEXT_TITLE}" text-anchor="middle">{escape(title)}</text>')

    parts.append(f'<path d="M {x},{y + header_h} h {w}" stroke="{DIVIDER_COLOR}" stroke-width="1"/>')

    curr_y = y + header_h + 13
    for r in rows:
        parts.append(f'<text x="{x + 8}" y="{curr_y}" font-size="{font_size}" fill="{TEXT_BODY}">{escape(r)}</text>')
        curr_y += row_h

    return "\n".join(parts), total_h


def render_poly_line(points, stroke=LINE_COLOR, dashed=False, marker="arrow", label="", lx=None, ly=None):
    path = " ".join(("M" if i == 0 else "L") + f"{px},{py}" for i, (px, py) in enumerate(points))
    dash = ' stroke-dasharray="6,4"' if dashed else ""
    marker_attr = f' marker-end="url(#{marker})"' if marker else ""
    res = f'<path d="{path}" stroke="{stroke}" stroke-width="1.2" fill="none"{dash}{marker_attr}/>'
    if label and len(points) >= 2:
        mx = lx if lx is not None else (points[0][0] + points[1][0]) / 2
        my = ly if ly is not None else (points[0][1] + points[1][1]) / 2 - 4
        res += f'<text x="{mx}" y="{my}" font-size="9" fill="#4b4739" text-anchor="middle">{escape(label)}</text>'
    return res


def build_uml_classes():
    w_total, h_total = 1620, 1140
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w_total}" height="{h_total}" viewBox="0 0 {w_total} {h_total}">']
    svg.append('''<defs>
  <marker id="arrow" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
    <path d="M0,0 L8,4 L0,8" fill="none" stroke="#64748b" stroke-width="1.2"/>
  </marker>
</defs>
<rect width="100%" height="100%" fill="white"/>
<g font-family="DejaVu Sans Mono, monospace">''')

    svg.append(f'<rect x="30" y="14" width="22" height="12" fill="{COLOR_LOGIC_BG}" stroke="{COLOR_LOGIC_EDGE}" stroke-width="1"/>')
    svg.append(f'<text x="60" y="24" font-size="11" fill="{TEXT_BODY}">Слой управления, бизнес-логики, 2PC и CDI-интерцепторов</text>')
    svg.append(f'<rect x="520" y="14" width="22" height="12" fill="{COLOR_DATA_BG}" stroke="{COLOR_DATA_EDGE}" stroke-width="1"/>')
    svg.append(f'<text x="550" y="24" font-size="11" fill="{TEXT_BODY}">Слой хранения (DBCP2, Ehcache 3, MinIO), репозитории и модель</text>')

    # Column 1: Web (x=30, w=325)
    c, h_ib = render_card(30, 44, 325, "ImportBean", "Named, ViewScoped", [
        "- importService: ImportService",
        "- historyService: ImportHistoryService",
        "- storage: MinioStorageService",
        "- simulateFault: boolean",
        "----------------------------------------",
        "+ upload(), refresh()",
        "+ download(op): StreamedContent",
        "+ isMinioAvailable(): boolean"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_csb = render_card(30, 232, 325, "CacheStatsBean", "Named, ViewScoped", [
        "- cache: EhcacheManagerProvider",
        "- dbcp: DbcpDataSourceProvider",
        "- storage: MinioStorageService",
        "----------------------------------------",
        "+ toggleLogging(), clearCache()",
        "+ getTotals(), getCacheRows()",
        "+ getPoolStats(), isMinioAvailable()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_vb = render_card(30, 405, 325, "VehicleBean & CoordinatesBean", "Named, ViewScoped", [
        "- vehicleService / coordinatesService",
        "- vehicles / coordinatesList",
        "----------------------------------------",
        "+ openNew(), openEdit(), openView()",
        "+ save(), delete(), refresh()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ab = render_card(30, 545, 325, "AuthBean & OperationsBean", "SessionScoped / ViewScoped", [
        "- authService / vehicleService",
        "- currentUser: AppUser",
        "----------------------------------------",
        "+ login(), register(), logout()",
        "+ deleteByFuel(), findByType()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ws = render_card(30, 685, 325, "UpdatesEndpoint & AuthFilter", "WebSocket / WebFilter", [
        "- SESSIONS: Set<Session>",
        "----------------------------------------",
        "+ onDataChanged(@Observes)",
        "+ doFilter(req, res, chain)"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_cfg = render_card(30, 815, 325, "AppConfig & SchemaInitializer", "Utility / ApplicationScoped", [
        "- PROPS: Properties (app.properties)",
        "- dbcp: DbcpDataSourceProvider",
        "----------------------------------------",
        "+ get(key, envKey, fallback)",
        "+ onStart(@Observes Initialized)"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ci = render_card(30, 960, 325, "CacheStatsInterceptor", "Interceptor, @LogCacheStats", [
        "- cacheProvider: EhcacheManagerProvider",
        "----------------------------------------",
        "+ logStats(InvocationContext): Object",
        "  (records +hit/+miss if enabled)"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    # Column 2: Service & 2PC (x=420, w=350)
    c, h_is = render_card(420, 44, 350, "ImportService", "ApplicationScoped", [
        "- vehicles, coordinates, operations, users",
        "- history: ImportHistoryService",
        "- boundary: TxBoundary",
        "- storage: MinioStorageService",
        "- coordinator: TwoPhaseImportCoordinator",
        "-------------------------------------------",
        "+ importFile(name, bytes, user, fault)",
        "+ downloadFile(op, user): byte[]",
        "- persistBatch(list, uid, name, finalKey)"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_2pc = render_card(420, 248, 350, "TwoPhaseImportCoordinator", "ApplicationScoped", [
        "-------------------------------------------",
        "+ execute(txId, dbPart, storagePart, fault)",
        "  1. db.prepare()  [SERIALIZABLE + flush]",
        "  2. fault hook    [RuntimeException test]",
        "  3. minio.prepare() [staging + statObject]",
        "  4. minio.commit()  [copy -> final, rm tmp]",
        "  5. db.commit()     [commit + evict + WS]",
        "  * on error: rollback prepared/committed"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_part = render_card(420, 434, 350, "TwoPhaseParticipant", "interface", [
        "+ name(): String",
        "+ prepare(): void",
        "+ commit(): void",
        "+ rollback(): void",
        "-------------------------------------------",
        "impl: DbImportParticipant,",
        "      MinioImportParticipant"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_tx = render_card(420, 604, 350, "TxBoundary & TxExecutor", "ApplicationScoped (RESOURCE_LOCAL)", [
        "- jpa: JpaProducer",
        "- currentEm: ThreadLocal<EntityManager>",
        "- pendingEvents / afterCommitCallbacks",
        "-------------------------------------------",
        "+ inSerializableTx(), inNewTx(), inReadTx()",
        "+ openPreparedSerializable(): PreparedDbTx",
        "+ runSerializable() [3x retry on 40001]"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_vs = render_card(420, 774, 350, "VehicleService & CoordinatesService", "ApplicationScoped", [
        "- vehicles, coordinates: Repository",
        "- boundary: TxBoundary, tx: TxExecutor",
        "-------------------------------------------",
        "+ create(), update(), delete()",
        "+ ensureUniqueName() / findByXY()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ihs = render_card(420, 914, 350, "ImportHistoryService & AuthService", "ApplicationScoped", [
        "- operations, users: Repository",
        "- boundary: TxBoundary",
        "-------------------------------------------",
        "+ recordSuccess(uid, file, count, fileKey)",
        "+ recordFailureQuietly(uid, file, err)",
        "+ findForUser(user), login(), register()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    # Column 3: Infra & Repositories (x=835, w=340)
    c, h_minio = render_card(835, 44, 340, "MinioStorageService", "ApplicationScoped (S3)", [
        "- client: MinioClient",
        "- endpoint, bucket: String",
        "------------------------------------------",
        "+ putStaging(stagingKey, bytes, type)",
        "+ promoteStagingToFinal(src, dst)",
        "+ removeQuietly(objectKey)",
        "+ download(objectKey): byte[]",
        "+ isAvailable(): boolean"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_dbcp = render_card(835, 232, 340, "DbcpDataSourceProvider", "ApplicationScoped (DBCP2)", [
        "- dataSource: BasicDataSource",
        "------------------------------------------",
        "+ getDataSource(): DataSource",
        "+ getPoolStats(): PoolStats",
        "  (init=5, max=20, idle=2..10, SELECT 1)"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_jpa = render_card(835, 372, 340, "JpaProducer", "ApplicationScoped", [
        "- dbcp: DbcpDataSourceProvider",
        "- emf: EntityManagerFactory",
        "------------------------------------------",
        "+ getEntityManagerFactory()",
        "  (RESOURCE_LOCAL, shared.default=false)"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_eh = render_card(835, 512, 340, "EhcacheManagerProvider", "ApplicationScoped (Ehcache 3)", [
        "- cacheManager: CacheManager",
        "- statisticsService: DefaultStatisticsSvc",
        "- loggingEnabled: AtomicBoolean",
        "- recentLogs: Deque<String> (max 50)",
        "------------------------------------------",
        "+ getOrLoad(), put(), evict(), clearAll()",
        "+ getTotals(), getCacheRows()"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_vr = render_card(835, 686, 340, "VehicleRepository", "ApplicationScoped", [
        "- tx: TxBoundary, cache: EhcacheMgr",
        "------------------------------------------",
        "+ findAll(), find(id) [@LogCacheStats]",
        "+ persist(), merge(), remove() [evict]",
        "+ existsByNameIgnoreCase()"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_cr = render_card(835, 826, 340, "CoordinatesRepository", "ApplicationScoped", [
        "- tx: TxBoundary, cache: EhcacheMgr",
        "------------------------------------------",
        "+ findAll(), find(id) [@LogCacheStats]",
        "+ persist(), merge(), remove() [evict]",
        "+ findByXY(x, y, excludeId)"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_ir = render_card(835, 966, 340, "ImportOpRepo & UserRepository", "ApplicationScoped", [
        "- tx: TxBoundary, cache: EhcacheMgr",
        "------------------------------------------",
        "+ findAll(), findByUser(), find(id)",
        "+ findByUsername(), persist()"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    # Column 4: Model (x=1240, w=350)
    c, h_ve = render_card(1240, 44, 350, "Vehicle", "Entity, @Cacheable, Serializable", [
        "- id: Integer             [PK, IDENTITY]",
        "- name: String            [NotBlank, uniq*]",
        "- coordinates: Coordinates [ManyToOne]",
        "- creationDate: LocalDateTime",
        "- type: VehicleType       [NULLABLE]",
        "- enginePower: Long       [> 0]",
        "- numberOfWheels: Long    [> 0, NULLABLE]",
        "- capacity: double        [> 0]",
        "- distanceTravelled: int  [> 0]",
        "- fuelConsumption: long   [> 0]",
        "- fuelType: FuelType      [NULLABLE]",
        "- version: Long           [@Version]"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_ce = render_card(1240, 326, 350, "Coordinates", "Entity, @Cacheable, Serializable", [
        "- id: Long                [PK, IDENTITY]",
        "- x: Float                [> -340]",
        "- y: Long                 [> -535]",
        "- version: Long           [@Version]"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_io = render_card(1240, 476, 350, "ImportOperation", "Entity, @Cacheable, Serializable", [
        "- id: Long                [PK, IDENTITY]",
        "- status: ImportStatus    [SUCCESS|FAILED]",
        "- user: AppUser           [ManyToOne]",
        "- addedCount: Integer     [NULL if FAILED]",
        "- fileName: String",
        "- fileKey: String         [MinIO key]",
        "- errorMessage: String    [TEXT]",
        "- createdAt: LocalDateTime"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_au = render_card(1240, 686, 350, "AppUser", "Entity, @Cacheable, Serializable", [
        "- id: Long                [PK, IDENTITY]",
        "- username: String        [UNIQUE]",
        "- passwordHash: String    [SHA-256]",
        "- role: Role              [USER | ADMIN]"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_en = render_card(1240, 836, 350, "Enums & ImportParser", "Types / YAML+CSV Parser", [
        "VehicleType: CAR, HELICOPTER, SUBMARINE,",
        "             SPACESHIP",
        "FuelType: KEROSENE, ELECTRICITY,",
        "          MANPOWER, PLASMA",
        "Role: USER, ADMIN | ImportStatus: OK/FAIL",
        "ImportParser.parse(name, bytes)"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=9.5)
    svg.append(c)

    # Orthogonal arrows in vertical gutters and horizontal gaps (zero card crossings)
    svg.append(render_poly_line([(355, 95), (420, 95)], dashed=True, label="inject"))
    svg.append(render_poly_line([(355, 275), (392, 275), (392, 596), (802, 596), (802, 565), (835, 565)], dashed=True))
    svg.append(render_poly_line([(355, 455), (380, 455), (380, 825), (420, 825)], dashed=True))
    svg.append(render_poly_line([(355, 595), (370, 595), (370, 975), (420, 975)], dashed=True))
    svg.append(render_poly_line([(355, 1030), (385, 1030), (385, 1098), (812, 1098), (812, 625), (835, 625)], dashed=True))

    svg.append(render_poly_line([(595, 44 + h_is), (595, 248)], dashed=True))
    svg.append(render_poly_line([(595, 248 + h_2pc), (595, 434)], dashed=True))
    svg.append(render_poly_line([(770, 100), (835, 100)], dashed=True, label="S3"))
    svg.append(render_poly_line([(770, 650), (792, 650), (792, 420), (835, 420)], dashed=True))
    svg.append(render_poly_line([(770, 820), (822, 820), (822, 730), (835, 730)], dashed=True))

    svg.append(render_poly_line([(1005, 372), (1005, 232 + h_dbcp)], dashed=True))
    svg.append(render_poly_line([(1175, 725), (1205, 725), (1205, 130), (1240, 130)], label="manages", lx=1205, ly=122))
    svg.append(render_poly_line([(1175, 865), (1218, 865), (1218, 375), (1240, 375)], label=""))
    svg.append(render_poly_line([(1175, 1000), (1228, 1000), (1228, 565), (1240, 565)], label=""))

    svg.append(render_poly_line([(1415, 44 + h_ve), (1415, 326)]))
    svg.append(f'<text x="1460" y="310" font-size="9" fill="#4b4739" text-anchor="middle">ManyToOne</text>')
    svg.append(render_poly_line([(1415, 476 + h_io), (1415, 686)]))
    svg.append(f'<text x="1460" y="670" font-size="9" fill="#4b4739" text-anchor="middle">ManyToOne</text>')

    svg.append("</g></svg>")
    return "\n".join(svg)


def build_uml_packages():
    w_total, h_total = 1140, 680
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w_total}" height="{h_total}" viewBox="0 0 {w_total} {h_total}">']
    svg.append('''<defs>
  <marker id="arrow" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
    <path d="M0,0 L8,4 L0,8" fill="none" stroke="#64748b" stroke-width="1.2"/>
  </marker>
</defs>
<rect width="100%" height="100%" fill="white"/>
<g font-family="DejaVu Sans Mono, monospace">''')

    def render_pkg(x, y, w, h, name, items, accent=None):
        parts = []
        tab_w = min(215, w * 0.72)
        tab_h = 24
        tab_fill, tab_edge = accent if accent else (NEUTRAL_CARD_BG, NEUTRAL_BORDER)
        parts.append(f'<path d="M {x},{y + tab_h} V {y} H {x + tab_w} V {y + tab_h} Z" fill="{tab_fill}" stroke="{tab_edge}" stroke-width="1.3"/>')
        parts.append(f'<text x="{x + 8}" y="{y + 16}" font-size="11" font-weight="bold" fill="{TEXT_TITLE}">{escape(name)}</text>')
        parts.append(f'<rect x="{x}" y="{y + tab_h}" width="{w}" height="{h - tab_h}" fill="{NEUTRAL_CARD_BG}" stroke="{NEUTRAL_BORDER}" stroke-width="1.3"/>')
        iy = y + tab_h + 20
        for it in items:
            parts.append(f'<text x="{x + 12}" y="{iy}" font-size="10.2" fill="{TEXT_BODY}">- {escape(it)}</text>')
            iy += 17
        return "\n".join(parts)

    svg.append(render_pkg(30, 30, 315, 195, "ru.ifmo.is.web", [
        "VehicleBean, CoordinatesBean",
        "OperationsBean, ImportBean",
        "CacheStatsBean (cache.xhtml)",
        "AuthBean, AuthFilter",
        "UpdatesEndpoint (WebSocket)"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    svg.append(render_pkg(410, 30, 320, 215, "ru.ifmo.is.service", [
        "VehicleService, CoordinatesService",
        "ImportService, ImportHistoryService",
        "TwoPhaseImportCoordinator",
        "TwoPhaseParticipant",
        "TxBoundary (RESOURCE_LOCAL)",
        "TxExecutor (SERIALIZABLE, 40001)",
        "ImportParser, AuthService"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    svg.append(render_pkg(795, 30, 315, 180, "ru.ifmo.is.repository", [
        "VehicleRepository (@LogCacheStats)",
        "CoordinatesRepository",
        "ImportOperationRepository",
        "UserRepository"
    ], accent=(COLOR_DATA_BG, COLOR_DATA_EDGE)))

    svg.append(render_pkg(30, 285, 315, 155, "ru.ifmo.is.config", [
        "AppConfig (app.properties / env)",
        "DbcpDataSourceProvider (DBCP2)",
        "JpaProducer (EclipseLink EMF)",
        "SchemaInitializer (schema.sql)"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    svg.append(render_pkg(410, 285, 320, 155, "ru.ifmo.is.cache", [
        "EhcacheManagerProvider (ehcache.xml)",
        "LogCacheStats (@InterceptorBinding)",
        "CacheStatsInterceptor (@Interceptor)"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    svg.append(render_pkg(795, 285, 315, 155, "ru.ifmo.is.model", [
        "Vehicle (@Cacheable, @Version)",
        "Coordinates (@Cacheable, @Version)",
        "ImportOperation (fileKey)",
        "AppUser, Role, ImportStatus, Enums"
    ], accent=(COLOR_DATA_BG, COLOR_DATA_EDGE)))

    svg.append(render_pkg(410, 495, 320, 130, "ru.ifmo.is.storage", [
        "MinioStorageService",
        "putStaging / promoteStagingToFinal",
        "removeQuietly / download"
    ], accent=(COLOR_DATA_BG, COLOR_DATA_EDGE)))

    svg.append(f'<rect x="30" y="495" width="315" height="130" fill="{COLOR_DATA_BG}" stroke="{COLOR_DATA_EDGE}" stroke-width="1.3"/>')
    svg.append(f'<text x="187" y="523" font-size="12.5" font-weight="bold" fill="{COLOR_DATA_EDGE}" text-anchor="middle">PostgreSQL 16 (via DBCP2)</text>')
    svg.append(f'<path d="M 45,534 h 285" stroke="{COLOR_DATA_EDGE}" stroke-width="0.8"/>')
    svg.append(f'<text x="45" y="556" font-size="10.2" fill="{TEXT_BODY}">• vehicle, coordinates, app_user</text>')
    svg.append(f'<text x="45" y="576" font-size="10.2" fill="{TEXT_BODY}">• import_operation (file_key)</text>')
    svg.append(f'<text x="45" y="596" font-size="10.2" fill="{TEXT_BODY}">• SERIALIZABLE SSI + PL/pgSQL</text>')

    svg.append(f'<rect x="795" y="495" width="315" height="130" fill="{COLOR_DATA_BG}" stroke="{COLOR_DATA_EDGE}" stroke-width="1.3"/>')
    svg.append(f'<text x="952" y="523" font-size="12.5" font-weight="bold" fill="{COLOR_DATA_EDGE}" text-anchor="middle">MinIO (S3 Object Storage)</text>')
    svg.append(f'<path d="M 810,534 h 285" stroke="{COLOR_DATA_EDGE}" stroke-width="0.8"/>')
    svg.append(f'<text x="810" y="556" font-size="10.2" fill="{TEXT_BODY}">• bucket: lab3-imports</text>')
    svg.append(f'<text x="810" y="576" font-size="10.2" fill="{TEXT_BODY}">• staging/&lt;txId&gt;/&lt;file&gt;</text>')
    svg.append(f'<text x="810" y="596" font-size="10.2" fill="{TEXT_BODY}">• imports/&lt;txId&gt;/&lt;file&gt;</text>')

    svg.append(render_poly_line([(345, 110), (410, 110)], dashed=True, label="calls"))
    svg.append(render_poly_line([(730, 110), (795, 110)], dashed=True, label="calls"))
    svg.append(render_poly_line([(952, 210), (952, 285)], dashed=True, label="persists", lx=985, ly=255))
    svg.append(render_poly_line([(795, 165), (762, 165), (762, 360), (730, 360)], dashed=True))
    svg.append(render_poly_line([(187, 440), (187, 495)], label="JDBC pool", lx=230, ly=473))
    svg.append(render_poly_line([(730, 560), (795, 560)], label="S3 API"))
    svg.append(render_poly_line([(570, 245), (570, 265), (378, 265), (378, 560), (410, 560)], dashed=True))
    svg.append(render_poly_line([(378, 360), (345, 360)], dashed=True))

    svg.append("</g></svg>")
    return "\n".join(svg)


if __name__ == "__main__":
    out_dir = os.path.dirname(os.path.abspath(__file__))
    with open(os.path.join(out_dir, "uml_classes.svg"), "w", encoding="utf-8") as f:
        f.write(build_uml_classes())
    with open(os.path.join(out_dir, "uml_packages.svg"), "w", encoding="utf-8") as f:
        f.write(build_uml_packages())
    print("Diagrams generated in", out_dir)
