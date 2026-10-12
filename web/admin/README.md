# Velure Admin

Локальная React-панель для авторизации, управления сессией, просмотра каталога,
multipart-загрузки и воспроизведения видео.

## Запуск

Из корня репозитория запустите инфраструктуру и backend:

```bash
docker compose up -d
./gradlew bootRun
```

В отдельном терминале запустите frontend:

```bash
cd web/admin
pnpm install
pnpm dev
```

Откройте `http://127.0.0.1:5173` и войдите или зарегистрируйтесь через интерфейс.
Access и refresh токены хранятся в `localStorage`. При ответе `401` frontend один раз
обновляет пару токенов через `/v1/api/auth/refresh` и повторяет исходный запрос.

## Production build

```bash
pnpm build
```

По умолчанию frontend обращается к API на том же origin. Для отдельного backend-хоста задайте
`VITE_API_BASE_URL` во время сборки. В dev-режиме Vite проксирует `/api` на `http://localhost:8080`.
