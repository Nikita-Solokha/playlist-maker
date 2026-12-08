# Playlist Maker

Учебное Android-приложение для поиска музыки и организации плейлистов. Приложение запрашивает треки из iTunes Search API, сохраняет избранное и плейлисты локально, поддерживает прослушивание доступных фрагментов.

## Сборка

Требуются Android Studio Ladybug или новее с Android SDK 35, JDK 17 и доступ к репозиториям Google и Maven Central. Kotlin 2.0.21, Android Gradle Plugin 8.6.1, Gradle 8.10.2. Минимальная версия Android — 7.0 (API 24).

```sh
./gradlew assembleDebug testDebugUnitTest
```

APK будет создан в `app/build/outputs/apk/debug/`. Установите APK на устройство или эмулятор с доступом в интернет для поиска и воспроизведения фрагментов. Локальные данные хранятся в Room, история поисковых запросов — в DataStore. Сетевой поиск использует Retrofit, зависимости приложения управляются Koin.
