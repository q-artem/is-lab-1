#let template(
  title: "Лабораторная работа №2",
  subject: "Информационные системы",
  variant: "344441",
  author: "Пшеничников Артем Дмитриевич",
  group: "P3307",
  isu: "467205",
  teacher: "Демурчян Владимир Варламович",
  doc
) = {
  set document(title: title, author: author)

  let header = [
    #text(0.9em, [
      Министерство науки и высшего образования Российской Федерации \
      Федеральное государственное автономное образовательное учреждение высшего образования \
      *«Национальный исследовательский университет ИТМО»* \
      Факультет программной инженерии и компьютерной техники (ФПИиКТ)
    ])
  ]

  let body = [
    #v(3fr)
    #align(center)[
      #text(1.8em, strong(title)) \
      #v(0.5em)
      #text(1.3em, [Дисциплина: #subject]) \
      #v(0.3em)
      #text(1.1em, [Вариант: #variant])
    ]
    #v(3fr)
    #grid(
      columns: (1fr, auto),
      [],
      align(left)[
        *Выполнил:* \
        студент группы #group \
        #author \
        ИСУ: #isu \
        \
        *Преподаватель:* \
        #teacher
      ]
    )
    #v(2fr)
  ]

  let footer = [Санкт-Петербург, #datetime.today().year()]

  page(
    paper: "a4",
    margin: (x: 2cm, y: 2cm),
    header-ascent: 0pt,
    footer-descent: 1em,
    header: align(center, header),
    footer: align(center, footer),
    align(center + horizon, body)
  )

  pagebreak()

  set page(
    paper: "a4",
    margin: (left: 2.5cm, right: 1.5cm, top: 2cm, bottom: 2cm),
    numbering: none
  )
  set text(font: "Liberation Serif", size: 12pt, lang: "ru", hyphenate: false)
  set par(justify: true, leading: 0.7em, first-line-indent: 1.25cm)
  set heading(numbering: "1.")
  show heading: set block(above: 1.5em, below: 1em)
  show heading.where(level: 1): it => {
    pagebreak(weak: true)
    it
  }

  doc
}
