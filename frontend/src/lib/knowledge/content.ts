export const verifiedOn = "2026-12-17";
export const directions = [
  {
    code: "AT",
    title: { ru: "Австрия · Линц · JKU", en: "Austria · Linz · JKU" },
    timing: {
      ru: "Студенческий ВНЖ: срок решения 90 дней; запрос дополнительных документов может добавить ещё 90 дней. Ожидание записи и подготовка идут отдельно.",
      en: "Student residence permit: a 90-day decision period; further evidence can add another 90 days. Appointment waiting and preparation are separate.",
    },
    funds: {
      ru: "Планируйте возрастной месячный норматив OeAD × требуемый период, доплату за жильё выше порога, страховку, сборы и переводы. Берите суммы на год подачи; единый бюджет для всех возрастов неверен.",
      en: "Plan for the OeAD age-specific monthly rate × the required period, extra housing costs above the threshold, insurance, fees and translations. Use filing-year figures; one budget does not fit every age.",
    },
    authority: "JKU · OeAD · Magistrat Linz / Austrian representation",
    distinction: {
      ru: "Первичная подача за рубежом и допустимая местная подача — разные варианты. Meldezettel появляется после фактического заселения, а не до любой консульской подачи.",
      en: "Overseas initial filing and eligible local filing are distinct. A Meldezettel follows moving in; it is not a prerequisite for every overseas application.",
    },
    links: [
      {
        name: "OeAD",
        url: "https://oead.at/en/to-austria/entry-and-residence/residence-permit-student-no-mobility-programme",
      },
      {
        name: "Magistrat Linz",
        url: "https://www.linz.at/serviceguide/viewchapter.php?chapter_id=123496",
      },
    ],
  },
  {
    code: "DE",
    title: {
      ru: "Германия · IT · Голубая карта ЕС",
      en: "Germany · IT · EU Blue Card",
    },
    timing: {
      ru: "Правовой ориентир для решения по Blue Card — до 90 дней после полного заявления. Запись, въездная виза, проверка квалификации и выпуск карточки могут занять дополнительное время.",
      en: "The legal benchmark for a Blue Card decision is up to 90 days after a complete application. Appointments, the entry visa, qualification checks and card production can take additional time.",
    },
    funds: {
      ru: "На 2026 год: общий порог зарплаты 50 700 € брутто в год; пониженный — 45 934,20 € при применимых условиях. Это зарплатный критерий, не сумма на переезд. Отдельно заложите жильё, депозит, страховку и оформление.",
      en: "For 2026: the standard gross annual salary threshold is €50,700; the lower threshold is €45,934.20 where its conditions apply. This is a salary criterion, not a relocation budget. Allow separately for housing, deposit, insurance and processing.",
    },
    authority:
      "German representation · Ausländerbehörde · ZAB / Anabin · Bundesagentur für Arbeit",
    distinction: {
      ru: "Диплом, опыт IT без диплома и пониженный зарплатный порог имеют разные условия. Запись в ведомство не продлевает право пребывания.",
      en: "A degree, the IT experience route without a degree and a reduced salary threshold have distinct conditions. An appointment does not extend lawful stay.",
    },
    links: [
      {
        name: "Make it in Germany",
        url: "https://www.make-it-in-germany.com/en/visa-recognition/visa-types/eu-blue-card",
      },
      {
        name: "EU Immigration Portal",
        url: "https://home-affairs.ec.europa.eu/policies/migration-and-asylum/eu-immigration-portal/eu-blue-card/eu-blue-card-germany_en",
      },
    ],
  },
  {
    code: "ES",
    title: { ru: "Испания · Цифровой кочевник", en: "Spain · Digital Nomad" },
    timing: {
      ru: "Для резидентского заявления UGE законом установлен срок 20 дней; консульская виза — отдельная процедура. Ожидание записи и дополнение комплекта не стоит включать в обещание «весь переезд за 20 дней».",
      en: "The law sets a 20-day period for the UGE residence application; the consular visa is a separate procedure. Do not treat appointment waiting and further evidence as a promise of an entire relocation in 20 days.",
    },
    funds: {
      ru: "Основной заявитель подтверждает ресурсы по формуле 200% действующего SMI в месяц. Состав семьи меняет расчёт. Сборы, официальный перевод, легализация и подходящее страховое покрытие планируются отдельно.",
      en: "The principal applicant proves monthly resources against 200% of the current SMI. Family composition changes the calculation. Budget separately for fees, official translation, legalisation and suitable coverage.",
    },
    authority: "UGE-CE · Spanish consulate · Policía Nacional",
    distinction: {
      ru: "Проверьте социальное страхование и допустимое медицинское покрытие. Нельзя автоматически считать, что туристическая страховка подходит или что TIE обязательна для любого визового варианта.",
      en: "Check social security and accepted medical coverage. Do not assume travel insurance is suitable or that every visa variant requires a TIE.",
    },
    links: [
      {
        name: "UGE-CE",
        url: "https://www.inclusion.gob.es/es/web/unidadgrandesempresas/teletrabajadores",
      },
      {
        name: "Ley 14/2013",
        url: "https://www.boe.es/buscar/act.php?id=BOE-A-2013-10074",
      },
      {
        name: "Consular guidance",
        url: "https://exteriores.gob.es/Consulados/moscu/es/Comunicacion/Noticias/Paginas/Articulos/20230502_NOT1.aspx",
      },
    ],
  },
  {
    code: "PT",
    title: { ru: "Португалия · D7", en: "Portugal · D7" },
    timing: {
      ru: "Консульская виза и последующий резидентский этап AIMA имеют отдельные сроки. Уточните срок решения у своего консульства и реальную доступность записи AIMA; общего гарантированного срока переезда нет.",
      en: "The consular visa and later AIMA residence stage have separate timelines. Confirm the decision period with your consulate and actual AIMA appointment availability; there is no guaranteed end-to-end relocation time.",
    },
    funds: {
      ru: "Проверяется наличие допустимых регулярных средств. Ориентир привязан к действующей минимальной зарплате; AIMA отдельно описывает расчёт средств семьи. Суммы прошлого года нельзя подставлять в новую подачу. Планируйте аренду, депозит, страхование, сборы и переводы отдельно.",
      en: "Accepted regular resources must be demonstrated. The reference is linked to the current minimum wage; AIMA separately explains family-resource calculations. Do not reuse last year's amount for a new application. Budget housing, deposit, insurance, fees and translations separately.",
    },
    authority: "Portuguese consulate · VFS where appointed · Finanças · AIMA",
    distinction: {
      ru: "D7 для собственных / пассивных средств и D8 для удалённой работы не взаимозаменяемы. Нахождение в Португалии не означает автоматического права заменить консульскую процедуру местной.",
      en: "D7 for own/passive resources and D8 for remote work are not interchangeable. Being in Portugal does not automatically allow replacing the consular route with local filing.",
    },
    links: [
      {
        name: "AIMA",
        url: "https://aima.gov.pt/pt/temas-transversais/meios-de-subsistencia",
      },
      {
        name: "Portuguese government",
        url: "https://www.gov.pt/servicos/pedir-um-visto-de-residencia-para-fixacao-de-residencia-de-reformados-religiosos-e-pessoas-que-vivem-de-rendimentos-proprios",
      },
      { name: "MNE", url: "https://vistos.mne.gov.pt/en/" },
    ],
  },
  {
    code: "AE",
    title: {
      ru: "ОАЭ · Дубай · Удалённая работа / фриланс",
      en: "UAE · Dubai · Remote Work / Freelance",
    },
    timing: {
      ru: "Для отдельной услуги Virtual Work опубликован ориентир 48 часов после выполнения требований. Это не срок всего переезда: медицинский тест, биометрия, выдача ID и оформление разрешений идут отдельно.",
      en: "A 48-hour service benchmark is published for the individual Virtual Work service once requirements are met. It is not the whole relocation time: medical checks, biometrics, ID issuance and licensing are separate.",
    },
    funds: {
      ru: "Для Virtual Work указывается доход от 3 500 USD в месяц от деятельности вне ОАЭ. Это не единый порог для freelance-лицензии. Отдельно рассчитываются лицензирование выбранной ветки, страхование, medical, ID, сборы и жильё.",
      en: "Virtual Work specifies income of at least USD 3,500 per month from activity outside the UAE. This is not a universal freelance-licence threshold. Calculate branch-specific licensing, insurance, medical, ID, fees and housing separately.",
    },
    authority: "GDRFA Dubai · Amer · ICP · competent licensing authority",
    distinction: {
      ru: "Virtual Work для иностранной удалённой работы и местное freelance-разрешение — разные основания. Резидентство само по себе не заменяет лицензию на деятельность.",
      en: "Virtual Work for foreign remote employment and a local freelance permit are different bases. Residence alone does not replace an activity licence.",
    },
    links: [
      {
        name: "GDRFA Dubai",
        url: "https://www.gdrfad.gov.ae/en/services/64154a31-ec6d-11ec-140b-0050569629e8",
      },
      {
        name: "ICP",
        url: "https://icp.gov.ae/wp-content/themes/icp_v4/assets/attachments/user-manual-en.pdf",
      },
    ],
  },
] as const;
export const documentRules = [
  {
    title: {
      ru: "Апостиль: что он подтверждает",
      en: "What an apostille proves",
    },
    body: {
      ru: "Апостиль удостоверяет происхождение публичного документа: подпись, полномочия подписавшего и печать. Он не подтверждает правдивость содержания и не нужен автоматически для любой пары стран. Сначала проверьте договоры, исключения и компетентный орган выдачи, затем переводите документ вместе с нужными отметками.",
      en: "An apostille authenticates the origin of a public document: signature, signatory capacity and seal. It does not certify the truth of the content and is not automatically needed between every pair of countries. Check treaties, exemptions and the competent issuing authority before translating the required document and endorsements.",
    },
    url: "https://www.hcch.net/en/conventions/full-text/?cid=41",
  },
  {
    title: { ru: "Официальный перевод", en: "Official translation" },
    body: {
      ru: "Traducción Jurada в Испании и заверенный перевод в Австрии/Германии зависят от требований принимающего органа. Попросите подтвердить допустимость конкретного переводчика, языка и формата. Перевод имени, печатей и апостиля должен быть полным; красивый перевод без нужного заверения может не подойти.",
      en: "Spanish Traducción Jurada and certified translations in Austria/Germany depend on the receiving authority. Confirm the translator, language and format accepted for your case. Names, stamps and apostille endorsements need a complete translation; good wording without the required certification may be insufficient.",
    },
    url: "https://oead.at/en/to-austria/entry-and-residence/residence-permit-student-no-mobility-programme",
  },
  {
    title: {
      ru: "Свежесть: три месяца не всегда равны 90 дням",
      en: "Recency: three months are not always 90 days",
    },
    body: {
      ru: "Для австрийской первичной студенческой подачи OeAD описывает справку о несудимости не старше трёх календарных месяцев. Не распространяйте это правило на все справки и страны. Срок считается от выдачи, а не от перевода или апостиля. Сравните его с реальной плановой датой подачи.",
      en: "For an initial Austrian student application, OeAD describes a police certificate no older than three calendar months. Do not extend that rule to every certificate or country. Count from issue, not translation or apostille, and compare it with the actual planned filing date.",
    },
    url: "https://oead.at/en/to-austria/entry-and-residence/residence-permit-student-no-mobility-programme",
  },
  {
    title: {
      ru: "Частые ошибки перед подачей",
      en: "Common mistakes before filing",
    },
    body: {
      ru: "Проверьте все страницы и читаемость скана, совпадение имён с паспортом, актуальность справки, полную легализацию и перевод, период страхового покрытия и правильный орган подачи. Запись в консульство не является подачей или одобрением. Для местной подачи отдельно проверьте законность пребывания и право использовать этот канал.",
      en: "Check all pages and scan legibility, passport-name consistency, certificate recency, complete legalisation and translation, coverage dates and the correct filing authority. An appointment is neither submission nor approval. For local filing, separately confirm lawful stay and eligibility for that channel.",
    },
    url: "https://www.linz.at/serviceguide/viewchapter.php?chapter_id=123496",
  },
] as const;
export const glossary = [
  {
    term: "Meldezettel",
    country: "AT",
    ru: "Форма регистрации фактического адреса в Австрии. Не является разрешением на проживание.",
    en: "Austrian address-registration form. It is not residence permission.",
  },
  {
    term: "Zulassungsbescheid",
    country: "AT",
    ru: "Решение университета о допуске к обучению; может содержать дополнительные экзамены и условия.",
    en: "University admission decision; it may include supplementary exams and conditions.",
  },
  {
    term: "Magistrat",
    country: "AT",
    ru: "Городской административный орган. Компетенция по конкретной процедуре зависит от города и статуса.",
    en: "Municipal administrative authority. Responsibility depends on the city and procedure.",
  },
  {
    term: "Anabin",
    country: "DE",
    ru: "Немецкая база сведений об иностранных учреждениях образования и квалификациях.",
    en: "German database of foreign educational institutions and qualifications.",
  },
  {
    term: "Anmeldung",
    country: "DE",
    ru: "Регистрация фактического места жительства в Германии после заселения.",
    en: "Registration of your actual German address after moving in.",
  },
  {
    term: "Ausländerbehörde",
    country: "DE",
    ru: "Ведомство по делам иностранцев по месту проживания в Германии.",
    en: "German foreigners authority responsible for your place of residence.",
  },
  {
    term: "UGE-CE",
    country: "ES",
    ru: "Испанское подразделение, рассматривающее в том числе применимые разрешения для международных удалённых работников.",
    en: "Spanish unit handling, among other categories, eligible international remote-worker authorisations.",
  },
  {
    term: "Traducción Jurada",
    country: "ES",
    ru: "Официальный присяжный перевод, допустимость которого нужно подтвердить для своей процедуры.",
    en: "Official sworn translation; confirm acceptance for your particular procedure.",
  },
  {
    term: "TIE",
    country: "ES",
    ru: "Испанская идентификационная карточка иностранца; не тождественна самому решению о разрешении.",
    en: "Spanish foreigner identity card; distinct from the residence-authorisation decision.",
  },
  {
    term: "NIF",
    country: "PT",
    ru: "Португальский налоговый идентификационный номер. Получение не означает выдачу ВНЖ.",
    en: "Portuguese tax-identification number. Obtaining one does not grant residence.",
  },
  {
    term: "AIMA",
    country: "PT",
    ru: "Португальское агентство интеграции, миграции и убежища, ведущее резидентские процедуры.",
    en: "Portugal's agency for integration, migration and asylum, handling residence procedures.",
  },
  {
    term: "Emirates ID",
    country: "AE",
    ru: "Идентификационная карточка ОАЭ, оформляемая через ICP; подача и получение — разные этапы.",
    en: "UAE identity card issued through ICP; applying and receiving it are separate stages.",
  },
  {
    term: "Medical Fitness",
    country: "AE",
    ru: "Медицинское обследование для применимой резидентской процедуры в уполномоченном центре.",
    en: "Medical examination at an authorised centre for the applicable residence procedure.",
  },
  {
    term: "Beglaubigte Übersetzung",
    country: "DE/AT",
    ru: "Заверенный перевод; требования к переводчику и заверению уточняются в принимающем ведомстве.",
    en: "Certified translation; confirm translator and certification requirements with the receiving authority.",
  },
] as const;
