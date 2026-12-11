/**
 * @file DateFilePathLayout.java
 * @module pocket-files-core
 * @description Configures the calendar-based organization of stored content.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.config.path;

import java.util.Objects;

import com.chyvacheck.pocketfiles.config.DirectoryDepth;

/**
 * Configures a date-based directory layout for physical files.
 *
 * <p>
 * The layout distributes files using date and time components. The configured
 * {@link DirectoryDepth} determines the deepest component included in the
 * generated storage-relative path.
 *
 * <p>
 * Examples:
 * <ul>
 * <li>{@link DirectoryDepth#YEAR}: {@code 2000/physical-file-uuid.pdf}</li>
 * <li>{@link DirectoryDepth#MONTH}: {@code 2000/01/physical-file-uuid.pdf}</li>
 * <li>{@link DirectoryDepth#DAY}:
 * {@code 2000/01/02/physical-file-uuid.pdf}</li>
 * <li>{@link DirectoryDepth#HOUR}: *
 * {@code 2000/01/02/03/physical-file-uuid.pdf}</li>
 * </ul>
 *
 * <p>
 * This class contains only the layout configuration. The corresponding path
 * strategy is responsible for generating the actual relative path.
 *
 * @param directoryDepth the deepest date component included in generated paths
 */
public record DateFilePathLayout(
		DirectoryDepth directoryDepth) implements FilePathLayout {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a date-based file path layout.
	 *
	 * @throws NullPointerException if {@code directoryDepth} is {@code null}
	 */
	public DateFilePathLayout {
		Objects.requireNonNull(
				directoryDepth,
				"directoryDepth must not be null");
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a date-based file path layout with the specified directory depth.
	 *
	 * @param directoryDepth the deepest date component included in generated paths
	 * @return a new layout instance
	 * @throws NullPointerException if {@code directoryDepth} is {@code null}
	 */
	public static DateFilePathLayout at(DirectoryDepth directoryDepth) {
		return new DateFilePathLayout(directoryDepth);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the type of this layout.
	 *
	 * @return {@link FilePathLayoutType#DATE}
	 */
	@Override
	public FilePathLayoutType getType() {
		return FilePathLayoutType.DATE;
	}
}
