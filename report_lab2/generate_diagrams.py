#!/usr/bin/env python3
"""Генерация UML-диаграмм классов и пакетов для ЛР №2 в стиле ЛР №1."""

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


def render_card(x, y, w, title, stereotype="", rows=None, header_accent=None, font_size=11, row_h=17):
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
        parts.append(f'<text x="{x + w/2}" y="{y + 15}" font-size="9.5" font-style="italic" fill="#475569" text-anchor="middle">&lt;&lt;{escape(stereotype)}&gt;&gt;</text>')
        parts.append(f'<text x="{x + w/2}" y="{y + 28}" font-size="12.5" font-weight="bold" fill="{TEXT_TITLE}" text-anchor="middle">{escape(title)}</text>')
    else:
        parts.append(f'<text x="{x + w/2}" y="{y + 18}" font-size="12.5" font-weight="bold" fill="{TEXT_TITLE}" text-anchor="middle">{escape(title)}</text>')

    parts.append(f'<path d="M {x},{y + header_h} h {w}" stroke="{DIVIDER_COLOR}" stroke-width="1"/>')

    curr_y = y + header_h + 14
    for r in rows:
        parts.append(f'<text x="{x + 9}" y="{curr_y}" font-size="{font_size}" fill="{TEXT_BODY}">{escape(r)}</text>')
        curr_y += row_h

    return "\n".join(parts), total_h


def render_poly_line(points, stroke=LINE_COLOR, dashed=False, marker="arrow", label=""):
    path = " ".join(("M" if i == 0 else "L") + f"{px},{py}" for i, (px, py) in enumerate(points))
    dash = ' stroke-dasharray="6,4"' if dashed else ""
    marker_attr = f' marker-end="url(#{marker})"' if marker else ""
    res = f'<path d="{path}" stroke="{stroke}" stroke-width="1.2" fill="none"{dash}{marker_attr}/>'
    if label and len(points) >= 2:
        mx = (points[0][0] + points[1][0]) / 2
        my = (points[0][1] + points[1][1]) / 2 - 4
        res += f'<text x="{mx}" y="{my}" font-size="9.5" fill="#4b4739" text-anchor="middle">{escape(label)}</text>'
    return res


def build_uml_classes():
    w_total, h_total = 1560, 1020
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w_total}" height="{h_total}" viewBox="0 0 {w_total} {h_total}">']
    svg.append('''<defs>
  <marker id="arrow" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
    <path d="M0,0 L8,4 L0,8" fill="none" stroke="#64748b" stroke-width="1.2"/>
  </marker>
</defs>
<rect width="100%" height="100%" fill="white"/>
<g font-family="DejaVu Sans Mono, monospace">''')

    svg.append(f'<rect x="30" y="14" width="22" height="12" fill="{COLOR_LOGIC_BG}" stroke="{COLOR_LOGIC_EDGE}" stroke-width="1"/>')
    svg.append(f'<text x="60" y="24" font-size="11" fill="{TEXT_BODY}">Слой управления и бизнес-логики (Web / Service)</text>')
    svg.append(f'<rect x="470" y="14" width="22" height="12" fill="{COLOR_DATA_BG}" stroke="{COLOR_DATA_EDGE}" stroke-width="1"/>')
    svg.append(f'<text x="500" y="24" font-size="11" fill="{TEXT_BODY}">Слой хранения и доменной модели (Repository / Entity)</text>')

    # Column 1: Web (x=30, w=320)
    c, h_vb = render_card(30, 44, 320, "VehicleBean", "Named, ViewScoped", [
        "- vehicleService: VehicleService",
        "- coordinatesService: CoordinatesService",
        "- vehicles: List<Vehicle>",
        "- selected: Vehicle",
        "----------------------------------------",
        "+ openNew(), openEdit(), openView()",
        "+ save(), delete(), refresh()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ib = render_card(30, 225, 320, "ImportBean", "Named, ViewScoped", [
        "- importService: ImportService",
        "- historyService: ImportHistoryService",
        "- authBean: AuthBean",
        "- file: UploadedFile",
        "- history: List<ImportOperation>",
        "----------------------------------------",
        "+ upload(): void",
        "+ refresh(): void"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ab = render_card(30, 420, 320, "AuthBean", "Named, SessionScoped", [
        "- authService: AuthService",
        "- currentUser: AppUser",
        "----------------------------------------",
        "+ login(): String",
        "+ register(): String",
        "+ logout(): String",
        "+ isAdmin(): boolean"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_cb = render_card(30, 595, 320, "CoordinatesBean & OperationsBean", "Named, ViewScoped", [
        "- service: CoordinatesService / VehicleService",
        "----------------------------------------",
        "+ save(), delete(), refresh()",
        "+ deleteByFuel(), countByFuel(), findByType()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ws = render_card(30, 730, 320, "UpdatesEndpoint & AuthFilter", "WebSocket / WebFilter", [
        "- SESSIONS: Set<Session>",
        "----------------------------------------",
        "+ onDataChanged(@Observes AFTER_SUCCESS)",
        "+ doFilter(req, res, chain): void"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    # Column 2: Service (x=415, w=340)
    c, h_vs = render_card(415, 44, 340, "VehicleService", "ApplicationScoped", [
        "- vehicles: VehicleRepository",
        "- coordinates: CoordinatesRepository",
        "- tx: TxExecutor",
        "- events: Event<DataChanged>",
        "-------------------------------------------",
        "+ create(), update(), delete()",
        "+ deleteByFuelConsumption()",
        "- ensureUniqueName(name, excludeId)"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_is = render_card(415, 240, 340, "ImportService", "ApplicationScoped", [
        "- vehicles: VehicleRepository",
        "- coordinates: CoordinatesRepository",
        "- history: ImportHistoryService",
        "- tx: TxExecutor",
        "-------------------------------------------",
        "+ importFile(name, bytes, user): int",
        "- persistBatch(list): int"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ihs = render_card(415, 430, 340, "ImportHistoryService", "ApplicationScoped", [
        "- operations: ImportOperationRepository",
        "- users: UserRepository",
        "-------------------------------------------",
        "+ findForUser(user): List<ImportOperation>",
        "+ recordSuccess(...) [REQUIRES_NEW]",
        "+ recordFailure(...) [REQUIRES_NEW]"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_tx = render_card(415, 595, 340, "TxExecutor & TxBoundary", "ApplicationScoped", [
        "- boundary: TxBoundary (separate CDI bean)",
        "- em: EntityManager (inside TxBoundary)",
        "-------------------------------------------",
        "+ inSerializableTx(...) [REQUIRES_NEW]",
        "+ runSerializable(Supplier<T>): T",
        "- isSerializationFailure(40001): boolean"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_cs = render_card(415, 745, 340, "CoordinatesService & AuthService", "ApplicationScoped", [
        "- coordinates, vehicles, users",
        "- tx: TxExecutor",
        "-------------------------------------------",
        "+ create(), update(), delete() [Coordinates]",
        "+ login(), register() [AppUser]"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    c, h_ip = render_card(415, 895, 340, "ImportParser", "Utility, Bean Validation", [
        "- VALIDATOR_FACTORY: ValidatorFactory",
        "-------------------------------------------",
        "+ parse(fileName, content): List<Vehicle>",
        "- parseYaml(), parseCsv()"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE))
    svg.append(c)

    # Column 3: Repository (x=820, w=320)
    c, h_vr = render_card(820, 44, 320, "VehicleRepository", "ApplicationScoped", [
        "- em: EntityManager",
        "----------------------------------------",
        "+ findAll(), find(), persist(), merge()",
        "+ existsByNameIgnoreCase(name, id)",
        "+ countByCoordinates(id): long",
        "+ deleteByFuelConsumption(v): int",
        "+ findByType(), findByWheelsBetween()"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_cr = render_card(820, 235, 320, "CoordinatesRepository", "ApplicationScoped", [
        "- em: EntityManager",
        "----------------------------------------",
        "+ findAll(), find(), persist(), merge()",
        "+ findByXY(x, y, excludeId): Coordinates"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_ir = render_card(820, 385, 320, "ImportOperationRepository", "ApplicationScoped", [
        "- em: EntityManager",
        "----------------------------------------",
        "+ findAll(): List<ImportOperation>",
        "+ findByUser(uid): List<ImportOperation>",
        "+ persist(op: ImportOperation): void"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_ur = render_card(820, 540, 320, "UserRepository", "ApplicationScoped", [
        "- em: EntityManager",
        "----------------------------------------",
        "+ find(id: Long): AppUser",
        "+ findByUsername(name): AppUser",
        "+ persist(user: AppUser): void"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    # Column 4: Model (x=1195, w=345)
    c, h_ve = render_card(1195, 44, 345, "Vehicle", "Entity, Table: vehicle", [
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

    c, h_ce = render_card(1195, 330, 345, "Coordinates", "Entity, Table: coordinates", [
        "- id: Long                [PK, IDENTITY]",
        "- x: Float                [> -340]",
        "- y: Long                 [> -535]",
        "- version: Long           [@Version]"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_io = render_card(1195, 475, 345, "ImportOperation", "Entity, Table: import_operation", [
        "- id: Long                [PK, IDENTITY]",
        "- status: ImportStatus    [SUCCESS | FAILED]",
        "- user: AppUser           [ManyToOne]",
        "- addedCount: Integer     [NULL if FAILED]",
        "- fileName: String",
        "- errorMessage: String    [TEXT]",
        "- createdAt: LocalDateTime"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, h_au = render_card(1195, 675, 345, "AppUser", "Entity, Table: app_user", [
        "- id: Long                [PK, IDENTITY]",
        "- username: String        [UNIQUE]",
        "- passwordHash: String    [SHA-256]",
        "- role: Role              [USER | ADMIN]"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE))
    svg.append(c)

    c, _ = render_card(1195, 815, 345, "Enums", "VehicleType, FuelType, Role, ImportStatus", [
        "VehicleType: CAR, HELICOPTER, SUBMARINE, SPACESHIP",
        "FuelType: KEROSENE, ELECTRICITY, MANPOWER, PLASMA",
        "Role: USER, ADMIN | ImportStatus: SUCCESS, FAILED"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=9.5)
    svg.append(c)

    # Clean gutter-routed orthogonal arrows (zero card crossings)
    svg.append(render_poly_line([(350, 95), (415, 95)], dashed=True, label="inject"))
    svg.append(render_poly_line([(350, 275), (415, 275)], dashed=True, label="inject"))
    svg.append(render_poly_line([(350, 325), (382, 325), (382, 470), (415, 470)], dashed=True))
    svg.append(render_poly_line([(350, 480), (370, 480), (370, 815), (415, 815)], dashed=True))
    svg.append(render_poly_line([(350, 650), (395, 650), (395, 780), (415, 780)], dashed=True))

    svg.append(render_poly_line([(755, 95), (820, 95)], dashed=True, label="inject"))
    svg.append(render_poly_line([(755, 145), (788, 145), (788, 275), (820, 275)], dashed=True))
    svg.append(render_poly_line([(755, 290), (772, 290), (772, 130), (820, 130)], dashed=True))
    svg.append(render_poly_line([(755, 485), (820, 485)], dashed=True, label="inject"))
    svg.append(render_poly_line([(755, 800), (795, 800), (795, 595), (820, 595)], dashed=True))

    # Service internal calls in vertical gaps / left gutter
    svg.append(render_poly_line([(585, 240 + h_is), (585, 430)], dashed=True))
    svg.append(render_poly_line([(415, 355), (395, 355), (395, 645), (415, 645)], dashed=True))
    svg.append(render_poly_line([(755, 330), (780, 330), (780, 945), (755, 945)], dashed=True))

    svg.append(render_poly_line([(1140, 100), (1195, 100)], label="manages"))
    svg.append(render_poly_line([(1140, 285), (1168, 285), (1168, 375), (1195, 375)], label="manages"))
    svg.append(render_poly_line([(1140, 445), (1168, 445), (1168, 535), (1195, 535)], label="manages"))
    svg.append(render_poly_line([(1140, 600), (1168, 600), (1168, 725), (1195, 725)], label="manages"))

    svg.append(render_poly_line([(1367, 44 + h_ve), (1367, 330)]))
    svg.append(f'<text x="1408" y="314" font-size="9.5" fill="#4b4739" text-anchor="middle">ManyToOne</text>')
    svg.append(render_poly_line([(1367, 475 + h_io), (1367, 675)]))
    svg.append(f'<text x="1408" y="662" font-size="9.5" fill="#4b4739" text-anchor="middle">ManyToOne</text>')

    svg.append("</g></svg>")
    return "\n".join(svg)


def build_uml_packages():
    w_total, h_total = 1040, 580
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
        tab_w = min(175, w * 0.6)
        tab_h = 24
        tab_fill, tab_edge = accent if accent else (NEUTRAL_CARD_BG, NEUTRAL_BORDER)
        parts.append(f'<path d="M {x},{y + tab_h} V {y} H {x + tab_w} V {y + tab_h} Z" fill="{tab_fill}" stroke="{tab_edge}" stroke-width="1.3"/>')
        parts.append(f'<text x="{x + 8}" y="{y + 16}" font-size="11" font-weight="bold" fill="{TEXT_TITLE}">{escape(name)}</text>')
        parts.append(f'<rect x="{x}" y="{y + tab_h}" width="{w}" height="{h - tab_h}" fill="{NEUTRAL_CARD_BG}" stroke="{NEUTRAL_BORDER}" stroke-width="1.3"/>')
        iy = y + tab_h + 20
        for it in items:
            parts.append(f'<text x="{x + 12}" y="{iy}" font-size="10.5" fill="{TEXT_BODY}">- {escape(it)}</text>')
            iy += 17
        return "\n".join(parts)

    svg.append(render_pkg(30, 30, 290, 200, "ru.ifmo.is.web", [
        "VehicleBean, CoordinatesBean",
        "OperationsBean, ImportBean",
        "AuthBean, AuthFilter",
        "UpdatesEndpoint (WebSocket)",
        "Messages"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    svg.append(render_pkg(375, 30, 290, 200, "ru.ifmo.is.service", [
        "VehicleService, CoordinatesService",
        "ImportService, ImportHistoryService",
        "ImportParser (YAML / CSV)",
        "AuthService, PasswordUtil",
        "TxExecutor (SERIALIZABLE), DataChanged"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    svg.append(render_pkg(720, 30, 290, 200, "ru.ifmo.is.repository", [
        "VehicleRepository",
        "CoordinatesRepository",
        "ImportOperationRepository",
        "UserRepository"
    ], accent=(COLOR_DATA_BG, COLOR_DATA_EDGE)))

    svg.append(render_pkg(375, 295, 290, 210, "ru.ifmo.is.model", [
        "Vehicle (@Version)",
        "Coordinates (@Version)",
        "ImportOperation, ImportStatus",
        "AppUser, Role",
        "VehicleType, FuelType"
    ], accent=(COLOR_DATA_BG, COLOR_DATA_EDGE)))

    svg.append(render_pkg(30, 295, 290, 130, "ru.ifmo.is.config", [
        "SchemaInitializer",
        "(applies schema.sql at startup)"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    svg.append(f'<rect x="720" y="305" width="290" height="165" fill="{COLOR_DATA_BG}" stroke="{COLOR_DATA_EDGE}" stroke-width="1.3"/>')
    svg.append(f'<text x="865" y="335" font-size="13" font-weight="bold" fill="{COLOR_DATA_EDGE}" text-anchor="middle">PostgreSQL Database</text>')
    svg.append(f'<path d="M 735,347 h 260" stroke="{COLOR_DATA_EDGE}" stroke-width="0.8"/>')
    svg.append(f'<text x="735" y="369" font-size="10.5" fill="{TEXT_BODY}">• vehicle, coordinates</text>')
    svg.append(f'<text x="735" y="389" font-size="10.5" fill="{TEXT_BODY}">• app_user, import_operation</text>')
    svg.append(f'<text x="735" y="409" font-size="10.5" fill="{TEXT_BODY}">• non-unique indexes (name, xy)</text>')
    svg.append(f'<text x="735" y="429" font-size="10.5" fill="{TEXT_BODY}">• 5 PL/pgSQL / SQL functions</text>')
    svg.append(f'<text x="735" y="449" font-size="10.5" fill="{TEXT_BODY}">• SERIALIZABLE SSI</text>')

    svg.append(render_poly_line([(320, 110), (375, 110)], dashed=True, label="calls"))
    svg.append(render_poly_line([(665, 110), (720, 110)], dashed=True, label="calls"))
    svg.append(render_poly_line([(865, 230), (865, 305)], label="JDBC / SQL"))
    svg.append(render_poly_line([(520, 230), (520, 295)], dashed=True, label="uses"))
    svg.append(render_poly_line([(780, 230), (780, 265), (580, 265), (580, 295)], dashed=True, label="persists"))
    svg.append(render_poly_line([(175, 425), (175, 535), (865, 535), (865, 470)], dashed=True, label="applies schema.sql"))

    svg.append("</g></svg>")
    return "\n".join(svg)


if __name__ == "__main__":
    out_dir = os.path.dirname(os.path.abspath(__file__))
    with open(os.path.join(out_dir, "uml_classes.svg"), "w", encoding="utf-8") as f:
        f.write(build_uml_classes())
    with open(os.path.join(out_dir, "uml_packages.svg"), "w", encoding="utf-8") as f:
        f.write(build_uml_packages())
    print("Diagrams generated in", out_dir)
