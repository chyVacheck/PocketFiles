/**
 * @file PhysicalFileStatus.java
 * @module pocket-files-core
 * @description Defines the persisted states of physical content.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.status;

import com.chyvacheck.pocketfiles.persistence.support.CodedEnum;
import com.chyvacheck.pocketfiles.persistence.support.CodedEnums;

/**
 * Represents the lifecycle status of a physical file managed by PocketFiles.
 *
 * <p>
 * Each status has a stable numeric code that is persisted in the
 * {@code physical_files} metadata table. Persistent codes must not be changed
 * after they have been released.
 */
public enum PhysicalFileStatus implements CodedEnum {

	/**
	 * The physical file is being prepared and is not yet available for use.
	 */
	PENDING(0),

	/**
	 * The physical file is stored successfully and available for use.
	 */
	ACTIVE(1),

	/**
	 * The physical file is no longer referenced by any active file usage.
	 */
	ORPHANED(2),

	/**
	 * The physical file has been logically deleted.
	 */
	DELETED(3),

	/**
	 * The metadata exists, but the physical file cannot be found in storage.
	 */
	MISSING(4),

	/**
	 * The physical file could not be stored or processed successfully.
	 */
	FAILED(5),

	/**
	 * Permanent deletion was claimed and must be completed before reuse.
	 *
	 * @since 0.2.0
	 */
	PURGING(6);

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
	 * Creates a physical file status with its persistent numeric code.
	 *
	 * @param code the persistent numeric code of the status
	 */
	PhysicalFileStatus(int code) {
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
	 * Resolves a physical file status from its persistent numeric code.
	 *
	 * @param code the persistent numeric code to resolve
	 * @return the physical file status associated with the supplied code
	 * @throws IllegalArgumentException if the code does not correspond to a
	 *                                  known physical file status
	 */
	public static PhysicalFileStatus fromCode(int code) {
		return CodedEnums.fromCode(
				values(),
				code,
				"Unknown physical file status code");
	}
}
