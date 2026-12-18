# ANPR - Automatic Number Plate Recognition

Android-приложение для распознавания автомобильных номеров.

## Сборка через GitHub Actions

1. Загрузите код в GitHub-репозиторий
2. GitHub Actions автоматически соберёт APK
3. Скачайте APK из раздела Actions → Artifacts

## Структура проекта

```
anpr-project/
├── .github/workflows/build.yml   # GitHub Actions workflow
├── app/
│   ├── build.gradle.kts          # Модуль приложения
│   └── src/main/
│       ├── java/com/example/anpr/
│       │   ├── MainActivity.kt
│       │   ├── LicensePlateDetector.kt
│       │   └── CameraProcessor.kt
│       ├── res/
│       └── AndroidManifest.xml
├── build.gradle
├── settings.gradle
└── gradle/wrapper/
```

## Зависимости

- Android SDK 34
- Kotlin 1.9.20
- CameraX 1.3.1
- TensorFlow Lite 2.14.0