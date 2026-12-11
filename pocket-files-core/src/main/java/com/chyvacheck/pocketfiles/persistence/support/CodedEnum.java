/**
 * @file CodedEnum.java
 * @module pocket-files-core
 * @description Exposes the stable numeric code of a persisted enumeration value.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.persistence.support;

/**
 * Represents an enum value that has a stable numeric code.
 *
 * <p>
 * The code is used to store enum values in metadata storage independently
 * from their Java enum names.
 */
public interface CodedEnum {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the persistent numeric code of this enum value.
	 *
	 * @return the numeric code of this enum value
	 */
	int getCode();
}
