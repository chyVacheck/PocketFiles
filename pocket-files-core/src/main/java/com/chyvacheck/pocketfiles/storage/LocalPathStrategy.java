package com.chyvacheck.pocketfiles.storage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/**
 * Generates storage-relative paths for physical files.
 *
 * <p>
 * The generated path consists of a date-based directory structure followed by
 * a file name produced from the physical file UUID and optional extension.
 * The directory structure depends on the configured {@link DirectoryDepth}.
 *
 * <p>
 * Examples:
 * <ul>
 * <li>{@link DirectoryDepth#YEAR}: {@code 2026/uuid.pdf}</li>
 * <li>{@link DirectoryDepth#MONTH}: {@code 2026/07/uuid.pdf}</li>
 * <li>{@link DirectoryDepth#DAY}: {@code 2026/07/24/uuid.pdf}</li>
 * <li>{@link DirectoryDepth#HOUR}: {@code 2026/07/24/13/uuid.pdf}</li>
 * </ul>
 */
public final class LocalPathStrategy {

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

	private final PocketFilesConfig config;

	/**
	 * Creates a local path strategy using the supplied PocketFiles
	 * configuration.
	 *
	 * @param config the configuration that defines the directory depth
	 * @throws NullPointerException if {@code config} is {@code null}
	 */
	public LocalPathStrategy(PocketFilesConfig config) {
		this.config = Objects.requireNonNull(
				config,
				"config must not be null");
	}

	/**
	 * Generates a storage-relative path for a physical file.
	 *
	 * <p>
	 * The resulting path uses forward slashes and contains a date-based
	 * directory followed by a stored file name generated from the UUID and
	 * optional extension.
	 *
	 * @param physicalFileUuid the UUID used as the stored file name
	 * @param extension        the file extension with or without a leading dot, or
	 *                         {@code null} when the file has no extension
	 * @param dateTime         the date and time used to generate the directory path
	 * @return the generated storage-relative file path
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

		String directoryPath = generateDirectoryPath(
				dateTime,
				this.config.getDirectoryDepth());

		return directoryPath + "/" + fileName;
	}

	/**
	 * Generates the date-based directory portion of a relative file path.
	 *
	 * @param dateTime       the date and time used to build the path
	 * @param directoryDepth the smallest date component included in the path
	 * @return the generated date-based directory path
	 */
	private String generateDirectoryPath(
			LocalDateTime dateTime,
			DirectoryDepth directoryDepth) {

		return switch (directoryDepth) {
			case YEAR -> String.join(
					"/",
					YEAR.format(dateTime));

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
