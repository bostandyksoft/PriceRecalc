# PriceRecalc

Android-приложение для покупателя: наводишь камеру на ценники на полке, а приложение находит их в кадре и прямо
поверх изображения показывает цену в пересчёте на единицу измерения (например, «р/кг»). Так проще сравнивать
товары в разных фасовках.

Состояние: каркас приложения с камерой и отрисовкой подсказок готов, распознавание ценников пока заглушка.
Детектор ценников (YOLOv5) обучается отдельно и в приложение ещё не встроен.

## Структура

| Каталог | Что внутри |
|---|---|
| `app/` | Android-приложение (Kotlin/Java, CameraX) |
| `ml/yolo_project/` | YOLOv5, урезанный до детекции, и конфигурация обучения детектора ценников |
| `ml/datasets/pricecards/` | размеченный датасет ценников (формат YOLO) |
| `ml/weights/pricecards.pt` | текущие обученные веса детектора |

## Сборка и запуск приложения

Нужны Android SDK и JDK 11 или 17: Gradle 7.4 на более новых JDK не запускается.

```sh
./gradlew assembleDebug          # сборка APK
./gradlew installDebug           # установка на подключённое по adb устройство
./gradlew test                   # unit-тесты на JVM
./gradlew connectedAndroidTest   # инструментальные тесты на устройстве
```

Проект также открывается в Android Studio.

## Обучение детектора

Из каталога `ml/yolo_project/`, Python 3.12:

```sh
uv run -p 3.12 --with-requirements requirements.txt train.py --data data/pricecards.yaml --weights yolov5s.pt --img 640 --batch-size 2 --epochs 600
uv run -p 3.12 --with-requirements requirements.txt detect.py --weights ../weights/pricecards.pt --source ../datasets/pricecards/images/validate
```

Подробнее об архитектуре приложения и устройстве ML-части — в [CLAUDE.md](CLAUDE.md).
