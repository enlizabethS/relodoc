# Relodoc на Oracle Cloud Always Free

Проверено по официальной документации 21 декабря 2026 года. Это инструкция и конфигурация для развёртывания; сервер в аккаунте пользователя ещё не создан, live-проверка Oracle не выполнена.

## Что получится

Relodoc будет работать на удалённом Ubuntu-сервере: Next.js, Spring Boot, PostgreSQL и приватное хранилище документов. Caddy принимает HTTPS на 443 и передаёт запросы только во frontend на localhost:3000. Backend и PostgreSQL не открываются в интернет. Ваш компьютер, Docker Desktop и домашний Cloudflare Tunnel после переноса не нужны.

Веб-приложение и бот используют один backend. Постоянные Docker volumes сохраняют базу, документы и сертификаты при пересоздании контейнеров. Это одна VM без высокой доступности; резервные копии нужны отдельно.

## 1. Регистрация и бесплатный лимит

Откройте https://www.oracle.com/cloud/free/ и зарегистрируйтесь с достоверными данными. Oracle требует подходящую карту для проверки личности; возможна временная авторизация суммы. Регистрация и доступность ресурсов зависят от страны, карты и проверок провайдера. Не вводите чужой адрес или фиктивную страну ради регистрации.

Выбирайте Always Free ресурсы в **Home Region**. Текущий ARM-лимит бесплатного аккаунта: 1 500 OCPU-часов и 9 000 ГБ-часов памяти в месяц, что соответствует суммарно 2 OCPU / 12 ГБ RAM; общий лимит boot/block volumes — 200 ГБ. Не копируйте старые инструкции про 4 OCPU / 24 ГБ.

Для этого проекта достаточно одной VM:

| Параметр | Выбор |
| --- | --- |
| Image | Ubuntu 24.04, образ с поддержкой ARM |
| Shape | VM.Standard.A1.Flex |
| CPU / RAM | 2 OCPU / 12 ГБ RAM |
| Boot volume | 50 ГБ, без платных дополнительных опций |
| Network | Public subnet с public IPv4 и маршрутом через Internet Gateway |
| Login | SSH key; пользователь Ubuntu — `ubuntu` |

Не создавайте платный Load Balancer, managed database или второй сервер для этого руководства. Перед созданием проверьте бесплатную квоту и итоговую стоимость в Console; пробные $300 сами по себе не делают выбранный ресурс Always Free. Не переходите на Pay As You Go автоматически ради нехватки мощности.

Если появляется **Out of host capacity**, бесплатной мощности сейчас нет: можно проверить другую availability domain той же Home Region или вернуться позже. Это не ошибка Relodoc. Не гарантируются постоянная доступность VM и SLA; Oracle может изымать простаивающие Always Free instances.

## 2. Создать VM и сохранить SSH-ключ

В OCI Console откройте **Compute → Instances → Create instance**. Назовите VM `relodoc`, выберите параметры из таблицы, публичную подсеть и выдачу public IPv4. Сохраните private SSH key на своём компьютере вне папки проекта. После создания запишите публичный IPv4 из карточки VM.

В сетевых правилах подсети / Network Security Group разрешите входящий TCP:

| Порт | Источник | Назначение |
| --- | --- | --- |
| 22 | Ваш текущий публичный IP с `/32` | SSH |
| 80 | `0.0.0.0/0` | HTTP-проверка сертификата и переход на HTTPS |
| 443 | `0.0.0.0/0` | Сайт и Telegram Mini App |

Не открывайте 3000, 8080 и 5432. Исходящий доступ к DNS, HTTPS, репозиториям пакетов и Telegram должен работать. В публичной подсети нужен маршрут `0.0.0.0/0` к Internet Gateway.

## 3. Подключиться с Windows

Следующие команды выполняются **на вашем компьютере в PowerShell**, не на сервере:

```powershell
$ServerIp = Read-Host "Public IPv4 из Oracle Console"
$SshKey = Read-Host "Полный путь к скачанному private SSH key"
ssh -i "$SshKey" "ubuntu@$ServerIp"
```

Сверьте SSH host fingerprint с доступной информацией сервера перед принятием первого подключения. Если OpenSSH сообщает о слишком широких правах на private key, в свойствах файла Windows → Security → Advanced отключите наследование и оставьте доступ только своей учётной записи, как описано в документации Oracle. Не отключайте проверку host key.

После подключения приглашение будет вида `ubuntu@relodoc:~$`. Дальнейшие Linux-команды выполняются здесь. На сервер не требуется устанавливать Java, Maven или Node.js: сборка проходит в Docker.

## 4. Установить Docker из официального apt-репозитория

На свежем Ubuntu-сервере:

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl git python3
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
sudo tee /etc/apt/sources.list.d/docker.sources > /dev/null <<EOF
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: $(. /etc/os-release && echo "${UBUNTU_CODENAME:-$VERSION_CODENAME}")
Components: stable
Architectures: $(dpkg --print-architecture)
Signed-By: /etc/apt/keyrings/docker.asc
EOF
sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker
sudo docker version
sudo docker compose version
```

Команды рассчитаны на свежий Ubuntu, а не Oracle Linux. Для существующего сервера с другой установкой Docker сначала используйте официальные инструкции миграции пакетов. Далее `sudo docker` позволяет не добавлять пользователя в группу с правами, эквивалентными root.

## 5. Получить проект с GitHub

Сначала добавьте только файлы из пакета Oracle в локальный проект и отправьте их на GitHub командами из конца этого документа. Существующий README не меняется. Затем на сервере:

```bash
cd ~
git clone https://github.com/enlizabethS/relodoc.git
cd relodoc
test -f compose.oracle.yml
test -f docker/caddy/Caddyfile
```

Не переносите `node_modules`, `.next`, Maven `target` или Docker Desktop volumes через Git. На ARM-сервере Docker соберёт ARM-образы из имеющихся Dockerfile; локальные x86-образы копировать не нужно. Сам ARM cloud build в рамках подготовки документации не запускался.

**Выберите вариант данных перед первым запуском:**

- **Новое публичное демо:** продолжайте раздел 6. Новая база будет пустой; встроенный демо-вход создаёт свои тестовые кейсы автоматически.
- **Сохранить нынешние аккаунты и реальные файлы:** выполните раздел 11 вместо генерации нового `.env`, затем вернитесь к разделу 7. Git clone не переносит существующие данные.

## 6. Сгенерировать новое окружение

Только для новой установки, в `~/relodoc`:

```bash
sudo docker run --rm \
  --user "$(id -u):$(id -g)" \
  --volume "$PWD:/app" \
  --workdir /app \
  node:24-bookworm-slim \
  node scripts/init-env.mjs
chmod 600 .env
```

Генератор откажется перезаписывать существующий `.env`. Не удаляйте рабочий `.env` ради повторного запуска генератора.

## 7. Выбрать HTTPS-адрес

Если есть собственный домен, направьте A-запись выбранного поддомена на public IPv4 сервера. Не добавляйте AAAA, пока IPv6 сервера и маршрутизация не настроены.

Для бесплатного демонстрационного адреса без покупки домена можно использовать публичный DNS-сервис `sslip.io`. На сервере выполните:

```bash
read -r -p "Public IPv4 сервера из Oracle Console: " RELODOC_SERVER_IP
export RELODOC_HOST="relodoc.${RELODOC_SERVER_IP}.sslip.io"
getent ahostsv4 "$RELODOC_HOST"
```

Ожидайте свой публичный IPv4. Если используете свой домен, вместо команды формирования имени введите его:

```bash
read -r -p "Полное доменное имя без https и без пути: " RELODOC_HOST
export RELODOC_HOST
getent ahostsv4 "$RELODOC_HOST"
```

Выберите один вариант. `sslip.io` — сторонний публичный сервис без вашего контроля над доменом. Он зависит от доступности DNS, правил CA и лимитов выдачи сертификатов. Если DNS или сертификат не выдаются, не обходите предупреждение браузера; проверьте ошибки и при необходимости используйте собственный домен. При смене IP такое имя тоже изменится.

Запишите адрес в существующий `.env`, не выводя секреты:

```bash
python3 - <<'PY'
from pathlib import Path
import os, re
host = os.environ['RELODOC_HOST'].strip()
if not re.fullmatch(r'(?=.{1,253}$)[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?', host):
    raise SystemExit('Введите только доменное имя')
p = Path('.env')
s = p.read_text()
values = {
    'PUBLIC_APP_URL': 'https://' + host,
    'AUTH_COOKIE_SECURE': 'true',
    'OPENAPI_ENABLED': 'false',
    'BOOTSTRAP_ADMIN_ENABLED': 'false',
    'BOOTSTRAP_ADMIN_EMAIL': '',
    'BOOTSTRAP_ADMIN_PASSWORD': '',
}
for key, value in values.items():
    pattern = re.compile(r'^' + re.escape(key) + r'=.*$', re.M)
    matches = pattern.findall(s)
    if len(matches) > 1:
        raise SystemExit('Удалите дубли переменной ' + key)
    s = pattern.sub(lambda m: key + '=' + value, s) if matches else s.rstrip() + '\n' + key + '=' + value + '\n'
p.write_text(s)
p.chmod(0o600)
print('Public origin configured: https://' + host)
PY
```

Это отключает bootstrap только для обычного публичного запуска. Если создаёте нового настоящего ADMIN, используйте отдельную процедуру bootstrap из technical-reference и затем снова отключите её. Демо-эксперт не заменяет настоящую учётную запись администратора.

`PUBLIC_APP_URL` содержит только origin, без `/telegram`. Внутренние `BACKEND_INTERNAL_URL` и адрес PostgreSQL в Compose менять не нужно. Оставьте привязку frontend/backend к 127.0.0.1. По умолчанию Telegram выключен; его токен и username задаются локально в `.env`, а не в GitHub.

## 8. Сетевой экран Ubuntu

Правил OCI недостаточно, если Ubuntu сам отклоняет входящие запросы. Проверьте:

```bash
sudo ufw status
sudo iptables -S INPUT
```

Если UFW активен, разрешите только необходимые сервисы, сохранив SSH:

```bash
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
```

Если UFW неактивен, но в INPUT есть завершающий REJECT/DROP (часто в OCI Ubuntu), добавьте разрешения перед ним:

```bash
sudo iptables -C INPUT -p tcp --dport 80 -j ACCEPT || sudo iptables -I INPUT 1 -p tcp --dport 80 -j ACCEPT
sudo iptables -C INPUT -p tcp --dport 443 -j ACCEPT || sudo iptables -I INPUT 1 -p tcp --dport 443 -j ACCEPT
```

Не очищайте firewall целиком. Если на образе установлен `netfilter-persistent`, сохраните его правила до запуска Docker-стека:

```bash
if command -v netfilter-persistent >/dev/null 2>&1; then
  sudo netfilter-persistent save
fi
```

Если этого сервиса нет, новые iptables-правила могут исчезнуть после перезагрузки: настройте постоянные правила выбранного firewall отдельно. Не включайте одновременно несколько управляющих firewall-систем без понимания их порядка. OCI-ограничение источника SSH продолжает действовать независимо от UFW.

## 9. Запустить весь проект с HTTPS

Из `~/relodoc`:

```bash
sudo docker compose -f docker-compose.yml -f compose.oracle.yml config --quiet
sudo docker compose -f docker-compose.yml -f compose.oracle.yml up --build -d --wait --wait-timeout 600
sudo docker compose -f docker-compose.yml -f compose.oracle.yml ps
sudo docker compose -f docker-compose.yml -f compose.oracle.yml logs --tail 100 caddy
curl --fail --show-error --silent "https://${RELODOC_HOST}/api/health"
```

Команда `config --quiet` проверяет конфигурацию без печати секретов. При первой сборке дождитесь завершения; повторные старты используют кэш. В `ps` PostgreSQL/backend/frontend должны быть healthy, а Caddy — running. Проверка `up --wait` сама по себе не доказывает выдачу сертификата: обязательна последняя HTTPS-проверка.

Caddy работает в host network **Linux-сервера**, слушает 80/443 и проксирует localhost:3000. Не используйте эту дополнительную конфигурацию для обычного локального Docker Desktop запуска. Caddy получает/обновляет сертификат при корректных DNS и доступных портах. Данные ACME сохраняются в отдельном volume. Access logging не включён, чтобы гостевые URL не попадали туда по умолчанию.

Откройте `https://` с выбранным именем на телефоне через мобильный интернет. Проверьте демо-вход, кейс, загрузку тестового PDF, предпросмотр и экспорт. После этого закройте локальный Tunnel и выключите компьютер: сайт должен оставаться доступен с Oracle.

Если HTTPS не отвечает: сначала DNS и public IP, затем OCI ingress, Ubuntu INPUT, `ps`, логи Caddy и backend. Если backend unhealthy, не исправляйте это удалением volumes; читайте `logs --tail 150 backend`. Секреты и реальные документы в публичные логи/issue не отправляйте.

## 10. Подключить Telegram к новому адресу

В серверном `.env` задайте настоящий `TELEGRAM_BOT_TOKEN` и `TELEGRAM_BOT_USERNAME` без `@`. В BotFather обновите Menu Button и Main Mini App на `https://ваш-новый-host/telegram`. Основной `PUBLIC_APP_URL` остаётся без пути.

Перед включением серверного бота остановите локальный backend, использующий тот же токен. Для одного бота не запускайте два независимых long-polling процесса. Затем на сервере:

```bash
sudo docker compose -f docker-compose.yml -f compose.oracle.yml up -d --no-deps --force-recreate backend frontend
sudo docker compose -f docker-compose.yml -f compose.oracle.yml logs --tail 80 backend
```

Проверьте `/start`, вход из нативного Telegram и загрузку вымышленного документа. При изменении домена заново войдите: cookies старого адреса не переносятся.

## 11. Необязательный перенос существующей базы и документов

Этот раздел нужен только для **нового пустого сервера**. Он сохраняет аккаунты/пароли, кейсы, версии, связи Telegram и документы с компьютера. Используйте ту же версию приложения на обеих сторонах. Не восстанавливайте дамп поверх сервера с новыми данными: приведённый restore очищает объекты целевой БД перед восстановлением.

### 11.1. Снимок на компьютере — PowerShell

В папке существующего проекта при работающем PostgreSQL:

```powershell
cd C:\Users\EL.STEPURA\relodoc
$BackupDir = Join-Path (Get-Location) ("backups\oracle-transfer-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
New-Item -ItemType Directory -Path $BackupDir | Out-Null
docker compose stop backend frontend
docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f /tmp/relodoc-transfer.dump'
```

Если dump завершился с ошибкой, остановитесь и не используйте частичный файл. Backend остаётся остановленным во время копирования, поэтому новые файлы/изменения не разойдутся со снимком БД. Далее:

```powershell
docker compose cp postgres:/tmp/relodoc-transfer.dump "$BackupDir\relodoc.dump"
docker compose cp backend:/app/storage "$BackupDir\storage"
Copy-Item .env "$BackupDir\.env"
```

Не используйте бинарное перенаправление `pg_dump > file` из Windows PowerShell 5.1: оно может повредить файл. `docker compose cp` копирует байты без перекодировки. Проверяйте успешное завершение каждой команды; не выполняйте перенос после ошибки.

Каталог содержит секреты и личные файлы. `backups/` и `.env` исключены проектным `.gitignore`; не загружайте этот каталог в GitHub или чат. Сохраните отдельную защищённую резервную копию.

### 11.2. Передать по SSH — PowerShell

```powershell
$ServerIp = Read-Host "Public IPv4 сервера Oracle"
$SshKey = Read-Host "Полный путь к private SSH key"
ssh -i "$SshKey" "ubuntu@$ServerIp" 'umask 077; mkdir -p ~/relodoc-transfer; chmod 700 ~/relodoc-transfer'
scp -i "$SshKey" "$BackupDir\.env" "$BackupDir\relodoc.dump" "ubuntu@${ServerIp}:~/relodoc-transfer/"
scp -i "$SshKey" -r "$BackupDir\storage" "ubuntu@${ServerIp}:~/relodoc-transfer/"
```

### 11.3. Восстановить на новой VM — Linux SSH

В ещё не запущенном новом `~/relodoc` вместо генератора окружения:

```bash
cd ~/relodoc
cp ~/relodoc-transfer/.env .env
chmod 600 .env
sudo docker compose up -d --wait postgres
sudo docker compose cp ~/relodoc-transfer/relodoc.dump postgres:/tmp/relodoc.dump
sudo docker compose exec -T postgres sh -c 'pg_restore --exit-on-error --clean --if-exists -U "$POSTGRES_USER" -d "$POSTGRES_DB" /tmp/relodoc.dump'
```

При ненулевом коде restore остановитесь: не запускайте backend и не удаляйте локальную копию данных. Пароли исходного `.env` создают на свежем PostgreSQL те же роли, которым принадлежат восстановленные объекты.

После успешного восстановления:

```bash
sudo docker compose create backend
sudo docker compose cp ~/relodoc-transfer/storage/. backend:/app/storage
sudo docker compose run --rm --no-deps --user 0:0 --entrypoint sh backend -c 'chown -R 10001:10001 /app/storage && find /app/storage -type d -exec chmod 700 {} + && find /app/storage -type f -exec chmod 600 {} +'
```

Вернитесь к разделу 7: задайте новый origin, настройте сеть и запустите стек. Переносимый `.env` может содержать старый адрес туннеля — его обязательно заменить. Проверьте вход прежней учётной записью, число кейсов, текущую и старую версию тестового документа. Наличие строк БД без скопированного storage не означает успешный перенос.

Сохраняйте исходный компьютерный снимок до проверки cloud-копии. Не возобновляйте старый бот с тем же токеном; локальное приложение при необходимости можно позже использовать с Telegram выключенным.

## 12. Обновлять код без удаления проекта

После отправки новых коммитов на GitHub, на сервере:

```bash
cd ~/relodoc
git status --short
git pull --ff-only
sudo docker compose -f docker-compose.yml -f compose.oracle.yml up --build -d --wait --wait-timeout 600
```

Если `git pull` сообщает о локальных правках/расхождении, остановитесь и разберите конфликт; не применяйте `reset --hard` поверх неизвестных изменений. Перед обновлением с миграциями сделайте согласованную резервную копию базы, файлов и `.env`. Git rollback не откатывает миграцию PostgreSQL автоматически. Не редактируйте уже применённые Flyway-файлы.

## 13. Резервная копия на сервере

Следующие команды выполняются в Bash. Они кратковременно останавливают приложение и бота, сохраняя PostgreSQL запущенным:

```bash
cd ~/relodoc
umask 077
RELODOC_BACKUP_DIR="$HOME/relodoc-backups/$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$RELODOC_BACKUP_DIR"
sudo docker compose stop backend frontend
sudo docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$RELODOC_BACKUP_DIR/database.dump"
```

Только после успешного дампа:

```bash
sudo docker compose cp backend:/app/storage "$RELODOC_BACKUP_DIR/storage"
cp .env "$RELODOC_BACKUP_DIR/.env"
sudo docker compose -f docker-compose.yml -f compose.oracle.yml up -d --wait
```

Скопируйте резервную копию с VM на отдельный защищённый носитель по SSH. Копия на том же boot volume не защищает от удаления VM/диска. Периодически проверяйте восстановление на отдельной тестовой базе. Защищайте права доступа к каталогу и секретам; не храните backup в публичном bucket.

## 14. Как применить этот пакет к GitHub — PowerShell

Распакуйте ZIP с сохранением путей **поверх** `C:\Users\EL.STEPURA\relodoc`. Добавляются только инструкция Oracle, отдельный Compose-файл и Caddyfile. README, основные Dockerfile, Compose, Auth, BFF, исходники приложения и миграции не меняются.

```powershell
cd C:\Users\EL.STEPURA\relodoc
git add docs/oracle-deployment.md compose.oracle.yml docker/caddy/Caddyfile
git commit -m "deploy: add Oracle HTTPS configuration and setup guide"
git push
```

Сначала отправьте пакет на GitHub, затем выполняйте серверный `git clone`. `.env`, private key, дампы и документы в коммит не включаются.

## Официальные источники

- Oracle Always Free и ограничения: https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm
- Проверка карты и регистрация: https://www.oracle.com/cloud/free/faq/
- Создание VM и SSH: https://docs.oracle.com/en-us/iaas/Content/Compute/tutorials/first-linux-instance/overview.htm
- Установка Docker на Ubuntu: https://docs.docker.com/engine/install/ubuntu/
- Caddy и постоянный запуск: https://caddyserver.com/docs/running
- Автоматический HTTPS: https://caddyserver.com/docs/automatic-https
- Принцип публичного DNS sslip.io / nip.io: https://sslip.io/

Провайдер может менять условия и интерфейс. Проверяйте квоты в своём аккаунте перед созданием ресурсов. Бесплатная квота и сторонний DNS не означают гарантированную доступность сервиса.
