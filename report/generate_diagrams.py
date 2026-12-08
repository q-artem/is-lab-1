#!/usr/bin/env python3
"""Генерация строгих архитектурных схем в стиле IS-course-work и палитре intro-exp.
Без разноцветных градиентов и скруглений. Строгие прямоугольные карточки,
моноширинный шрифт DejaVu Sans Mono, ортогональные стрелки.
"""

import html

def escape(s):
    return html.escape(str(s))

# Две сдержанные палитры из intro-exp:
# logic / web / services: primary container (#f8e287, edge #534600)
# data / persistence / db: tertiary container (#c5ecce, edge #2c4e38)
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

def render_card(x, y, w, title, stereotype="", rows=[], header_accent=None, font_size=12, row_h=19):
    parts = []
    header_h = 36 if stereotype else 28
    body_h = len(rows) * row_h + (8 if rows else 0)
    total_h = header_h + body_h

    # Card background & border
    parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="{total_h}" fill="{NEUTRAL_CARD_BG}" stroke="{NEUTRAL_BORDER}" stroke-width="1.3"/>')
    
    # Optional top accent stripe (from intro-exp palette)
    if header_accent:
        bg_col, edge_col = header_accent
        parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="5" fill="{bg_col}" stroke="{edge_col}" stroke-width="0.8"/>')

    # Title & stereotype
    if stereotype:
        parts.append(f'<text x="{x + w/2}" y="{y + 16}" font-size="10" font-style="italic" fill="#475569" text-anchor="middle">&lt;&lt;{escape(stereotype)}&gt;&gt;</text>')
        parts.append(f'<text x="{x + w/2}" y="{y + 30}" font-size="13" font-weight="bold" fill="{TEXT_TITLE}" text-anchor="middle">{escape(title)}</text>')
    else:
        parts.append(f'<text x="{x + w/2}" y="{y + 20}" font-size="13" font-weight="bold" fill="{TEXT_TITLE}" text-anchor="middle">{escape(title)}</text>')

    # Divider line
    parts.append(f'<path d="M {x},{y + header_h} h {w}" stroke="{DIVIDER_COLOR}" stroke-width="1"/>')

    # Rows
    curr_y = y + header_h + 15
    for r in rows:
        parts.append(f'<text x="{x + 10}" y="{curr_y}" font-size="{font_size}" fill="{TEXT_BODY}">{escape(r)}</text>')
        curr_y += row_h

    return "\n".join(parts), total_h

def render_poly_line(points, stroke=LINE_COLOR, dashed=False, marker="arrow", label=""):
    path = " ".join(("M" if i == 0 else "L") + f"{px},{py}" for i, (px, py) in enumerate(points))
    dash = ' stroke-dasharray="6,4"' if dashed else ""
    marker_attr = f' marker-end="url(#{marker})"' if marker else ""
    res = f'<path d="{path}" stroke="{stroke}" stroke-width="1.3" fill="none"{dash}{marker_attr}/>'
    if label and len(points) >= 2:
        mx = (points[0][0] + points[1][0]) / 2
        my = (points[0][1] + points[1][1]) / 2 - 4
        res += f'<text x="{mx}" y="{my}" font-size="10" fill="#4b4739" text-anchor="middle">{escape(label)}</text>'
    return res

# ==============================================================================
# 1. BUILD UML CLASSES DIAGRAM
# ==============================================================================
def build_uml_classes():
    w_total, h_total = 1420, 840
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w_total}" height="{h_total}" viewBox="0 0 {w_total} {h_total}">']
    svg.append('''<defs>
  <marker id="arrow" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
    <path d="M0,0 L8,4 L0,8" fill="none" stroke="#64748b" stroke-width="1.3"/>
  </marker>
</defs>
<rect width="100%" height="100%" fill="white"/>
<g font-family="DejaVu Sans Mono, monospace">
''')

    # Легенда двух цветов из intro-exp
    svg.append(f'<rect x="30" y="15" width="22" height="12" fill="{COLOR_LOGIC_BG}" stroke="{COLOR_LOGIC_EDGE}" stroke-width="1"/>')
    svg.append(f'<text x="60" y="25" font-size="11" fill="{TEXT_BODY}">Слой управления и логики (Web / Service)</text>')
    svg.append(f'<rect x="420" y="15" width="22" height="12" fill="{COLOR_DATA_BG}" stroke="{COLOR_DATA_EDGE}" stroke-width="1"/>')
    svg.append(f'<text x="450" y="25" font-size="11" fill="{TEXT_BODY}">Слой данных и хранения (Repository / Entity)</text>')

    # 4 колонки: Web (x=30), Service (x=380), Repository (x=730), Model (x=1060)
    
    # 1. WEB BEANS (Logic accent)
    c_vb, h_vb = render_card(30, 45, 310, "VehicleBean", "Named, ViewScoped", [
        "- vehicleService: VehicleService",
        "- coordinatesService: CoordinatesService",
        "- vehicles: List<Vehicle>",
        "- coordinatesList: List<Coordinates>",
        "- selected: Vehicle",
        "- coordinatesId: Long",
        "- newCoordinates: boolean",
        "- newCoords: Coordinates",
        "------------------------------------",
        "+ init(): void",
        "+ refresh(): void",
        "+ openNew(): void",
        "+ openEdit(v: Vehicle): void",
        "+ openView(v: Vehicle): void",
        "+ save(): void",
        "+ delete(v: Vehicle): void"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE), font_size=11, row_h=18)
    svg.append(c_vb)

    c_cb, h_cb = render_card(30, 420, 310, "CoordinatesBean", "Named, ViewScoped", [
        "- service: CoordinatesService",
        "- list: List<Coordinates>",
        "- selected: Coordinates",
        "------------------------------------",
        "+ init(): void",
        "+ refresh(): void",
        "+ openNew(): void",
        "+ openEdit(c: Coordinates): void",
        "+ save(): void",
        "+ delete(c: Coordinates): void"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE), font_size=11, row_h=18)
    svg.append(c_cb)

    c_ob, h_ob = render_card(30, 630, 310, "OperationsBean", "Named, ViewScoped", [
        "- service: VehicleService",
        "- fuelToDelete: Long",
        "- fuelCountThreshold: Long",
        "- fuelListThreshold: Long",
        "- type: VehicleType",
        "- minWheels, maxWheels: Long",
        "------------------------------------",
        "+ deleteByFuel(): void",
        "+ countByFuel(): void",
        "+ findByFuel(): void",
        "+ findByType(): void",
        "+ findByWheels(): void"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE), font_size=11, row_h=18)
    svg.append(c_ob)

    # 2. SERVICES (Logic accent)
    c_vs, h_vs = render_card(380, 45, 310, "VehicleService", "ApplicationScoped, @Transactional", [
        "- vehicles: VehicleRepository",
        "- coordinates: CoordinatesRepository",
        "------------------------------------",
        "+ findAll(): List<Vehicle>",
        "+ find(id: Integer): Vehicle",
        "+ create(v, coordId, newCoords): void",
        "+ update(v, coordId, newCoords): void",
        "+ delete(id: Integer): void",
        "+ deleteByFuelConsumption(v): int",
        "+ countFuelConsumptionGreaterThan(v): long",
        "+ findFuelConsumptionGreaterThan(v): List",
        "+ findByType(type): List<Vehicle>",
        "+ findByWheelsBetween(min, max): List"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE), font_size=11, row_h=18)
    svg.append(c_vs)

    c_cs, h_cs = render_card(380, 350, 310, "CoordinatesService", "ApplicationScoped, @Transactional", [
        "- coordinates: CoordinatesRepository",
        "- vehicles: VehicleRepository",
        "------------------------------------",
        "+ findAll(): List<Coordinates>",
        "+ find(id: Long): Coordinates",
        "+ create(c: Coordinates): void",
        "+ update(c: Coordinates): void",
        "+ delete(id: Long): void"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE), font_size=11, row_h=18)
    svg.append(c_cs)

    c_cfg, h_cfg = render_card(380, 560, 310, "SchemaInitializer", "ApplicationScoped", [
        "- dataSource: DataSource",
        "------------------------------------",
        "~ onStart(@Observes ...): void"
    ], header_accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE), font_size=11, row_h=18)
    svg.append(c_cfg)

    # 3. REPOSITORIES (Data accent)
    c_vr, h_vr = render_card(730, 45, 290, "VehicleRepository", "ApplicationScoped", [
        "- em: EntityManager",
        "------------------------------------",
        "+ findAll(): List<Vehicle>",
        "+ find(id: Integer): Vehicle",
        "+ persist(v: Vehicle): void",
        "+ merge(v: Vehicle): Vehicle",
        "+ remove(v: Vehicle): void",
        "+ countByCoordinates(id): long",
        "+ deleteByFuelConsumption(v): int",
        "+ countFuelConsumptionGreaterThan(v): long",
        "+ findFuelConsumptionGreaterThan(v): List",
        "+ findByType(type): List<Vehicle>",
        "+ findByWheelsBetween(min, max): List"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=11, row_h=18)
    svg.append(c_vr)

    c_cr, h_cr = render_card(730, 350, 290, "CoordinatesRepository", "ApplicationScoped", [
        "- em: EntityManager",
        "------------------------------------",
        "+ findAll(): List<Coordinates>",
        "+ find(id: Long): Coordinates",
        "+ persist(c: Coordinates): void",
        "+ merge(c: Coordinates): Coordinates",
        "+ remove(c: Coordinates): void"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=11, row_h=18)
    svg.append(c_cr)

    # 4. MODEL ENTITIES (Data accent)
    c_ve, h_ve = render_card(1060, 45, 330, "Vehicle", "Entity, Table: vehicle", [
        "- id: Integer               [PK, >0]",
        "- name: String              [NOT NULL]",
        "- coordinates: Coordinates  [FK, NOT NULL]",
        "- creationDate: LocalDateTime",
        "- type: VehicleType         [NULLABLE]",
        "- enginePower: Long         [>0]",
        "- numberOfWheels: Long      [>0]",
        "- capacity: double          [>0]",
        "- distanceTravelled: int    [>0]",
        "- fuelConsumption: long     [>0]",
        "- fuelType: FuelType        [NULLABLE]",
        "------------------------------------",
        "~ onCreate(): void          [@PrePersist]"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=11, row_h=18)
    svg.append(c_ve)

    c_ce, h_ce = render_card(1060, 350, 330, "Coordinates", "Entity, Table: coordinates", [
        "- id: Long                  [PK]",
        "- x: Float                  [> -340]",
        "- y: Long                   [> -535]",
        "------------------------------------",
        "+ toString(): String"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=11, row_h=18)
    svg.append(c_ce)

    c_vt, h_vt = render_card(1060, 520, 155, "VehicleType", "enum", [
        "CAR", "HELICOPTER", "SUBMARINE", "SPACESHIP"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=10, row_h=17)
    svg.append(c_vt)

    c_ft, h_ft = render_card(1235, 520, 155, "FuelType", "enum", [
        "KEROSENE", "ELECTRICITY", "MANPOWER", "PLASMA"
    ], header_accent=(COLOR_DATA_BG, COLOR_DATA_EDGE), font_size=10, row_h=17)
    svg.append(c_ft)

    # ORTHOGONAL CONNECTIONS (strict lines with arrowheads)
    # VehicleBean -> VehicleService, CoordinatesService
    svg.append(render_poly_line([(340, 100), (380, 100)], dashed=True, label="inject"))
    svg.append(render_poly_line([(340, 140), (360, 140), (360, 380), (380, 380)], dashed=True))

    # CoordinatesBean -> CoordinatesService
    svg.append(render_poly_line([(340, 440), (380, 440)], dashed=True, label="inject"))

    # OperationsBean -> VehicleService
    svg.append(render_poly_line([(340, 680), (360, 680), (360, 180), (380, 180)], dashed=True))

    # VehicleService -> VehicleRepository, CoordinatesRepository
    svg.append(render_poly_line([(690, 100), (730, 100)], dashed=True, label="inject"))
    svg.append(render_poly_line([(690, 140), (710, 140), (710, 380), (730, 380)], dashed=True))

    # CoordinatesService -> CoordinatesRepository, VehicleRepository
    svg.append(render_poly_line([(690, 400), (730, 400)], dashed=True, label="inject"))
    svg.append(render_poly_line([(690, 430), (710, 430), (710, 180), (730, 180)], dashed=True))

    # VehicleRepository -> Vehicle
    svg.append(render_poly_line([(1020, 100), (1060, 100)], label="manages"))

    # CoordinatesRepository -> Coordinates
    svg.append(render_poly_line([(1020, 400), (1060, 400)], label="manages"))

    # Vehicle -> Coordinates (ManyToOne)
    svg.append(render_poly_line([(1225, 45 + h_ve), (1225, 350)], label="ManyToOne"))

    svg.append("</g></svg>")
    return "\n".join(svg)

# ==============================================================================
# 2. BUILD UML PACKAGES DIAGRAM
# ==============================================================================
def build_uml_packages():
    w_total, h_total = 980, 520
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w_total}" height="{h_total}" viewBox="0 0 {w_total} {h_total}">']
    svg.append('''<defs>
  <marker id="arrow" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
    <path d="M0,0 L8,4 L0,8" fill="none" stroke="#64748b" stroke-width="1.3"/>
  </marker>
</defs>
<rect width="100%" height="100%" fill="white"/>
<g font-family="DejaVu Sans Mono, monospace">
''')

    def render_pkg(x, y, w, h, name, items=[], accent=None):
        parts = []
        tab_w = min(150, w * 0.55)
        tab_h = 24
        tab_fill, tab_edge = accent if accent else (NEUTRAL_CARD_BG, NEUTRAL_BORDER)

        # Tab
        parts.append(f'<path d="M {x},{y + tab_h} V {y} H {x + tab_w} V {y + tab_h} Z" fill="{tab_fill}" stroke="{tab_edge}" stroke-width="1.3"/>')
        parts.append(f'<text x="{x + 8}" y="{y + 16}" font-size="11" font-weight="bold" fill="{TEXT_TITLE}">{escape(name)}</text>')
        # Body
        parts.append(f'<rect x="{x}" y="{y + tab_h}" width="{w}" height="{h - tab_h}" fill="{NEUTRAL_CARD_BG}" stroke="{NEUTRAL_BORDER}" stroke-width="1.3"/>')
        # Content items
        iy = y + tab_h + 20
        for it in items:
            parts.append(f'<text x="{x + 12}" y="{iy}" font-size="11" fill="{TEXT_BODY}">- {escape(it)}</text>')
            iy += 18
        return "\n".join(parts)

    # 1. Web Layer
    svg.append(render_pkg(30, 30, 260, 160, "ru.ifmo.is.web", [
        "VehicleBean", "CoordinatesBean", "OperationsBean", "Messages"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    # 2. Service Layer
    svg.append(render_pkg(360, 30, 260, 160, "ru.ifmo.is.service", [
        "VehicleService", "CoordinatesService"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    # 3. Repository Layer
    svg.append(render_pkg(690, 30, 260, 160, "ru.ifmo.is.repository", [
        "VehicleRepository", "CoordinatesRepository"
    ], accent=(COLOR_DATA_BG, COLOR_DATA_EDGE)))

    # 4. Model Layer
    svg.append(render_pkg(360, 280, 260, 180, "ru.ifmo.is.model", [
        "Vehicle", "Coordinates", "VehicleType (enum)", "FuelType (enum)"
    ], accent=(COLOR_DATA_BG, COLOR_DATA_EDGE)))

    # 5. Config Layer
    svg.append(render_pkg(30, 280, 260, 130, "ru.ifmo.is.config", [
        "SchemaInitializer"
    ], accent=(COLOR_LOGIC_BG, COLOR_LOGIC_EDGE)))

    # Database Box
    svg.append(f'<rect x="690" y="300" width="260" height="120" fill="{COLOR_DATA_BG}" stroke="{COLOR_DATA_EDGE}" stroke-width="1.3"/>')
    svg.append(f'<text x="820" y="335" font-size="14" font-weight="bold" fill="{COLOR_DATA_EDGE}" text-anchor="middle">PostgreSQL Database</text>')
    svg.append(f'<path d="M 700,348 h 240" stroke="{COLOR_DATA_EDGE}" stroke-width="0.8"/>')
    svg.append(f'<text x="710" y="370" font-size="11" fill="{TEXT_BODY}">• Tables: vehicle, coordinates</text>')
    svg.append(f'<text x="710" y="392" font-size="11" fill="{TEXT_BODY}">• 5 PL/pgSQL / SQL functions</text>')

    # Connectors
    svg.append(render_poly_line([(290, 100), (360, 100)], dashed=True, label="calls"))
    svg.append(render_poly_line([(620, 100), (690, 100)], dashed=True, label="calls"))
    svg.append(render_poly_line([(820, 190), (820, 300)], label="JDBC / SQL"))
    svg.append(render_poly_line([(490, 190), (490, 280)], dashed=True, label="uses"))
    svg.append(render_poly_line([(750, 190), (750, 235), (550, 235), (550, 280)], dashed=True, label="persists"))
    svg.append(render_poly_line([(160, 410), (160, 480), (820, 480), (820, 420)], dashed=True, label="applies schema.sql"))

    svg.append("</g></svg>")
    return "\n".join(svg)

if __name__ == "__main__":
    with open("report/uml_classes.svg", "w", encoding="utf-8") as f:
        f.write(build_uml_classes())
    print("uml_classes.svg updated")

    with open("report/uml_packages.svg", "w", encoding="utf-8") as f:
        f.write(build_uml_packages())
    print("uml_packages.svg updated")
