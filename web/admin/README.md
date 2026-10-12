# Velure Admin

Локальная React-панель для multipart-загрузки и просмотра видео.

## Запуск

Из корня репозитория запустите инфраструктуру и backend:

```bash
docker compose up -d
VIDEO_STORAGE_ACCESS_KEY=minioadmin \
VIDEO_STORAGE_SECRET_KEY=minioadmin \
./gradlew bootRun
```

В отдельном терминале запустите frontend:

```bash
cd web/admin
pnpm install
pnpm dev
```

Откройте `http://127.0.0.1:5173` и вставьте JWT access token в поле в правом верхнем углу.
Токен хранится только в `sessionStorage` текущей вкладки.

## Production build

```bash
pnpm build
```

По умолчанию frontend обращается к API на том же origin. Для отдельного backend-хоста задайте
`VITE_API_BASE_URL` во время сборки. В dev-режиме Vite проксирует `/api` на `http://localhost:8080`.
