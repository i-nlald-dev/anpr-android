# ANPR Android App - License Plate Recognition

Проект для распознавания автомобильных номеров на Android устройствах.

## Структура проекта

```
anpr-project/
├── app/
│   ├── src/main/
│   │   ├── java/com/example/anpr/
│   │   │   ├── MainActivity.kt
│   │   │   ├── LicensePlateDetector.kt
│   │   │   └── CameraProcessor.kt
│   │   ├── res/
│   │   │   ├── layout/activity_main.xml
│   │   │   ├── values/
│   │   │   │   ├── strings.xml
│   │   │   │   ├── colors.xml
│   │   │   │   └── themes.xml
│   │   │   └── values-ru/
│   │   │       └── strings.xml
│   │   └── AndroidManifest.xml
│   └── build.gradle.kts
├── build.gradle
├── settings.gradle
└── README.md
```

## Компоненты

### MainActivity.kt
Основной экран приложения с интеграцией CameraX и UI для отображения результатов.

### LicensePlateDetector.kt
Класс для загрузки TFLite модели и выполнения инференса.

### CameraProcessor.kt
Обработка кадров видео с использованием OpenCV для улучшения качества детекции.

## Зависимости

- **CameraX** - захват видео с камеры
- **TensorFlow Lite** - лёгкий ML runtime для мобильных устройств
- **OpenCV** (опционально) - обработка изображений

## Подготовка модели

1. Обучите модель на датасете ANPR или используйте существующую:
   - YOLOv8 для детекции номеров
   - CRNN для распознавания текста
   
2. Экспортируйте в формат TFLite:
   ```bash
   # Пример экспорта из PyTorch
   python export_tflite.py
   ```

3. Разместите файл `model.tflite` в `app/src/main/assets/`

## Сборка приложения

```bash
# Debug сборка
./gradlew assembleDebug

# Release сборка
./gradlew assembleRelease
```

## Лицензия

MIT License

## Автор

OpenClaw Assistant
