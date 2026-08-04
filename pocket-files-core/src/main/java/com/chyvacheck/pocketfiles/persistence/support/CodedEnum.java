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
	 * Returns the persistent numeric code of this enum value.
	 *
	 * @return the numeric code of this enum value
	 */
	int getCode();
}
