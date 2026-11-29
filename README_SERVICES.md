# Сервисы и данные Velure

Backend — одно Spring Boot приложение с модулями `feature:*`, а не набор отдельных серверов. Ниже указаны его функциональные области и данные, доступные через API.

| Модуль | За что отвечает и что можно получить | API |
| --- | --- | --- |
| `auth` | Регистрация, вход, обновление и отзыв токенов, данные учётной записи | `/v1/api/auth/*` |
| `user` | Профиль текущего пользователя, аватар и фон, его отзывы и статистика оценок | `/api/v1/profile/*` |
| `video` | Каталог фильмов и тизеров, карточка и метаданные видео, обложка, ссылка на воспроизведение, загрузка частей видео, жанры | `/api/v1/videos/*`, `/api/v1/genres/*` |
| `actor` | Список и карточки актёров, фильмография, выборка по ID | `/api/v1/actors/*` |
| `review` | Оценки и отзывы к видео, распределение оценок | `/api/v1/videos/{videoId}/reviews*` |
| `watch-later` | Персональный список «Смотреть позже» | `/api/v1/watch-later/*` |
| `watch-history` | История просмотров, прогресс и список «Продолжить просмотр» | `/api/v1/watch-history/*` |
| Корневой `src` | Поиск фильмов и актёров по строке запроса | `GET /api/v1/search?query=...` |

`core:*` содержит общие контракты и инфраструктурные утилиты (`api`, `db`, `coroutines`, `logging`, `uuid`); самостоятельных HTTP API у этих модулей нет. PostgreSQL хранит данные приложения, MinIO — объекты видео и изображений. `web/admin` — отдельный React-клиент для работы с backend.

## Где читать API

Источники контрактов — `feature/<модуль>/src/main/resources/openapi.yaml`:

- [Авторизация](feature/auth/src/main/resources/openapi.yaml)
- [Профиль](feature/user/src/main/resources/openapi.yaml)
- [Видео и жанры](feature/video/src/main/resources/openapi.yaml)
- [Актёры](feature/actor/src/main/resources/openapi.yaml)
- [Отзывы](feature/review/src/main/resources/openapi.yaml)
- [Смотреть позже](feature/watch-later/src/main/resources/openapi.yaml)
- [История просмотра](feature/watch-history/src/main/resources/openapi.yaml)

Для поиска отдельного OpenAPI-файла нет: маршрут и формат ответа определены в [SearchController.kt](src/main/kotlin/com/points/velurebackend/api/search/SearchController.kt). Контракты модулей используются для генерации кода при сборке. В проекте не настроен общий Swagger UI; читайте YAML-файлы напрямую. Для локального вызова используйте базовый адрес `http://localhost:8080` и учитывайте требования авторизации, описанные в соответствующем контракте.
