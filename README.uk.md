# PocketFiles

[English](README.md) · [Русский](README.ru.md) · Українська

PocketFiles — бібліотека для зберігання файлів у Java-застосунках. Застосунок зберігає UUID **використання файлу**, а не шлях на диску. Один фізичний файл може одночасно бути вкладенням рахунку й вкладенням листа без другої копії байтів.

## Підключення

Потрібна Java 21 або новіша. Для версії `0.1.1` із Maven Central достатньо `com.chyvacheck:pocket-files-core:0.1.1`: SQLite уже входить до залежностей.

Далі описано версію **`0.2.0-SNAPSHOT` із вихідного коду**. У ній SQLite винесено з ядра в окремий адаптер. [Опублікуйте обидва модулі в Maven Local](README.md#building-from-source) і підключіть адаптер, який автоматично додасть Core як залежність:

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

Модуль `pocket-files-mongo` є у вихідному коді, але ще не опублікований. Потрібна MongoDB 6.0+ у режимі replica set. Підключення: `PocketFiles.createWithStore(config, new MongoMetadataStore(client, "pocketfiles"))`. Клієнт закриває застосунок. Файли залишаються на диску; для кожної папки потрібна окрема база. Дані SQLite автоматично не переносяться. [Приклад і тести](README.md#mongodb-metadata-development).

## Збірка й плани

`./gradlew clean build` збирає проєкт і запускає тести. Окрема перевірка файлу 3 ГіБ: `./gradlew :pocket-files-sqlite:largeFileSmokeTest` (купа JVM 128 МіБ, близько 6 ГіБ вільного місця).

Наразі доступні локальне зберігання байтів і SQLite для метаданих. Окремий модуль локального сховища, S3 та PostgreSQL поки у планах. Детальніше: [налаштування й життєвий цикл](README.md#file-lifecycle) · [історія змін](CHANGELOG.md) · [ліцензія MIT](LICENSE).
