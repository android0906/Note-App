# Notes Backend

Отдельный Backend для Android-приложения Notes: Node.js 22, TypeScript, Express, MongoDB/Mongoose. Android-клиент использует этот API для регистрации, входа и двусторонней синхронизации через Retrofit/OkHttp.

## Возможности

- Регистрация и вход по Email/паролю; пароли хешируются Argon2id.
- JWT access token и случайный opaque refresh token. В MongoDB хранится только SHA-256-хеш refresh token; при обновлении токен ротируется.
- Выход, получение/изменение профиля, смена пароля и отзыв refresh-сессий.
- Ручной и автоматически обновляемый стиль пользователя для ИИ.
- CRUD заметок с изоляцией по владельцу.
- Удаление заметок через `deletedAt` tombstone для синхронизации. Обычный список скрывает удалённые заметки; пользовательской корзины нет.
- Лента изменений для двусторонней синхронизации заметок.
- Обработка заметок через Google Gemini Developer API и модель Gemma 4.
- Zod-валидация, Helmet, CORS, rate limiting, централизованная обработка ошибок и health endpoint.

## Требования

Node.js 20.9+ (рекомендуется 22 LTS), npm. Для локальной MongoDB через Compose нужен Docker Desktop. Вместо локальной БД можно использовать MongoDB Atlas.

## Быстрый запуск с Docker

1. Откройте папку `Notes-backend` в терминале.
2. Если файла `.env` ещё нет, создайте его командой `cp .env.example .env`.
3. Сгенерируйте секрет: `openssl rand -base64 48`, вставьте его вместо `CHANGE_ME...` в `JWT_ACCESS_SECRET`.
4. Выполните `npm install` и `docker compose up --build`.
5. Проверьте: `curl http://localhost:3000/api/health`.

Остановка: `docker compose down`. Данные остаются в Docker volume `notes_mongo_data`. Команда `docker compose down -v` удаляет volume и все данные MongoDB.

## Запуск без Docker

Установите MongoDB локально или создайте MongoDB Atlas cluster, скопируйте `.env.example` в `.env`, укажите `MONGODB_URI`, затем выполните:

```bash
npm install
npm run dev
```

Проверка сборки: `npm run typecheck && npm run build`; запуск собранной версии: `npm start`.

## MongoDB Atlas

Создайте кластер и Database User, добавьте IP сервера в Network Access (не оставляйте `0.0.0.0/0` без необходимости), скопируйте connection URI в `MONGODB_URI`. Если пароль содержит специальные символы, URL-encode их. Не публикуйте `.env`. В Docker Compose URI backend по умолчанию переопределяется на `mongodb://mongo:27017/notes`; для Atlas запускайте `npm run dev` или отредактируйте compose-конфигурацию.

## Переменные `.env`

| Имя | Назначение |
|---|---|
| `NODE_ENV` | development/test/production |
| `PORT` | HTTP-порт, по умолчанию 3000 |
| `MONGODB_URI` | URI MongoDB |
| `JWT_ACCESS_SECRET` | Секрет подписи JWT, минимум 32 символа |
| `JWT_ACCESS_TTL` | Срок access token, например `15m` |
| `REFRESH_TOKEN_TTL_DAYS` | Срок refresh-сессии |
| `CORS_ORIGIN` | Разрешённые web origins через запятую или `*` |
| `GEMINI_API_KEY` | Ключ из Google AI Studio. Хранится в `Notes-backend/.env` |
| `GEMINI_MODEL` | Идентификатор модели, по умолчанию `gemma-4-26b-a4b-it` |
| `AI_TIMEOUT_MS` | Таймаут запроса к Google в миллисекундах, по умолчанию 60000 |

AI-маршруты возвращают `503 AI_NOT_CONFIGURED`, пока не задан `GEMINI_API_KEY`.

## Формат ответа

Успех: `{"success":true,"data":{...}}`.

Ошибка: `{"success":false,"error":{"code":"...","message":"..."}}`.

## API

### Health

- `GET /api/health` — статус API и MongoDB, без авторизации.

### Авторизация

- `POST /api/auth/register` — `{ "name":"Имя", "email":"user@example.com", "password":"минимум8символов" }`
- `POST /api/auth/login` — `{ "email":"user@example.com", "password":"..." }`
- `POST /api/auth/refresh` — `{ "refreshToken":"SESSION_ID.SECRET" }`; старый refresh token отзывается, клиент должен сохранить новый.
- `POST /api/auth/logout` — `{ "refreshToken":"SESSION_ID.SECRET" }`.

`register` возвращает в `data` только профиль `{id, name, email, createdAt}`. `login` возвращает `user`, `accessToken`, `refreshToken` и `tokenType`. Access token передавайте в `Authorization: Bearer ACCESS_TOKEN`.

### Профиль (нужен Bearer token)

- `GET /api/users/me` — получить профиль. `data.avatarVersion` присутствует при наличии аватара.
- `PUT /api/users/me/avatar` — загрузить JPEG до 512 × 512 пикселей и 512 КиБ с `Content-Type: image/jpeg`. Backend декодирует изображение и убирает исходные метаданные.
- `GET /api/users/me/avatar` — получить фото авторизованного аккаунта. GET и PUT возвращают JPEG и `ETag` с SHA-256. При отсутствии фото GET возвращает 404. В коллекции `useravatars` хранится один документ на владельца.
- `PATCH /api/users/me` принимает `name`, `email` или оба поля. Успешный ответ содержит обновлённый профиль.
- `PATCH /api/users/me/password` — `{ "currentPassword":"...", "newPassword":"минимум8символов" }`. После смены пароля refresh-сессии отзываются, нужно войти заново.

### Стиль пользователя (нужен Bearer token)

- `GET /api/users/me/style` возвращает `manualText`, `learnedText` и `revision`.
- `PUT /api/users/me/style` принимает `text`, `baseRevision` и `editId`. При конфликте ревизии возвращается `409 USER_STYLE_CONFLICT`.

### Заметки (нужен Bearer token)

- `GET /api/notes` — активные заметки, сортировка по `updatedAt DESC`.
- `POST /api/notes` — `{ "id":"локальный-стабильный-id (необязательно)", "title":"Заголовок", "content":"Текст" }`.
- `GET /api/notes/:id` — получить заметку.
- `PATCH /api/notes/:id` — изменить `title` и/или `content`.
- `DELETE /api/notes/:id` — установить `deletedAt`. Если явно передан `clientUpdatedAt` и ID свободен, создаётся tombstone, даже если активная версия ни разу не отправлялась.
- `GET /api/notes/sync?since=2026-11-20T10:00:00.000Z` — получить изменения начиная со времени `since`, в том числе tombstones.

Android хранит стабильный UUID и отдельный cursor для каждого аккаунта. Владельца сервер определяет по JWT.

### AI (нужен Bearer token)

- `GET /api/ai/models` возвращает `availableModels` и `selectedModel`.

- `POST /api/ai/summarize` принимает `{ "text":"Полный текст заметки" }` и возвращает готовый конспект.
- `POST /api/ai/continue` принимает `{ "text":"Полный текст заметки" }` и возвращает всю заметку с дополнениями.

Для генерации требуется `GEMINI_API_KEY`. В `result` возвращается готовый текст заметки. Для персонализации клиент передаёт `personalize: true` и может добавить `manualDraft`. Сервер может отдельно вернуть `updatedUserStyle`. Длина входного текста ограничена 100 000 символами. Общая архитектура описана в [README проекта](../README.md).

### Примеры

```bash
curl http://localhost:3000/api/health

curl -X POST http://localhost:3000/api/auth/register \\
  -H 'Content-Type: application/json' \\
  -d '{"name":"Алексей","email":"alex@example.com","password":"A-strong-password-123!"}'

curl http://localhost:3000/api/users/me \\
  -H "Authorization: Bearer ${ACCESS_TOKEN:?Set ACCESS_TOKEN to the token returned by login}"
```

## Android-клиент

Debug-сборка Android по умолчанию подключается к `http://10.0.2.2:3000/` с эмулятора. Для физического телефона укажите LAN-адрес компьютера через Gradle-параметр `-PnotesDebugApiBaseUrl=http://<LAN-IP>:3000/`. Для production настройте HTTPS.

## Перед публичным production-развёртыванием

Нужно дополнительно настроить HTTPS/reverse proxy, backup MongoDB, мониторинг и централизованные логи, а также провести нагрузочное и security-тестирование. Не храните `.env` в Git и не встраивайте AI API key/JWT secret в APK.


## Notes sync contract

The Android client and this backend use the following note fields:

- `id`: stable client-generated UUID stored as MongoDB `_id`.
- `clientUpdatedAt`: client-side version timestamp in Unix milliseconds; used for Last Write Wins.
- `updatedAt`: timestamp assigned by MongoDB when the write is applied. The change-feed boundary comes from the same clock.
- `revision`: server-side per-note revision, incremented when a newer version is accepted.
- `deletedAt`: tombstone timestamp. Deleted records remain in the sync feed.

Endpoints:

- `GET /api/notes` — active notes owned by the authenticated user.
- `GET /api/notes/sync?since=ISO_DATE` — changed notes including tombstones. The cursor is inclusive (`updatedAt >= since`); clients must upsert/deduplicate by `id`.
- `POST /api/notes` — `{ "id": "stable-uuid", "title": "...", "content": "...", "clientUpdatedAt": 1730000000000 }`.
- `PATCH /api/notes/:id` — `{ "title": "...", "content": "...", "clientUpdatedAt": 1730000000001 }`.
- `DELETE /api/notes/:id` — JSON body `{ "clientUpdatedAt": 1730000000002 }`.

The server derives `userId` from the access token; clients must never submit an owner ID. Replaying the same version is idempotent. For an equal `clientUpdatedAt`, the first active version accepted by the server wins and a deletion takes precedence over an active version. A POST for an ID belonging to another account returns a conflict. PATCH and DELETE cannot change another account’s note.

Registration creates the account only and returns the user profile. It does not issue tokens; the client must call login separately.

Client timestamps determine conflict resolution. A device with a clock far ahead can win against edits made later in real time. A device that has already seen that version advances its own timestamp by at least 1 ms for its next edit. `serverTime` is used only for fetching changes.

## Интеграционные тесты

```bash
npm run typecheck
npm run build
NOTES_TEST_MONGODB_URI=mongodb://127.0.0.1:27019 npm test
```

Для тестов укажите отдельный экземпляр MongoDB. Тесты создают случайную БД с префиксом `notes_test_` и запускают HTTP-сервер на свободном loopback-порту.
