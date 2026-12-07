# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Язык

Язык проекта — русский: документация, комментарии, сообщения коммитов. Названия технологий, библиотек и команд
остаются латиницей (CameraX, YOLOv5, Gradle).

## Что это

PriceRecalc — Android-приложение: камера наводится на ценники в магазине, приложение находит их в кадре и
поверх каждого показывает цену в пересчёте на единицу измерения (`price / weight`, например «р/кг»). Две
независимые части:

- `app/` — Android-приложение, форк семпла Google CameraX + ML Kit (сканер QR-кодов). От семпла остались
  Apache-заголовки, пакет `camerax_mlkit`, `app_name` «Camerax-MLKit» и неиспользуемый
  ML Kit barcode scanner в `MainActivity`.
- `ml/` — обучение детектора ценников: вендоренный Ultralytics YOLOv5 (`ml/yolo_project/`) и размеченный
  датасет (`ml/datasets/pricecards/`).

Части пока не связаны: обученная модель в приложение не экспортирована и не встроена.

## Android-приложение

Тулчейн старый: AGP 7.3.1, Gradle wrapper 7.4, Kotlin 1.7.20, compileSdk 33, minSdk 21, таргет Java 8. Gradle 7.4
не запускается на современных JDK — нужен JDK 11 или 17 (`sdk use java 17.0.20-tem`), а не 25 по умолчанию в
контейнере. Android SDK должен быть доступен через `local.properties` / `ANDROID_HOME`.

```sh
./gradlew assembleDebug                      # сборка APK
./gradlew test                               # unit-тесты на JVM (пока только шаблонный ExampleUnitTest)
./gradlew test --tests '*ExampleUnitTest*'   # один тест
./gradlew connectedAndroidTest               # инструментальные тесты на устройстве по adb
```

Конвейер (всё в `app/src/main/java/com/example/camerax_mlkit/`):

1. `MainActivity.startCamera()` привязывает `LifecycleCameraController` к `PreviewView` и ставит анализатор
   `PriceCardsImageAnalyzer` с `COORDINATE_SYSTEM_VIEW_REFERENCED`.
2. `PriceCardsImageAnalyzer` (Java, по образцу `MlKitAnalyzer` из CameraX) получает кадры, считает
   преобразование sensor→view из `updateTransform()` и троттлит распознавание: новый запрос стартует, только
   если предыдущий ответил или прошло больше 1 с, иначе повторно отдаётся закешированный `lastResult`.
   Распознавание идёт в собственном пуле из 5 потоков, результат доставляется потребителю на main executor.
   `loadPriceCards()` сейчас **заглушка**: спит 5 с и возвращает один захардкоженный ценник в случайной позиции.
   Посчитанная `Matrix` к рамкам результатов пока не применяется, а `ImageProxy` закрывается до того, как фоновая
   задача читает его размеры.
3. Потребитель в `MainActivity` очищает `previewView.overlay` и для каждого `Result` создаёт `PriceCardViewModel`
   (рамка, текст с ценой за единицу, обработчик касаний) и `PriceCardDrawable` (жёлтая рамка + подпись).

`PriceCardsImageAnalyzer.Result` (рамка, описание, единица измерения, цена, вес) — контракт между распознаванием и
UI: настоящий детектор/OCR подключается в `loadPriceCards()` и должен возвращать именно его.

## ML (`ml/`)

- `ml/yolo_project/` — upstream YOLOv5 (коммит `4c904ac`), урезанный до детекции: оставлены только `train.py`,
  `val.py`, `detect.py`, `export.py` и то, что они импортируют. Классификация, сегментация, hub-конфиги, чужие
  датасеты и деплойные обвязки удалены — не возвращайте их без нужды. Проектные файлы: `data/pricecards.yaml`
  (один класс `0: pricecard`, корень датасета `../datasets/pricecards`, валидационная выборка в `images/validate`)
  и ограничения версий в `requirements.txt` (их причины — в комментариях там же).
- Разметка в формате YOLO (`class cx cy w h`, нормированные) лежит в `ml/datasets/pricecards/labels/{train,validate}/`
  с теми же именами файлов, что и картинки в `images/`.
- `ml/weights/pricecards.pt` — текущие веса: yolov5s, 600 эпох, batch 2, imgsz 640, гиперпараметры
  `hyp.scratch-low.yaml`; на `validate` (5 картинок, 75 ценников) P 0.85, R 0.72, mAP@0.5 0.76.
- Чекпойнт YOLOv5 — pickle, и в `opt` попадают объекты `pathlib`: веса, обученные на Windows, не грузятся на
  Linux/macOS (`cannot instantiate 'WindowsPath'`) и наоборот. Перед коммитом новых весов замените пути в
  `ckpt['opt']` строками и пересохраните.
- `runs/`, кеши разметки `*.cache` и экспортированные модели в `ml/weights/` игнорируются git; в репозиторий
  попадают только итоговые веса, переложенные в `ml/weights/`.

Запуск из `ml/yolo_project/` (проверено на Python 3.12):

```sh
uv run -p 3.12 --with-requirements requirements.txt train.py --data data/pricecards.yaml --weights yolov5s.pt --img 640 --batch-size 2 --epochs 600
uv run -p 3.12 --with-requirements requirements.txt val.py --data data/pricecards.yaml --weights ../weights/pricecards.pt
uv run -p 3.12 --with-requirements requirements.txt detect.py --weights ../weights/pricecards.pt --source ../datasets/pricecards/images/validate
uv run -p 3.12 --with-requirements requirements.txt export.py --weights ../weights/pricecards.pt --data data/pricecards.yaml --include tflite
```

На Linux `uv` по умолчанию тянет CUDA-сборку torch; для CPU добавьте
`--index-strategy unsafe-best-match --extra-index-url https://download.pytorch.org/whl/cpu`. Экспорт в TFLite
дополнительно требует `--with tensorflow` и не проверялся.
