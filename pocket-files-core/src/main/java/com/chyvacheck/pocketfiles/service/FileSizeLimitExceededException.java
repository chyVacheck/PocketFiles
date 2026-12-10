package com.chyvacheck.pocketfiles.service;

import java.io.IOException;

/**
 * Indicates that the upload contained more bytes than PocketFiles allows.
 *
 * @since 0.2.0
 */
public final class FileSizeLimitExceededException extends IOException {

	private static final long serialVersionUID = 1L;

	private final long maxFileSizeBytes;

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
	 * @return maximum accepted size in bytes
	 */
	public long getMaxFileSizeBytes() {
		return this.maxFileSizeBytes;
	}
}
