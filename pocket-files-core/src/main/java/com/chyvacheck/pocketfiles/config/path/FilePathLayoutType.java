/**
 * @file FilePathLayoutType.java
 * @module pocket-files-core
 * @description Identifies the available physical file layouts.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.config.path;

import com.chyvacheck.pocketfiles.persistence.support.CodedEnum;
import com.chyvacheck.pocketfiles.persistence.support.CodedEnums;

/**
 * Defines the strategy used to distribute physical files across directories.
 *
 * <p>
 * The selected layout type applies to the entire PocketFiles storage.
 * It determines how relative paths are generated for newly stored physical
 * files.
 *
 * <p>
 * The layout type must be persisted in the storage configuration to prevent
 * different application configurations from writing files using incompatible
 * directory structures.
 *
 * <p>
 * Enum codes are part of the persisted storage format and must remain stable
 * between PocketFiles versions. Existing codes must never be reordered or
 * reused.
 */
public enum FilePathLayoutType implements CodedEnum {

	/**
	 * Organizes physical files using date and time components.
	 *
	 * <p>
	 * Example:
	 * {@code files/2000/01/02/physical-file-uuid.pdf}
	 */
	DATE(1),

	/**
	 * Organizes physical files using configurable segments of their SHA-256
	 * hash.
	 *
	 * <p>
	 * Example for segments {@code [2, 2]}:
	 * {@code files/ab/4f/physical-file-uuid.pdf}
	 */
	SHA256(2);

	/**
	 * ? === === === Fields === === ===
	 */

	/**
	 * Stable value used when persisting the layout type.
	 */
	private final int code;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a file path layout type.
	 *
	 * @param code stable persisted code
	 */
	FilePathLayoutType(int code) {
		this.code = code;
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the stable code used to persist this layout type.
	 *
	 * @return persisted layout type code
	 */
	@Override
	public int getCode() {
		return this.code;
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Resolves a layout type by its persisted code.
	 *
	 * @param code persisted layout type code
	 * @return matching layout type
	 * @throws IllegalArgumentException if the code is unknown
	 */
	public static FilePathLayoutType fromCode(int code) {
		return CodedEnums.fromCode(
				values(),
				code,
				"Unknown file path layout type code");
	}
}
