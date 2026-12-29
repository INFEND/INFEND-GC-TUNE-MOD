# INFEND GC-Tune ADB Edition 0.2.0
Независимый экспериментальный проект, не форк оригинального GC-Tune. Пакет com.infend.gctuneadb устанавливается отдельно. Без root и UID 1000. Поддерживает авторизованный Shizuku ADB или ручную выдачу WRITE_SECURE_SETTINGS. Нет оригинальных модулей, ITZ и системных шрифтов.
 
## Сборка
JDK 17, Android SDK 35, Gradle 8.11.1. GitHub Actions → Build APK → Artifacts. Отладочная подпись может отличаться между сборками. Не проверено на OriginOS 7/Android 17.

## Использование
Запустить Shizuku через беспроводную отладку, открыть приложение и явно подтвердить выдачу разрешения. Альтернатива: adb shell pm grant com.infend.gctuneadb android.permission.WRITE_SECURE_SETTINGS. Для параметров экрана выдать WRITE_SETTINGS. Перед удалением восстановить исходные значения. Запись может быть ограничена производителем. Приложение не выполняет произвольные команды и не обращается к Game Cube за повышением привилегий.

## Тесты
bash tests/run.sh — автономная проверка транзакций; Android lint и сборка в CI. 
