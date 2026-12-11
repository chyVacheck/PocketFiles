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
    Бібліотека для керування файлами в Java-застосунках.
</p>

<p align="center">
    <a href="README.md">English</a> · <a href="README.ru.md">Русский</a> · Українська
</p>

---

PocketFiles — бібліотека для зберігання файлів у Java-застосунках. Застосунок зберігає UUID **використання файлу**, а не шлях на диску. Один фізичний файл може одночасно бути вкладенням рахунку й вкладенням листа без другої копії байтів.

## Підключення

Потрібна Java 21 або новіша. Для версії `0.1.1` із Maven Central достатньо `com.chyvacheck:pocket-files-core:0.1.1`: SQLite уже входить до залежностей.

Далі описано версію **`0.2.0-SNAPSHOT` із вихідного коду**. У ній SQLite винесено з ядра в окремий адаптер. [Опублікуйте модулі в Maven Local](#збірка-й-плани) і підключіть адаптер, який автоматично додасть Core як залежність:

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("com.chyvacheck:pocket-files-sqlite:0.2.0-SNAPSHOT")
}
```

У Maven використовуйте ті самі координати. SQLite й далі використовує попередню схему `metadata.db`; переносити наявні файли не потрібно.

## Модулі в 0.2.0-SNAPSHOT

| Модуль | Призначення |
| --- | --- |
| `pocket-files-core` | Життєвий цикл файлів та їх використань, дедуплікація SHA-256 і контракти адаптерів. |
| `pocket-files-filesystem` | Зберігає байти файлів на локальному диску. |
| `pocket-files-sqlite` | Зберігає метадані в SQLite й автоматично підключає файловий адаптер. |
| `pocket-files-mongo` | Зберігає метадані в MongoDB; для байтів на диску потрібен файловий адаптер. |
| `pocket-files-benchmark` | Окремий інструмент вимірювання швидкодії, не залежність застосунку. |

## Швидкий старт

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

- Під час запису до тимчасового файлу бібліотека за один прохід обчислює розмір і SHA-256. Якщо обидва значення збігаються, вона повторно використовує байти й створює новий запис про використання. Вхідний потік відкриває й закриває код застосунку.
- Граничний розмір включний і діє для кожного файлу, навіть дубліката. У разі перевищення бібліотека видаляє тимчасовий файл, не записує метадані й кидає `FileSizeLimitExceededException` (`IOException`). Типове значення — `Long.MAX_VALUE`; це не квота диска й не ліміт HTTP-запиту.
- Нові файли розподіляються за першими символами SHA-256 (наприклад, `files/18/5/<uuid>.pdf`). Зміна схеми не переміщує збережені файли.
- `delete` позначає використання як видалене, `restore` відновлює його. `purge` безповоротно видаляє байти, лише якщо немає активних використань. У SQLite спочатку записується стан `PURGING`: він блокує відновлення й повторне використання тих самих байтів. Після збою повторіть `purge` з тим самим UUID.
- Помилки метаданих повертаються як перевірюваний виняток `MetadataException`, а файлові помилки — як `IOException`. Під час переходу на 0.2 замініть `catch (SQLException)` навколо викликів PocketFiles; початковий виняток SQLite зберігається як причина помилки.

### Перерване збереження

Перед публікацією нового файлу PocketFiles записує намір у `.save-recovery`. Під час запуску із SQLite бібліотека перевіряє метадані: підтверджені байти зберігаються, а непідтверджений файл видаляється тільки після достовірної перевірки. Активні завантаження не зачіпаються. Новий виклик `save` створює новий запис про використання; це не ключ ідемпотентності.

## Файловий адаптер (у розробці)

Локальне сховище винесено в `pocket-files-filesystem`. SQLite підключає модуль автоматично: `PocketFiles.create(config)` працює без зміни налаштувань або перенесення файлів. Для MongoDB чи власного адаптера метаданих додайте `pocket-files-filesystem` явно. Обидва адаптери можна підключити через `PocketFiles.createWithAdapters(store, new FileSystemStorage(config))`. `open().absolutePath()` і далі повертає локальний шлях; S3 поки немає.

## MongoDB для метаданих

Модуль `pocket-files-mongo` є у вихідному коді, але ще не опублікований. Потрібна MongoDB 6.0+ у режимі replica set. Додайте `pocket-files-mongo` і `pocket-files-filesystem` тієї самої версії. Клієнтом MongoDB керує застосунок.

```java
import com.chyvacheck.pocketfiles.mongo.MongoMetadataStore;

var files = PocketFiles.createWithStore(config,
        new MongoMetadataStore(mongoClient, "pocketfiles"));
```

Файли залишаються на диску; для кожної папки потрібна окрема база. Дані SQLite автоматично не переносяться. [Приклад і тести](README.md#mongodb-metadata-development).

## Збірка й плани

`./gradlew clean build` збирає проєкт і запускає тести. Окрема перевірка файлу 3 ГіБ: `./gradlew :pocket-files-sqlite:largeFileSmokeTest` (купа JVM 128 МіБ, близько 6 ГіБ вільного місця).

Публікація до Maven Local:

```bash
./gradlew publishToMavenLocal -x signMavenPublication
```

Локальне сховище, SQLite і MongoDB для метаданих уже є у версії з вихідного коду. У планах: S3 для вмісту, PostgreSQL для метаданих і [окремий адаптер MongoDB для вмісту](docs/adr/ADR-005-mongodb-content-storage.md). Детальніше: [налаштування й життєвий цикл](README.md#file-lifecycle) · [історія змін](CHANGELOG.md) · [ліцензія MIT](LICENSE).
