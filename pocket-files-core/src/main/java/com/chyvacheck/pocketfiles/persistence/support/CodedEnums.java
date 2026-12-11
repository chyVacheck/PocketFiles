/**
 * @file CodedEnums.java
 * @module pocket-files-core
 * @description Resolves enumeration values from their stable numeric codes.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.persistence.support;

/**
 * Provides utility operations for enums that implement {@link CodedEnum}.
 */
public final class CodedEnums {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents creation of utility class instances.
	 */
	private CodedEnums() {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Finds an enum value by its persistent numeric code.
	 *
	 * @param <T>                the enum type implementing {@link CodedEnum}
	 * @param values             all available values of the enum type
	 * @param code               the persistent numeric code to find
	 * @param errorMessagePrefix the prefix used for the exception message
	 * @return the enum value whose code matches the supplied code
	 * @throws IllegalArgumentException if no enum value has the supplied code
	 */
	public static <T extends Enum<T> & CodedEnum> T fromCode(
			T[] values,
			int code,
			String errorMessagePrefix) {
		for (T value : values) {
			if (value.getCode() == code) {
				return value;
			}
		}

		throw new IllegalArgumentException(
				errorMessagePrefix + ": " + code);
	}
}
