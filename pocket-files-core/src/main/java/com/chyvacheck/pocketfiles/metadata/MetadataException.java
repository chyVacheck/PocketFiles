/**
 * @file MetadataException.java
 * @module pocket-files-core
 * @description Backend-neutral failure reported by metadata adapters.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.metadata;

import java.io.IOException;

/**
 * Checked failure from a PocketFiles metadata backend.
 *
 * @since 0.2.0
 */
public class MetadataException extends Exception {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final long serialVersionUID = 1L;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Reports a metadata operation failure without a nested cause.
	 */
	public MetadataException(String message) {
		super(message);
	}

	/**
	 * Reports a metadata operation failure and retains the backend cause.
	 */
	public MetadataException(String message, Throwable cause) {
		super(message, cause);
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Carries file I/O across the metadata-only transaction boundary.
	 */
	static final class CallbackIoFailure extends MetadataException {

		/**
		 * ? === === === Static Fields === === ===
		 */

		private static final long serialVersionUID = 1L;

		/**
		 * ? === === === Constructors === === ===
		 */

		/**
		 * Preserves the original checked I/O failure through transaction handling.
		 */
		CallbackIoFailure(IOException original) {
			super(original.getMessage(), original);
		}

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Returns the original I/O error for propagation across the metadata callback boundary.
		 */
		IOException original() {
			return (IOException) this.getCause();
		}
	}
}
