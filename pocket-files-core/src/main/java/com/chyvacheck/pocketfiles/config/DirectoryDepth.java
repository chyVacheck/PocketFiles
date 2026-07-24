package com.chyvacheck.pocketfiles.config;

/**
 * Defines how deeply PocketFiles organizes stored files into date-based
 * directories.
 *
 * <p>
 * Each value represents the smallest date component included in the generated
 * storage path.
 */
public enum DirectoryDepth {

	/**
	 * Organizes files by year.
	 */
	YEAR,

	/**
	 * Organizes files by year and month.
	 */
	MONTH,

	/**
	 * Organizes files by year, month and day.
	 */
	DAY,

	/**
	 * Organizes files by year, month, day and hour.
	 */
	HOUR
}
