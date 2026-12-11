/**
 * @file SaveFileResult.java
 * @module pocket-files-core
 * @description Returns the persisted usage and physical metadata after a save.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.storage.StoredFile;

import java.util.Objects;

/**
 * Result of a successful file save operation.
 *
 * <p>
 * This record combines the low-level stored file information with the metadata
 * records created by the selected metadata adapter.
 *
 * @param storedFile           the physical file information from local storage
 * @param physicalFileMetadata the metadata associated with the physical file
 * @param fileUsageMetadata    the metadata associated with the file usage
 */
public record SaveFileResult(
		StoredFile storedFile,
		PhysicalFileMetadata physicalFileMetadata,
		FileUsageMetadata fileUsageMetadata) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a validated save file result.
	 *
	 * @param storedFile           the physical file information from local storage
	 * @param physicalFileMetadata the metadata associated with the physical file
	 * @param fileUsageMetadata    the metadata associated with the file usage
	 * @throws NullPointerException if one of the result parts is {@code null}
	 */
	public SaveFileResult {
		Objects.requireNonNull(storedFile, "storedFile must not be null");
		Objects.requireNonNull(physicalFileMetadata, "physicalFileMetadata must not be null");
		Objects.requireNonNull(fileUsageMetadata, "fileUsageMetadata must not be null");
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a save file result from all saved file parts.
	 *
	 * @param storedFile           the physical file information from local storage
	 * @param physicalFileMetadata the metadata record from {@code physical_files}
	 * @param fileUsageMetadata    the metadata record from {@code file_usages}
	 * @return save file result
	 */
	public static SaveFileResult at(
			StoredFile storedFile,
			PhysicalFileMetadata physicalFileMetadata,
			FileUsageMetadata fileUsageMetadata) {
		return new SaveFileResult(
				storedFile,
				physicalFileMetadata,
				fileUsageMetadata);
	}
}
