<p align="center">
    <picture>
        <source media="(prefers-color-scheme: dark)" srcset="docs/assets/banner-dark.webp">
        <img src="docs/assets/banner-light.png" alt="PocketFiles: File management, built for Java.">
    </picture>
</p>

<p align="center">
    <a href="https://github.com/chyVacheck/PocketFiles/actions/workflows/build.yml">
        <img
            src="https://github.com/chyVacheck/PocketFiles/actions/workflows/build.yml/badge.svg"
            alt="Build"
        >
    </a>
    <a href="https://central.sonatype.com/artifact/com.chyvacheck/pocket-files-core">
        <img
            src="https://img.shields.io/maven-central/v/com.chyvacheck/pocket-files-core"
            alt="Maven Central"
        >
    </a>
    <a href="LICENSE">
        <img
            src="https://img.shields.io/github/license/chyVacheck/PocketFiles"
            alt="License"
        >
    </a>
</p>

<p align="center">
    Библиотека для управления файлами в Java-приложениях.
</p>

<p align="center">
    <a href="README.md">English</a> · Русский · <a href="README.uk.md">Українська</a>
</p>

---

PocketFiles — библиотека для хранения файлов в Java-приложениях. Приложение хранит UUID **использования файла**, а не путь на диске. Один физический файл может быть одновременно вложением счёта и вложением письма без второй копии байтов.

## Подключение

Требуется Java 21 или новее. Для версии `0.1.1` из Maven Central достаточно `com.chyvacheck:pocket-files-core:0.1.1`: SQLite уже включён в зависимости.

Дальше описана версия **`0.2.0-SNAPSHOT` из исходников**. В ней SQLite вынесен из ядра в отдельный адаптер. [Опубликуйте модули в Maven Local](#сборка-и-планы) и подключите адаптер, который транзитивно подтянет Core:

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

## Модули в 0.2.0-SNAPSHOT

| Модуль | Назначение |
| --- | --- |
| `pocket-files-core` | Жизненный цикл файлов и их использований, дедупликация SHA-256 и контракты адаптеров. |
| `pocket-files-filesystem` | Хранит байты файлов на локальном диске. |
| `pocket-files-sqlite` | Хранит метаданные в SQLite и автоматически подключает файловый адаптер. |
| `pocket-files-mongo` | Хранит метаданные в MongoDB; для байтов на диске нужен файловый адаптер. |
| `pocket-files-benchmark` | Отдельный инструмент измерения производительности, не зависимость приложения. |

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

Модуль `pocket-files-mongo` есть в исходниках, но ещё не опубликован. Нужен MongoDB 6.0+ в режиме replica set. Добавьте `pocket-files-mongo` и `pocket-files-filesystem` той же версии. Клиентом MongoDB управляет приложение.

```java
import com.chyvacheck.pocketfiles.mongo.MongoMetadataStore;

var files = PocketFiles.createWithStore(config,
        new MongoMetadataStore(mongoClient, "pocketfiles"));
```

Файлы остаются на диске; для каждой папки нужна отдельная база. SQLite автоматически не переносится. [Пример и тесты](README.md#mongodb-metadata-development).

## Сборка и планы

`./gradlew clean build` собирает проект и запускает тесты. Отдельная проверка файла 3 ГиБ: `./gradlew :pocket-files-sqlite:largeFileSmokeTest` (куча JVM 128 МиБ, около 6 ГиБ свободного места).

Публикация в Maven Local:

```bash
./gradlew publishToMavenLocal -x signMavenPublication
```

Локальное хранилище, SQLite и MongoDB для метаданных уже есть в версии из исходников. В планах: S3 для содержимого, PostgreSQL для метаданных и [отдельный адаптер MongoDB для содержимого](docs/adr/ADR-005-mongodb-content-storage.md). Подробнее: [настройка и жизненный цикл](README.md#file-lifecycle) · [история изменений](CHANGELOG.md) · [лицензия MIT](LICENSE).
