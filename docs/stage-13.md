# Relodoc — Этап 13: Telegram Mini App и бот

Финализация: 21 декабря 2026 года. Накопительное расширение принятого этапа 12. Пошаговая настройка, готовые тексты BotFather и правила использования находятся в [telegram-bot-setup.md](telegram-bot-setup.md).

## Сохранность веб-продукта

Все прежние backend-исходники и тесты, AuthService/AuthController/RefreshTokenService/JWT, security-файлы, приватные Route Handlers, BFF/server helpers, AuthProvider, proxy, StorageService/LocalStorageService и демо-файлы сравниваются с принятым архивом этапа 12. Ни один из них не изменён. Добавлены отдельные Telegram-компоненты и строго ограниченный login security chain.

В существующем frontend изменены только RootLayout для дополнительного условного bridge, next.config.ts для разрешённого Telegram framing, словарь для новых RU/EN фраз и id-якорь калькулятора. Классические auth/cookie/CSRF обработчики и API-клиент не менялись. В конфигурации добавлены необязательные Telegram-переменные.

С согласия пользователя добавлена **V9__telegram_accounts_bot_and_deliveries.sql**: V8 уже занята принятым этапом 12. **V1–V8 сохранены побайтово**. Telegram-идентичность вынесена в отдельную таблицу, поэтому менять User или существующие таблицы/записи не потребовалось.

## Модуль и конфигурация

```dotenv
TELEGRAM_BOT_TOKEN=
TELEGRAM_BOT_USERNAME=
PUBLIC_APP_URL=https://your-real-domain.example
```

С пустым токеном worker не обращается к Telegram, а обычный сайт и демо работают прежним способом. С включённым ботом требуются действительный username и HTTPS-origin. Значения из `.env.example` — примеры, не рабочие учётные данные. Токен передаётся только backend-контейнеру, не frontend/NEXT_PUBLIC. Существующий `.env` и volumes при обновлении сохраняются.

```powershell
docker compose up --build -d
docker compose ps
```

Для публичного запуска нужен действительный HTTPS-адрес. Docker не выдаёт его автоматически; временный туннель требует включённого ПК. BotFather, Main Mini App и Menu Button должны ссылаться на `<PUBLIC_APP_URL>/telegram`.

## Mini App

Официальный telegram-web-app.js загружается условно по Telegram launch-параметрам. В обычной новой браузерной вкладке нет запроса SDK и изменения темы. В Telegram-контексте выполняются ready/expand и version-guarded requestFullscreen/addToHomeScreen. BackButton имеет только внутренние назначения; формы входа возвращаются к экрану привязки.

Bridge применяет проверенные hex-цвета themeParams и обновляет отступы по safeAreaInset + contentSafeAreaInset с ограничением значений. Обрабатываются события смены темы/безопасных областей/fullscreen. В sessionStorage сохраняется только не содержащий персональных данных флаг контекста, позволяющий снова загрузить SDK после внутреннего hard reload. Сам SDK штатно восстанавливает launch-параметры из своего session storage; Relodoc не копирует initData в свои хранилища.

X-Frame-Options заменён на CSP frame-ancestors с self/официальными Telegram origins. SameSite=Lax cookies намеренно остаются прежними: в browser-hosted Telegram Web iframe ограничения third-party cookies могут препятствовать сессии, в таком случае используйте нативный мобильный/desktop-клиент. Поддержка fullscreen/ярлыка зависит от версии и платформы клиента. Автоматические SDK-моки не являются физической проверкой Telegram.

## Подписанный вход и привязка

POST `/api/auth/telegram` — новый ограниченный BFF Route Handler. Он проверяет Origin прежним helper, ограничивает тело, получает штатный backend CSRF-token/cookie и передаёт initData в Spring. Ответ с access/refresh валидируется сервером и через прежний applySession преобразуется в обычные HttpOnly cookies; браузер получает только user DTO.

TelegramInitDataValidator использует стандартный HMAC-SHA256 API JDK по официальному алгоритму Telegram: все подписанные поля кроме hash, сортировка, UTF-8, дополнительное signature-поле сохраняется в HMAC-проверке. Дубликаты query-полей, неверная подпись/формат/ID/бот-пользователь, данные старше 5 минут или более чем на 30 секунд впереди отклоняются. Сравнение digest — MessageDigest.isEqual. Временный fingerprint в telegram_login_nonces делает конкретный подписанный login payload одноразовым. В логах отсутствуют initData, токен и содержимое файлов. После истечения/повторного использования нужно открыть Mini App заново.

Новая Telegram-учётная запись всегда USER, с неизвестным случайным паролем и техническим адресом `tg-<random-uuid>@telegram.relodoc.invalid`. Письма туда не отправляются. Роль ADMIN не выдаётся автоматически. Отключённый связанный пользователь не аутентифицируется и не создаётся повторно.

Для сохранения существующих кейсов пользователь выбирает «Привязать веб-аккаунт» **до первого автоматического Telegram-входа**, входит классическим способом и явно связывает свой действующий JWT-аккаунт с подписанной Telegram identity. Нет объединения по username/имени/email из непроверенного профиля. Уникальные ограничения и транзакционные locks защищают связь; конфликт с другим владельцем возвращает 409. Демо связывать нельзя. Email-аккаунт можно отвязать, не удаляя документы; Telegram-only связь этим способом не удаляется, чтобы не потерять единственный вход.

## Бот и импорт

Используется getUpdates long polling: до 10 обновлений, timeout 10 секунд, пауза 3 секунды. В общей БД реплики координируются PostgreSQL advisory lock, offset хранится в telegram_bot_state. Один токен нельзя независимо поллить из dev/prod. Webhook не создаётся и не удаляется автоматически; прежний webhook нужно убрать самостоятельно перед polling. `APP_SCHEDULING_ENABLED=false` отключает и бота.

Бот принимает команды и файлы только в приватном чате с chat.id = sender.id. `/start` и `/help` отправляют RU/EN приветствие с обложкой, web_app-кнопкой и startapp-переходами. Выбор языка — по Telegram language_code, остальные языки используют английский. `/notify_on`, `/notify_off`, `/cancel` доступны и документированы.

Импорт PDF/JPG/PNG до 10 MiB имеет отдельные состояния:

| Состояние | Действие |
| --- | --- |
| CHOOSING | Сохранена временная file_id metadata, предложены первые 8 доступных DOCUMENT-шагов владельца |
| DATES | Шаг проверен по владельцу/зависимостям; вводятся дата выдачи и срок |
| CONFIRM | Даты приняты, показана отдельная кнопка подтверждения |
| IMPORTING | Намерение зафиксировано перед внешним скачиванием/записью, скрытый повтор не допускается |
| IMPORTED | Прежний uploadPrepared завершён, сохранён document_id |
| FAILED | Операция не завершилась; нужно проверить кейс перед новой отправкой |

После подтверждения TelegramApi использует фиксированный api.telegram.org/getFile и фиксированный download origin, запрещает redirects и неподходящий file_path, ограничивает ответ/скачивание/время. Прежний DocumentService повторно проверяет ownership, ACTIVE case, зависимости, MIME/реальную структуру/размер, даты, создаёт очередную ревизию, сохраняет через прежний StorageService и вызывает локальный DocumentPreCheckService. Апостиль/перевод и экспертный APPROVED не выставляются автоматически. Платный LLM не вызывается.

Временный выбор живёт 15 минут; после сбоя в IMPORTING нет автоматического второго файла. Зависший IMPORTING удаляется после суток, другие истёкшие записи — при обслуживании worker. Файлы в Telegram-чате проходят через его инфраструктуру и могут остаться в истории. Для чувствительных документов предпочтительна обычная загрузка веб-продукта.

## Уведомления

Доставка отключена по умолчанию и включается `/notify_on`. Новый worker читает прежние notifications, отправляет общие сообщения о сроках и APPROVED/REJECTED, не меняет исходный expiry/review service. Имя файла, реквизиты и экспертный комментарий остаются в приватном приложении. Выключение или 403 от Telegram останавливает доставку. Повторное включение не отправляет ранее отложенные старые события.

telegram_deliveries учитывает notification/account, sent_at и до 8 попыток с интервалом 15 минут. Между внешним send и записью sent_at возможен сбой и редкий повтор сообщения; exactly-once не обещается. Системные push-настройки контролирует клиент Telegram.

## API

| Путь | Метод | Граница |
| --- | --- | --- |
| Next `/api/auth/telegram` | POST | Origin, размер, backend CSRF handshake, подписанный initData, прежние cookies |
| Spring `/api/v1/auth/telegram` | POST | Отдельный узкий CSRF security chain, HMAC/TTL/nonce; выдача прежней сессии |
| Next `/api/auth/telegram/link` | POST / DELETE | Origin и существующая HttpOnly access-сессия; классический refresh helper при необходимости |
| Spring `/api/v1/telegram/link` | POST / DELETE | Прежний JWT security chain, подтверждённый текущий пользователь |
| Spring `/api/v1/telegram/status` | GET | Защищённая проверка включённости модуля |

Старый приватный gateway не расширяет allowlist для Telegram: отдельный handler передаёт только заранее выбранный link endpoint.

## Результаты проверки

- **129 backend tests:** 75 unit + 54 integration; failures/errors/skipped = 0, BUILD SUCCESS. Все **96 прежних** тестов и их исходники сохранены, добавлено 33 сценария.
- Новые unit: HMAC Unicode/signature-field, подмена/TTL/дубликаты/ошибки формата, отключённый модуль, приватность бота/команды/файлы/callback/deep-link allowlist.
- Новые интеграции: реальный login/refresh/HttpOnly/RBAC/replay/CSRF, явная связь/изоляция/отключённый пользователь; импорт через реальное хранилище и pre-check, даты, чужой шаг, duplicate callback, opt-in/journal/retry/re-enable.
- PostgreSQL 17.12: чистая V1–V9 и upgrade V8 → V9 с прежними документами, ревизиями, датами, snapshots, семьёй и легализацией. Проверены новые таблицы и безопасные notification defaults.
- npm ci, ESLint max-warnings=0, typegen/tsc, 8 finance tests, 1175 RU/EN entries / 429 static t calls и production build — успешно.
- HTTPS browser verification сохраняет реальный BFF/Spring/PostgreSQL. Новые проверки включают обычную вкладку без SDK, native API callbacks/theme/safe areas/375px, реальный подписанный BFF login с HttpOnly/Secure/Lax cookies, RBAC/replay, BackButton/internal reload и связь с email-аккаунтом. Прежние сценарии покрывают демо, self-service, PDF/ZIP, версии, свежесть, семью, гостевые ссылки и PWA. Итоговые числа и CRC/SHA-256 поставки приведены в сопровождающем отчёте.

В JDK среды отсутствует ct.sym; Maven использовал временный source/target 21 адаптер на Java 21. В ZIP штатный неизменённый pom.xml release=21. Интеграции использовали существующий режим отдельной PostgreSQL с раздельными ролями, без H2 или пропуска тестов. Docker daemon, удалённый CI, настоящий Cloudflare Tunnel, реальный Telegram API/BotFather и физические устройства не запускались. Внешний транспорт бота мокирован в интеграциях, SDK host — в браузере; платный LLM не вызывался.

## Официальные источники

- https://core.telegram.org/bots/webapps
- https://core.telegram.org/bots/api
- https://core.telegram.org/bots/features
- https://telegram.org/js/telegram-web-app.js
