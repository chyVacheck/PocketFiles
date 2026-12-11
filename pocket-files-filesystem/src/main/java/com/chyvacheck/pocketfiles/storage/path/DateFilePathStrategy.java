/**
 * @file DateFilePathStrategy.java
 * @module pocket-files-filesystem
 * @description Distributes physical files into date-based directories.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage.path;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import com.chyvacheck.pocketfiles.storage.StoredFileNameGenerator;

/**
 * Generates date-based storage-relative paths for physical files.
 *
 * <p>
 * The directory structure is determined by the configured
 * {@link DateFilePathLayout}. The deepest included date component depends on
 * its {@link DirectoryDepth}.
 *
 * <p>
 * Examples:
 * <ul>
 * <li>{@link DirectoryDepth#YEAR}: {@code 2026/uuid.pdf}</li>
 * <li>{@link DirectoryDepth#MONTH}: {@code 2026/08/uuid.pdf}</li>
 * <li>{@link DirectoryDepth#DAY}: {@code 2026/08/04/uuid.pdf}</li>
 * <li>{@link DirectoryDepth#HOUR}: {@code 2026/08/04/12/uuid.pdf}</li>
 * </ul>
 */
public final class DateFilePathStrategy implements FilePathStrategy {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * Formatter for a four-digit year.
	 */
	private static final DateTimeFormatter YEAR = DateTimeFormatter.ofPattern("yyyy");

	/**
	 * Formatter for a two-digit month.
	 */
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM");

	/**
	 * Formatter for a two-digit day of the month.
	 */
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd");

	/**
	 * Formatter for a two-digit hour in 24-hour format.
	 */
	private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH");

	/**
	 * ? === === === Fields === === ===
	 */

	/**
	 * Date-based layout configuration.
	 */
	private final DateFilePathLayout layout;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a date-based file path strategy.
	 *
	 * @param layout date-based layout configuration
	 * @throws NullPointerException if {@code layout} is {@code null}
	 */
	private DateFilePathStrategy(
			DateFilePathLayout layout) {

		this.layout = Objects.requireNonNull(
				layout,
				"layout must not be null");
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a date-based file path strategy using the supplied layout.
	 *
	 * @param layout date-based layout configuration
	 * @return a new date-based file path strategy
	 * @throws NullPointerException if {@code layout} is {@code null}
	 */
	public static DateFilePathStrategy at(
			DateFilePathLayout layout) {

		return new DateFilePathStrategy(layout);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Generates a storage-relative path for a physical file.
	 *
	 * @param physicalFileUuid UUID used as the stored file name
	 * @param extension        file extension with or without a leading dot, or
	 *                         {@code null} when the file has no extension
	 * @param dateTime         date and time used to generate directory names
	 * @return generated storage-relative path
	 * @throws NullPointerException if {@code physicalFileUuid} or
	 *                              {@code dateTime} is {@code null}
	 */
	public String generateRelativePath(
			UUID physicalFileUuid,
			String extension,
			LocalDateTime dateTime) {

		Objects.requireNonNull(
				physicalFileUuid,
				"physicalFileUuid must not be null");

		Objects.requireNonNull(
				dateTime,
				"dateTime must not be null");

		String fileName = StoredFileNameGenerator.generate(
				physicalFileUuid,
				extension);

		String directoryPath = generateDirectoryPath(dateTime);

		return directoryPath + "/" + fileName;
	}

	/**
	 * Generates the date-based directory portion of a relative path.
	 *
	 * @param dateTime date and time used to generate directory names
	 * @return generated directory path
	 */
	private String generateDirectoryPath(
			LocalDateTime dateTime) {

		return switch (this.layout.directoryDepth()) {
			case YEAR -> YEAR.format(dateTime);

			case MONTH -> String.join(
					"/",
					YEAR.format(dateTime),
					MONTH.format(dateTime));

			case DAY -> String.join(
					"/",
					YEAR.format(dateTime),
					MONTH.format(dateTime),
					DAY.format(dateTime));

			case HOUR -> String.join(
					"/",
					YEAR.format(dateTime),
					MONTH.format(dateTime),
					DAY.format(dateTime),
					HOUR.format(dateTime));
		};
	}
}
