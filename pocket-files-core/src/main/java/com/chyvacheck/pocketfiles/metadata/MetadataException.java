package com.chyvacheck.pocketfiles.metadata;

import java.io.IOException;

/**
 * Checked failure from a PocketFiles metadata backend.
 *
 * @since 0.2.0
 */
public class MetadataException extends Exception {

	private static final long serialVersionUID = 1L;

	public MetadataException(String message) {
		super(message);
	}

	public MetadataException(String message, Throwable cause) {
		super(message, cause);
	}

	/** Carries file I/O across the metadata-only transaction boundary. */
	static final class CallbackIoFailure extends MetadataException {

		private static final long serialVersionUID = 1L;

		CallbackIoFailure(IOException original) {
			super(original.getMessage(), original);
		}

		IOException original() {
			return (IOException) this.getCause();
		}
	}
}
