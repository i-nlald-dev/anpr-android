# TFLite Model Training Guide for ANPR

## Как дообучить модель для распознавания номеров

### 1. Сбор датасета

#### Вариант A: Открытые датасеты
- **CCPD (Chinese City Parking Dataset)** — китайские номера (~30k images)
  https://github.com/dicidrl/CCPD
- **OpenALPR Dataset** — европейские номера
- **Kaggle License Plate Dataset** — https://www.kaggle.com/datasets/

#### Вариант B: Свой датасет
1. Сфотографируйте номера разных регионов
2. Разметьте bounding boxes (инструменты: LabelImg, CVAT, Roboflow)
3. Экспортируйте в формат YOLO или COCO

### 2. Обучение YOLOv8 (рекомендуется)

```bash
# Установить ultralytics
pip install ultralytics

# Обучить модель
yolo train model=yolov8n.pt data=plates.yaml epochs=100 imgsz=640

# Экспорт в TFLite
from ultralytics import YOLO
model = YOLO('best.pt')
model.export(format='tflite', imgsz=640)
```

### 3. Подготовка датасета для YOLO

Создайте `plates.yaml`:
```yaml
path: ./dataset
train: images/train
val: images/val

nc: 1  # number of classes
names: ['plate']
```

Структура датасета:
```
dataset/
├── images/
│   ├── train/
│   └── val/
├── labels/
│   ├── train/
│   └── val/
```

Формат labels (YOLO):
```
<class_id> <x_center> <y_center> <width> <height>
# Все координаты нормализованы [0, 1]
```

### 4. Дообучение на своих данных

```python
from ultralytics import YOLO

# Загрузить предобученную модель
model = YOLO('yolov8n.pt')

# Дообучить на своих данных
model.train(
    data='plates.yaml',
    epochs=100,
    imgsz=640,
    batch=16,
    name='anpr_model'
)

# Экспорт в TFLite
model.export(format='tflite')
```

### 5. Интеграция в Android

1. Скопируйте `best_edgetpu.tflite` или `best.tflite` в `app/src/main/assets/model.tflite`
2. Раскомментируйте инициализацию в `LicensePlateDetector.kt`:
```kotlin
init {
    val model = FileUtil.loadMappedFile(context, "model.tflite")
    interpreter = Interpreter(model)
}
```

### 6. OCR для текста номера

Для чтения текста используйте:
- **Google ML Kit Text Recognition** (бесплатно, on-device)
- **Tesseract OCR** (открытый)
- **Custom CRNN модель** (для конкретного региона)

#### ML Kit Text Recognition:
```kotlin
dependencies {
    implementation 'com.google.mlkit:text-recognition:16.0.0'
}
```

```kotlin
val recognizer = TextRecognition.getClient(
    TextRecognizerOptions.Builder()
        .setTextRecognitionLanguage("ru") // для русских номеров
        .build()
)

val image = InputImage.fromBitmap(bitmap, 0)
recognizer.process(image)
    .addOnSuccessListener { result ->
        val text = result.text
        // Обработать текст номера
    }
```

### 7. Определение региона

Файл `RegionDecoder.kt` уже содержит карту регионов для России. 
Для других стран добавьте свою карту в `regionMap`.

### 8. Ресурсы для обучения

- **Google Colab** — бесплатный GPU для обучения
- **Kaggle Notebooks** — 30 GPU часов/неделю бесплатно
- **Roboflow** —标注 и аугментация данных
- **Papers with Code** — SOTA модели для ANPR

### 9. Метрики оценки

- **mAP@0.5** — основная метрика для object detection
- **Precision/Recall** — для OCR
- **Character Error Rate (CER)** — для текста

### 10. Deploy

1. Экспортируйте в TFLite
2. Квантизируйте для ускорения (optional):
```python
converter = tf.lite.TFLiteConverter.from_saved_model('saved_model')
converter.optimizations = [tf.lite.Optimize.DEFAULT]
tflite_model = converter.convert()
```
3. Добавьте в Android assets
4. Протестируйте на устройстве
