/**
 * @file FileUsageStatus.java
 * @module pocket-files-core
 * @description Defines the persisted states of a logical file reference.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.status;

import com.chyvacheck.pocketfiles.persistence.support.CodedEnum;
import com.chyvacheck.pocketfiles.persistence.support.CodedEnums;

/**
 * Represents the lifecycle status of a logical file usage.
 *
 * <p>
 * Each status has a stable numeric code that is persisted in the
 * {@code file_usages} metadata table. The numeric code must remain unchanged
 * after a version has been released.
 */
public enum FileUsageStatus implements CodedEnum {

	/**
	 * The file usage is active and available.
	 */
	ACTIVE(1),

	/**
	 * The file usage has been logically deleted.
	 */
	DELETED(2);

	/**
	 * ? === === === Fields === === ===
	 */

	/**
	 * Stable numeric code used for metadata persistence.
	 */
	private final int code;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a file usage status with its persistent numeric code.
	 *
	 * @param code the persistent numeric code of the status
	 */
	FileUsageStatus(int code) {
		this.code = code;
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the persistent numeric code of this status.
	 *
	 * @return the persistent numeric code
	 */
	@Override
	public int getCode() {
		return this.code;
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Resolves a file usage status from its persistent numeric code.
	 *
	 * @param code the persistent numeric code to resolve
	 * @return the file usage status associated with the supplied code
	 * @throws IllegalArgumentException if the code does not correspond to a
	 *                                  known file usage status
	 */
	public static FileUsageStatus fromCode(int code) {
		return CodedEnums.fromCode(
				values(),
				code,
				"Unknown file usage status code");
	}
}
