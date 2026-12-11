/**
 * @file FileSizeLimitExceededException.java
 * @module pocket-files-core
 * @description Reports uploads exceeding the configured byte limit.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.service;

import java.io.IOException;

/**
 * Indicates that the upload contained more bytes than PocketFiles allows.
 *
 * @since 0.2.0
 */
public final class FileSizeLimitExceededException extends IOException {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final long serialVersionUID = 1L;

	/**
	 * ? === === === Fields === === ===
	 */

	private final long maxFileSizeBytes;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates an exception for the configured limit.
	 *
	 * @param maxFileSizeBytes maximum accepted size in bytes
	 */
	public FileSizeLimitExceededException(long maxFileSizeBytes) {
		super("File exceeds the maximum size of " + maxFileSizeBytes + " bytes");
		this.maxFileSizeBytes = maxFileSizeBytes;
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * @return maximum accepted size in bytes
	 */
	public long getMaxFileSizeBytes() {
		return this.maxFileSizeBytes;
	}
}
