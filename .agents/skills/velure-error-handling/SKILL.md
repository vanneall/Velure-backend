---
name: velure-error-handling
description: >-
  Проектируй, реализуй и проверяй обработку ошибок Velure Backend. Применяй для доменных
  исключений feature-модулей, ErrorHost и ErrorCode, валидации нескольких полей,
  ControllerAdvice, ErrorResponse и описания ошибок в OpenAPI, а также для отказов
  доступа, сбоев зависимостей и неверных HTTP-статусов.
---

# Обработка ошибок Velure

Проследи путь от условия отказа до HTTP-ответа. Сверь валидатор, сервис, datasource, фильтры,
обработчики, OpenAPI и тестовые примеры. Для каждой ошибки определи условие, поля, доменный тип,
публичный код, безопасное сообщение и статус. Сохраняй действующий контракт при рефакторинге.

## Контракт OpenAPI

При изменении публичного поведения сначала примени `velure-api-design`. В
`feature/<модуль>/src/main/resources/openapi.yaml` опиши все предусмотренные ошибки каждой операции.

- В `description` поля запроса или параметра укажи полный код и условие по-русски.
  Например, у `birth_info.date` укажи «`ACTOR.INVALID_BIRTH_DATE` — дата рождения раньше
  1 января 1900 года или позже сегодняшней даты». Правило для нескольких полей опиши у каждого.
- В `responses` укажи фактический статус, включая доменный `400`. В `description` ответа перечисли
  коды, условия и затронутые поля Markdown-списком. Для одного статуса используй один ответ.
  Общие ответы переиспользуй через `$ref`. Учитывай, какие проверки Spring выполняет до входа в сервис.
- В `content.application/json.examples` добавь пример для каждого кода, включая несколько нарушений
  в одном запросе. Проверь совпадение `code`, `description`, `details` и статуса с реальным обработчиком.
  Для `details.items` укажи `$ref` на объект `ErrorDetail` с полями `code`, `description`, `field_name`.
- Проверь ссылки, примеры и отображение в Swagger UI. Сверяй опубликованные коды с клиентами.
  Если есть `docs/openapi-errors.yaml`, учитывай статус документа. Черновик не задаёт действующий контракт.

## Владелец ошибки

| Категория | Где обрабатывать |
| --- | --- |
| Валидация входа | API распознаёт ошибки JSON, типов и ограничений параметров. Общий обработчик формирует детали. |
| Бизнес-правило | Сервис или доменный валидатор выбрасывает типизированное исключение своего модуля. |
| Аутентификация и доступ | Spring Security обрабатывает отказ в цепочке фильтров. Ошибки операций входа и обновления токена принадлежат `auth`. |
| Инфраструктура | Адаптер распознаёт конкретный сбой БД или внешнего сервиса и сохраняет исходную причину. |
| Непредвиденный сбой | Последний общий обработчик возвращает `500 APPLICATION.INTERNAL_ERROR` с безопасным описанием. |

## Пакет и доменные исключения

Создай в каждой фиче отдельный пакет `com.points.velurebackend.<feature>.internal.errors`.
Расположи `errors` непосредственно внутри `internal`, рядом с `api`, `data` и `domain`.
Объявляй типы фичи с видимостью `internal`. Общие интерфейсы, исключение и фабрики бери из
`com.points.velurebackend.core.api.errors` модуля `:core:api`.

```text
<feature>/internal/
├── errors/
│   ├── <Feature>ErrorHost.kt
│   ├── <Feature>ErrorCode.kt
│   └── <Feature>DomainException.kt
└── api/
    └── <Feature>ControllerAdvice.kt
```

- В `<Feature>ErrorHost` реализуй `ErrorHost`. Задай стабильное имя домена в `UPPER_SNAKE_CASE`.
- В одном enum `<Feature>ErrorCode : ErrorCode` перечисли причины ошибок модуля.
  У каждой причины должен быть короткий безопасный текст на английском в `description`.
  Переименование константы меняет публичный код, поскольку `ErrorCode` использует `name`.
- Создай `sealed class <Feature>DomainException` на базе `DomainException`. Передай ему
  `message`, хост модуля, типизированный код и при наличии `cause`. От него наследуй
  конкретные исключения. Храни в домене только данные об отказе. HTTP-статус и DTO принадлежат API.
- Выбрасывай конкретное исключение в месте обнаружения ошибки. По умолчанию используй
  `errorCode.description`. Для уточнения допустим безопасный контекст, например публичный ID
  запрошенного ресурса. Для пакетной операции указывай ID отсутствующей сущности.

Пример для `actor` показывает часть кодов и два вида исключений.

```kotlin
internal object ActorErrorHost : ErrorHost {
    override val name = "ACTOR"
}

internal enum class ActorErrorCode(val description: String) : ErrorCode {
    NOT_FOUND("Actor was not found"),
    INVALID_FULL_NAME("Full name is invalid"),
    INVALID_BIRTH_DATE("Birth date is invalid"),
    VALIDATION_FAILED("Actor validation failed"),
}

internal sealed class ActorDomainException(
    errorCode: ActorErrorCode,
    message: String = errorCode.description,
    cause: Throwable? = null,
) : DomainException(message, ActorErrorHost, errorCode, cause)

internal class ActorNotFoundException(
    message: String = ActorErrorCode.NOT_FOUND.description,
) : ActorDomainException(ActorErrorCode.NOT_FOUND, message)

internal data class ActorFieldError(val fieldName: String, val errorCode: ActorErrorCode)

internal class ActorValidationException(
    errorCode: ActorErrorCode,
    val fieldErrors: List<ActorFieldError> = emptyList(),
) : ActorDomainException(errorCode)
```

## Валидация нескольких полей

1. Создай локальный список нарушений на один вызов валидатора. Проверь все независимые правила
   до обращения к БД и записи данных. Не прерывай проверку первым `throw`, `require` или `return`.
2. Каждое нарушение содержит код правила и публичный путь к полю в `snake_case`, например
   `birth_info.date`. Для связи между полями отметь каждое затронутое поле. Проверяй связь,
   только если исходные значения допустимы. Сохраняй порядок проверок и исключай повторы пары
   «поле, код». Разные нарушенные правила одного поля сохраняй отдельно.
3. При пустом списке продолжи операцию. Иначе выброси одно `<Feature>ValidationException`
   с полным списком. При одной уникальной причине сохрани её код, даже если затронуто несколько
   полей. При разных причинах используй `<HOST>.VALIDATION_FAILED`.
4. В обработчике верни `400` и все нарушения в `details`, включая случай с одним полем.
   Ошибки разбора JSON и привязки параметров обрабатывает общий слой MVC. Если поле определить
   невозможно, верни пустой список.

Пример завершения проверки в валидаторе после сбора всех нарушений.

```kotlin
if (errors.isNotEmpty()) {
    val code = errors.map { it.errorCode }.distinct().singleOrNull() ?: ActorErrorCode.VALIDATION_FAILED
    throw ActorValidationException(code, fieldErrors = errors.toList())
}
```

## ControllerAdvice фичи

**Одно конкретное исключение — один метод с `@ExceptionHandler`.** Даже при одинаковом статусе
создай отдельный метод для каждого типа. Не перехватывай в модульном advice базовые
`<Feature>DomainException`, `DomainException`, `Exception` или стандартные исключения коллекций.
Не выбирай статус через общий `when` по всем кодам фичи.

Укажи строкой корневой пакет фичи в `basePackages` и поставь `@Order(0)`. В каждом методе
выбери статус и передай исключение в `ErrorResponseFactory.create`. Фабрика берёт
`exception.message` для `description`, формирует `<HOST>.<REASON>` через
`ErrorCodeFactory.create(exception.errorHost, exception.errorCode)` и ставит время UTC.
Для каждого элемента `details` используй код и описание его собственного правила.

```kotlin
@RestControllerAdvice(basePackages = ["com.points.velurebackend.actor"])
@Order(0)
internal class ActorControllerAdvice {
    @ExceptionHandler(ActorNotFoundException::class)
    fun handleActorNotFound(exception: ActorNotFoundException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponseFactory.create(exception))

    @ExceptionHandler(ActorValidationException::class)
    fun handleActorValidation(exception: ActorValidationException): ResponseEntity<ErrorResponse> {
        val details = exception.fieldErrors.map { error ->
            ErrorDetail(
                code = ErrorCodeFactory.create(exception.errorHost, error.errorCode),
                description = error.errorCode.description,
                fieldName = error.fieldName,
            )
        }
        return ResponseEntity.badRequest().body(ErrorResponseFactory.create(exception, details))
    }
}
```

## Общие обработчики и HTTP-статусы

- Оставь `ApplicationControllerAdvice` с `@Order(Ordered.LOWEST_PRECEDENCE)` для общих ошибок MVC
  и непредвиденных сбоев. Сохраняй предусмотренные Spring статусы и заголовки.
  Не превращай произвольные `NullPointerException`, `IllegalStateException` или ошибки записи ответа в `400`.
- На границе модулей переводи известный отказ в ошибку вызывающего сценария, если этого требует его контракт.
- Для отказов до контроллера формируй тот же JSON через `AuthenticationEntryPoint` для `401`
  и `AccessDeniedHandler` для `403`. Не раскрывай существование аккаунта или причину отказа при входе.
  Отличай невалидный токен от сбоя хранилища при его проверке.

| Статус | Условие |
| --- | --- |
| `400` | Некорректный JSON, тип, обязательное поле или параметр запроса. |
| `401` / `403` | Нет действительной аутентификации / у аутентифицированного пользователя нет права на действие. |
| `404` / `409` | Конкретный ресурс отсутствует / операция конфликтует с текущим состоянием ресурса. |
| `405` / `406` | Метод недоступен / невозможно вернуть запрошенный формат ответа. |
| `413` / `415` | Превышен размер тела / формат входных данных не поддерживается. |
| `422` / `429` | Корректный по структуре запрос невозможно обработать по смыслу / превышен лимит запросов. |
| `500` / `503` | Непредвиденная внутренняя ошибка / временная недоступность сервиса. |

Это правила выбора статуса при обработке. Перечень ответов в Swagger определяет `velure-api-design`.
Например, для `VIDEO.STORAGE_UNAVAILABLE` уже используется `502`. Не заменяй его на `503` без согласования.

## Формат ответа

Возвращай `ErrorResponse` в формате `application/json`. Клиент принимает решение по HTTP-статусу
и `code`. В `details` всегда передавай массив объектов `ErrorDetail` или `[]`.
Сохраняй `X-Trace-Id` из `LoggingFilter` в заголовке ответа.

```json
{
  "code": "ACTOR.VALIDATION_FAILED",
  "description": "Actor validation failed",
  "details": [
    {
      "code": "ACTOR.INVALID_FULL_NAME",
      "description": "Full name is invalid",
      "field_name": "full_name"
    },
    {
      "code": "ACTOR.INVALID_BIRTH_DATE",
      "description": "Birth date is invalid",
      "field_name": "birth_info.date"
    }
  ],
  "timestamp": "2026-09-20T14:25:31Z"
}
```

Не передавай клиенту `cause`, стек вызовов, классы исключений, SQL, данные инфраструктуры,
отклонённые значения и секреты. При преобразовании технического исключения сохрани причину
в `cause` и задай безопасный доменный `message`.

## Перехват, восстановление и логирование

- Для ожидаемого бизнес-отказа используй исключение фичи. `require` и `requireNotNull` оставь для внутренних
  предусловий, `check` для инвариантов состояния. Не определяй публичный код по одному лишь типу
  `IllegalArgumentException` или `NoSuchElementException`.
- Перехватывай исключение там, где можешь его осмысленно преобразовать, восстановиться или освободить ресурсы.
  Сохраняй `cause`. В частности, возвращай `USER.EMAIL_ALREADY_EXISTS` только при подтверждённом конфликте
  уникальности email. Остальные `DataIntegrityViolationException` не маскируй под этот конфликт.
- Используй `runCatching`, когда явно разбираешь `Result`. Не скрывай сбои через `getOrNull` или
  `getOrDefault` без предусмотренного запасного сценария. В корутинах пробрасывай `CancellationException`,
  как в функции `runCatchingSuspend` модуля `:core:coroutines`.
- В фоновых задачах обрабатывай ошибку в самой задаче. Сохраняй состояние сбоя и освобождай ресурсы,
  если этого требует сценарий. Например, в `VideoProcessingService` сбой превью и сбой HLS
  по-разному влияют на готовность видео.
- Ожидаемая валидация — без отдельной записи или `DEBUG`, бизнес-отказ — `DEBUG` или `INFO`,
  подозрительная активность — `WARN`, сбой зависимости — `WARN` или `ERROR`, непредвиденная ошибка — `ERROR`.
- Для технического сбоя записывай стек один раз. Учитывай существующее логирование стадий
  `map/process/respond` в `RequestHandler.kt` модуля `:core:logging`. Используй MDC `trace_id`. Не логируй пароли,
  токены, персональные данные и содержимое запроса с секретами.

## Проверка изменения

- Покрой каждый предусмотренный сценарий отдельным unit-тестом на соответствующем уровне.
  Проверяй тип исключения, `errorHost`, `errorCode`, итоговый публичный код, `message` и сохранение
  `cause` при преобразовании. В datasource проверь отсутствующий ID, в сервисе — передачу
  исходного исключения и отсутствие записи после ошибки.
- В валидаторе проверь одно нарушение, несколько независимых ошибок, общее правило двух полей
  и корректный ввод. Сравни весь список пар «поле, код». Проверь отсутствие дублей.
- Через MockMvc проверь статус, заголовки, `application/json`, публичный код, описание, UTC, пустые
  и заполненные `details`, имена полей и отсутствие технических данных. Сверь ответ и примеры с OpenAPI.
- При изменении области действия или порядка обработчиков проверь несколько модулей в одном Spring-контексте
  с реальным набором advice. Для `401` и `403` подключи цепочку фильтров. Изолированный `standaloneSetup`
  с выбранными вручную обработчиками не проверяет их приоритет в приложении.
- Для затронутых сценариев проверь отрицательные случаи. Например, непредвиденный сбой даёт `500`,
  нарушение другого ограничения БД не становится конфликтом email, ошибка одной фичи не получает чужой префикс.
  Отдельно укажи, какие проверки выполнены и какие расхождения с опубликованным контрактом остались.
