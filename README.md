# Запуск Velure для агента

## Требования

- JDK 25: он задан как Gradle toolchain в `build.gradle.kts`. Проверьте `java -version`; если JDK 25 не установлен, Gradle может попытаться загрузить toolchain при соответствующей локальной настройке.
- Docker с Compose (`docker compose version`) для PostgreSQL 17 и MinIO.
- Для веб-панели: Node.js и pnpm 11.25.0 (версия pnpm указана в `web/admin/package.json`).

Запускайте команды из корня репозитория, если не указано иное. Используйте `./gradlew`, системный Gradle не требуется.

## Локальный запуск

```bash
docker compose up -d
docker compose ps
./gradlew bootRun
```

Compose поднимает PostgreSQL на `localhost:5432`, MinIO API на `localhost:9000`, консоль MinIO на `http://localhost:9001` и однократный `minio-init`, создающий приватные бакеты `videos` и `previews`. Backend слушает `http://localhost:8080`. При запуске применяются миграции Flyway и JPA проверяет схему (`ddl-auto: validate`). Значения для локальной среды берутся из `src/main/resources/application.yaml` и `compose.yaml`.

Для существующего локального окружения выполните `docker compose up -d minio-init`, чтобы создать второй бакет. Вне Compose подготовьте отдельный приватный бакет `PREVIEW_BUCKET` (по умолчанию `previews`) с доступом на чтение, запись и удаление для тех же учётных данных S3. Для подписанных ссылок на изображения задайте `PREVIEW_URL_TTL` (по умолчанию `6h`). Сохраните доступ к `VIDEO_BUCKET` для ранее загруженных изображений.

В отдельном терминале запустите веб-панель:

```bash
cd web/admin
pnpm install --frozen-lockfile
pnpm dev
```

Откройте `http://127.0.0.1:5173`. Vite проксирует `/api` и `/v1` на `http://localhost:8080`. В панели можно зарегистрироваться или войти, работать с каталогом и загрузкой видео. Подробнее: [web/admin/README.md](web/admin/README.md).

## Проверка и сборка

```bash
./gradlew test
./gradlew bootJar
docker build -t velure-backend .
```

`Dockerfile` ожидает собранный JAR в `build/libs` и использует Java 25 JRE. При запуске контейнера backend настройте доступ к PostgreSQL и MinIO через `DB_URL` и `VIDEO_STORAGE_ENDPOINT`: значения `localhost` по умолчанию относятся к самому контейнеру. При необходимости также задайте `DB_USERNAME`, `DB_PASSWORD`, `VIDEO_STORAGE_ACCESS_KEY`, `VIDEO_STORAGE_SECRET_KEY` и `JWT_SECRET`.

Для остановки локальной инфраструктуры: `docker compose down`. Команда `docker compose down -v` удаляет также локальные данные PostgreSQL и MinIO.

## Где искать детали

- [README_SERVICES.md](README_SERVICES.md) — модули, доступные данные и API.
- `src/main/resources/application.yaml` — конфигурация приложения и переменные окружения.
- `compose.yaml` — локальные сервисы, порты и учётные данные для разработки.
- `settings.gradle.kts` и `feature/*/build.gradle.kts` — состав модулей и генерация API-кода.

Не используйте локальные значения паролей и `JWT_SECRET` по умолчанию вне среды разработки.
