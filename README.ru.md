# PocketFiles

[English](README.md) · Русский · [Українська](README.uk.md)

PocketFiles — библиотека для хранения файлов в Java-приложениях. Приложение хранит UUID **использования файла**, а не путь на диске. Один физический файл может быть одновременно вложением счёта и вложением письма без второй копии байтов.

## Подключение

Требуется Java 21 или новее. Для версии `0.1.1` из Maven Central достаточно `com.chyvacheck:pocket-files-core:0.1.1`: SQLite уже включён в зависимости.

Дальше описана версия **`0.2.0-SNAPSHOT` из исходников**. В ней SQLite вынесен из ядра в отдельный адаптер. [Опубликуйте оба модуля в Maven Local](README.md#building-from-source) и подключите адаптер, который транзитивно подтянет Core:

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("com.chyvacheck:pocket-files-sqlite:0.2.0-SNAPSHOT")
}
```

В Maven используйте те же координаты. SQLite продолжает использовать прежнюю схему `metadata.db`; переносить существующие файлы не нужно.

## Быстрый старт

```java
import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.service.SaveFileCommand;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

var config = PocketFilesConfig.builder()
        .baseDirectory(Path.of("./pocket-files"))
        .maxFileSizeBytes(3L * 1024 * 1024 * 1024)
        .build();
var pocketFiles = PocketFiles.create(config);

UUID usageId;
try (var input = Files.newInputStream(Path.of("./invoice.pdf"))) {
    usageId = pocketFiles.save(SaveFileCommand.at(input, "invoice.pdf"))
            .fileUsageMetadata().uuid();
}

try (var input = Files.newInputStream(pocketFiles.open(usageId).absolutePath())) {
    Files.copy(input, Path.of("./downloaded-invoice.pdf"));
}
```

- При записи во временный файл библиотека за один проход считает размер и SHA-256. При совпадении обоих значений она переиспользует байты и создаёт новое использование. Входной поток открывает и закрывает вызывающий код.
- Лимит включительный и действует на каждый файл, даже дубликат. При превышении библиотека удаляет временный файл без записи метаданных и выбрасывает `FileSizeLimitExceededException` (`IOException`). По умолчанию лимит равен `Long.MAX_VALUE`; это не квота диска и не лимит HTTP-запроса.
- Новые файлы распределяются по первым символам SHA-256 (например, `files/18/5/<uuid>.pdf`). Смена схемы не двигает уже сохранённые файлы.
- `delete` помечает использование удалённым, `restore` возвращает его. `purge` удаляет байты безвозвратно, только когда активных использований нет. В SQLite сначала записывается состояние `PURGING`: оно блокирует восстановление и повторное использование тех же байтов. После сбоя повторите `purge` с тем же UUID.
- Ошибки метаданных возвращаются как проверяемый `MetadataException`, а файловые ошибки — как `IOException`. При переходе на 0.2 замените `catch (SQLException)` вокруг вызовов PocketFiles; исходное исключение SQLite остаётся в причине ошибки.

### Прерванное сохранение

Перед публикацией нового файла PocketFiles записывает намерение в `.save-recovery`. При запуске с SQLite библиотека проверяет метаданные: подтверждённые байты сохраняются, неподтверждённый файл удаляется только после достоверной проверки. Загрузка, которая ещё выполняется, не затрагивается. Новый вызов `save` создаёт новое использование; это не ключ идемпотентности.

## Файловый адаптер (в разработке)

Локальное хранение вынесено в `pocket-files-filesystem`. SQLite подключает модуль сам: `PocketFiles.create(config)` работает без изменения настроек и переноса файлов. Для MongoDB или собственного адаптера метаданных добавьте `pocket-files-filesystem` явно. Можно подключить оба адаптера через `PocketFiles.createWithAdapters(store, new FileSystemStorage(config))`. `open().absolutePath()` по-прежнему возвращает локальный путь; S3 пока нет.

## MongoDB для метаданных

Модуль `pocket-files-mongo` есть в исходниках, но ещё не опубликован. Нужен MongoDB 6.0+ в режиме replica set. Подключение: `PocketFiles.createWithStore(config, new MongoMetadataStore(client, "pocketfiles"))`. Клиент закрывает приложение. Файлы остаются на диске; для каждой папки нужна отдельная база. SQLite автоматически не переносится. [Пример и тесты](README.md#mongodb-metadata-development).

## Сборка и планы

`./gradlew clean build` собирает проект и запускает тесты. Отдельная проверка файла 3 ГиБ: `./gradlew :pocket-files-sqlite:largeFileSmokeTest` (куча JVM 128 МиБ, около 6 ГиБ свободного места).

Сейчас доступны локальное хранение байтов и SQLite для метаданных. Отдельный модуль локального хранения, S3 и PostgreSQL пока в планах. Подробнее: [настройка и жизненный цикл](README.md#file-lifecycle) · [история изменений](CHANGELOG.md) · [лицензия MIT](LICENSE).
