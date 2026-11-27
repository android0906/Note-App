# Note App

![Иконка Note App](app/src/main/res/mipmap-xhdpi/ic_launcher.webp)

Android-клиент для заметок на Kotlin и Jetpack Compose. Регистрация, профиль и синхронизация работают через [Notes-backend](../Notes-backend/README.md). Room хранит заметки и состояние синхронизации, поэтому после входа их можно создавать, править и удалять без сети. Список поддерживает поиск, теги и фильтрацию по нескольким тегам.

В редакторе доступны заголовки, жирный текст, списки и автосохранение. Действия «Дописать» и «Сделать конспект» отправляют текст на сервер и показывают результат перед применением. В профиле доступны редактирование имени и почты, аватар и персональный стиль для ИИ.

## Сборка и запуск

1. Запустите соседний [Notes-backend](../Notes-backend/README.md) и MongoDB.
2. Откройте папку `Notes` в Android Studio с JDK 17 и SDK 35. Android Studio создаёт `local.properties` с путём к SDK.
3. Запустите debug-сборку в эмуляторе. По умолчанию она обращается к серверу по адресу `http://10.0.2.2:3000/`.
4. Для физического устройства укажите LAN-адрес компьютера с сервером. Release использует HTTPS-адрес из `app/build.gradle.kts`.

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleDebug -PnotesDebugApiBaseUrl=http://192.168.1.10:3000/
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

Для ввода заметок на нескольких языках добавьте нужные раскладки в настройках клавиатуры Android. В Gboard откройте «Настройки → Языки → Добавить клавиатуру» и переключайте язык долгим нажатием на пробел.

Общая архитектура и сценарии тестирования описаны в [README проекта](../README.md). Маршруты сервера приведены в [документации API](../Notes-backend/README.md).

## Лицензия

[MIT License](LICENSE). Copyright (c) 2026 Megrur Niftiyev.
