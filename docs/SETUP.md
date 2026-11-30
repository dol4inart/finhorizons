# SETUP — окружение и локальная разработка

## JDK

Минимум **JDK 17** (AGP 8.9 требует 17). Варианты:

- Android Studio поставляется со встроенным JetBrains Runtime (JBR 17/21) — для сборок этого достаточно, отдельный JDK не нужен.
- Системный JDK: Eclipse Temurin 17 (`sudo apt install openjdk-17-jdk` на Ubuntu). Axiom JDK тоже подойдёт, если это 17+ — проверь `java -version`.

## Android SDK (для `:app-android` и компиляции `:core` под android)

В Android Studio: SDK Manager → `Android SDK Platform 36`, `SDK Build-Tools 36.0.0`, Command-line tools. Или:

```bash
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"
```

Устройство: Pixel 10a (Android 17) запускает приложение с targetSdk 36 без проблем (forward-compatible).

## Gradle wrapper

В репозитории лежит `gradle/wrapper/gradle-wrapper.properties` (Gradle 8.14), но бинарный `gradle-wrapper.jar` не коммитится. Один раз локально:

```bash
gradle wrapper --gradle-version 8.14   # или позволь Android Studio сгенерировать при импорте проекта
```

До этого можно звать системный `gradle` напрямую. CI использует `gradle/actions/setup-gradle`, wrapper ему не нужен.

## Команды

```bash
./gradlew :core:desktopTest        # unit-тесты ядра (включая миграцию legacy-базы и round-trip xlsx/csv)
./gradlew :core:detekt             # статический анализ
./gradlew :app-android:assembleDebug   # debug-APK (после появления модуля)
./gradlew :app-desktop:run         # desktop-приложение на Ubuntu
```

Рабочая директория тестов — модуль `core`, поэтому samples ищутся в `../samples` (переопределить: `-Dfinhorizons.samples=/path`).

## Что НЕ ставить

Без облаков/аккаунтов: приложение и CI не ходят в сеть за чем-либо, кроме скачивания зависимостей Gradle при первой сборке.
