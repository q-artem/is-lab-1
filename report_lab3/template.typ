#let template(
  title: "Title",
  description: "Description",
  variant: none,
  author: "Author",
  font: "New Computer Modern",
  doc
) = {
  set document(title: title)
  set page(paper: "a4", margin: 2cm)
  set text(font: font, lang: "ru", size: 13pt)
  set par(justify: true)

  let header = [
    Национальный исследовательский университет ИТМО \
    Факультет программной инженерии и компьютерной техники (ФПИиКТ)
  ]

  let body = [
    #align(center + horizon)[
      #text(2em, strong(title)) \
      #text(1.5em)[
        #description \
        #if variant != none [Вариант: #variant]
      ]
    ]
    #align(bottom + right, author)
    #v(1.5em)
  ]

  let footer = [г. Санкт-Петербург #datetime.today().year()]

  page(
    header-ascent: 0pt,
    footer-descent: 1em,
    header: align(center, header),
    footer: align(center, footer),
    align(center + horizon, body)
  )

  pagebreak()
  doc
}
