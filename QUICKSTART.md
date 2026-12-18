# Quick Start Guide - License Plate Recognition Android App

## Структура проекта

```
anpr-project/
├── app/
│   ├── build.gradle.kts              # Модуль приложения
│   ├── src/main/
│   │   ├── java/com/example/anpr/
│   │   │   ├── MainActivity.kt        # Главный экран
│   │   │   ├── LicensePlateDetector.kt # TFLite inference
│   │   │   └── CameraProcessor.kt     # Обработка изображений
│   │   ├── res/
│   │   │   ├── layout/
│   │   │   │   └── activity_main.xml
│   │   │   ├── values/
│   │   │   │   ├── strings.xml         # Английские строки
│   │   │   │   ├── colors.xml
│   │   │   │   └── themes.xml
│   │   │   └── values-ru/
│   │   │       └── strings.xml          # Русские строки
│   │   └── AndroidManifest.xml          # Манифест приложения
├── build.gradle                        # Project-level Gradle
├── settings.gradle                       # Настройки Gradle
├── README.md                            # Этот файл
└── PROJECT_README.md                      # Подробная документация
```

## Установка и сборка

### Требования
- Android Studio Arctic Fox (2020.3.1) или новее
- JDK 11 или выше
- Android SDK с API level 34

### Шаги сборки

1. **Откройте проект в Android Studio**
   ```bash
   android-studio anpr-project/
   ```

2. **Синхронизируйте Gradle**
   - File → Sync Project with Gradle Files

3. **Подготовьте ML модель**
   - Получите или обучите TFLite модель для детекции номеров
   - Поместите `model.tflite` в `app/src/main/assets/`

4. **Соберите APK**
   ```bash
   ./gradlew assembleDebug
   ```

5. **Установите на устройство**
   ```bash
   ./gradlew installDebug
   ```

## Подготовка модели

### Варианты моделей:

1. **Готовые модели:**
   - YOLOv8-nano для детекции номеров
   - CRNN для OCR распознавания текста

2. **Обучение собственной модели:**
   ```python
   # Пример обучения на PyTorch + Ultralytics
   pip install ultralytics
   yolo train data=plates.yaml model=yolov8n.pt epochs=50
   ```

3. **Экспорт в TFLite:**
   ```python
   # Конвертация модели
   import tensorflow as tf
   converter = tf.lite.TFLiteConverter.from_saved_model(saved_model_dir)
   tflite_model = converter.convert()
   
   with open('model.tflite', 'wb') as f:
       f.write(tflite_model)
   ```

## Использование

1. **Запустите приложение** на Android устройстве
2. **Разрешите доступ к камере** при первом запуске
3. **Наведите камеру** на автомобильный номер
4. **Нажмите кнопку Capture** для анализа

## Возможные проблемы

### Модель не загружается
- Проверьте, что файл `model.tflite` находится в `assets/`
- Убедитесь, что размерность входа соответствует (640x640x3)

### Низкая производительность
- Используйте GPU delegate для TFLite
- Уменьшите разрешение входа модели

### Камера не запускается
- Проверьте разрешение CAMERA в AndroidManifest.xml
- Убедитесь, что устройство имеет камеру

## Производительность

Оптимизации для разных устройств:

```kotlin
// GPU acceleration
interpreter.useFloat16 = true

// NNAPI for compatible devices
val options = Interpreter.Options().apply {
    setUseNNAPI(true)
}
```

## Лицензия

MIT License - свободное использование и модификация.

## Вклад

Pull requests приветствуются! Для major changes откройте issue сначала.