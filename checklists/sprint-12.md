# Самопроверка Playlist Maker

- [x] Сборка APK и unit-тесты — `./gradlew assembleDebug testDebugUnitTest`.
- [x] Главное меню и переходы между экранами — `PlaylistHost` в `MainActivity.kt`.
- [x] Поиск через iTunes, состояния загрузки и ошибки, повтор запроса — `ItunesClient`, `TracksRepositoryImpl`, `SearchViewModel`, экран поиска.
- [x] Системные действия настроек и строки в ресурсах — экран настроек, `strings.xml`.
- [x] Создание и просмотр плейлистов, выбор плейлиста в нижней панели — `PlaylistHost`, `MusicRepository`, `MusicDao`.
- [x] Избранное, добавление трека, сведения и воспроизведение доступного фрагмента — `PlaylistHost`, `SearchViewModel`, `MusicDao`.
- [x] Хранение треков, плейлистов и связей в Room; история запросов в DataStore — `Data.kt`.
- [x] Удаление плейлиста и трека, слияние без дублей и подтверждение операций — `MusicDao`, `MusicRepository`, диалоги в `PlaylistHost`.
- [x] Проверки операций базы — `MusicDaoTest`; проверка инициализации зависимостей — `ApplicationTest`.

Визуальная проверка на устройстве или эмуляторе в текущей среде не выполнялась.
