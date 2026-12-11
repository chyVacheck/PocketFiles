/**
 * @file OpenFileResult.java
 * @module pocket-files-core
 * @description Returns usage and physical metadata together with a resolved local path.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Result of a successful file open operation.
 *
 * <p>
 * This record contains the logical file usage metadata, the related physical
 * file metadata and the resolved absolute path to the stored file.
 *
 * @param fileUsageMetadata    the metadata associated with the requested file
 *                             usage
 * @param physicalFileMetadata the metadata associated with the physical file
 * @param absolutePath         the resolved absolute path to the stored file
 */
public record OpenFileResult(
		FileUsageMetadata fileUsageMetadata,
		PhysicalFileMetadata physicalFileMetadata,
		Path absolutePath) {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a validated open file result.
	 *
	 * @param fileUsageMetadata    the metadata associated with the requested file
	 *                             usage
	 * @param physicalFileMetadata the metadata associated with the physical file
	 * @param absolutePath         the resolved absolute path to the stored file
	 * @throws NullPointerException if one of the result parts is {@code null}
	 */
	public OpenFileResult {
		Objects.requireNonNull(fileUsageMetadata, "fileUsageMetadata must not be null");
		Objects.requireNonNull(physicalFileMetadata, "physicalFileMetadata must not be null");
		Objects.requireNonNull(absolutePath, "absolutePath must not be null");
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates an open file result from all resolved file parts.
	 *
	 * @param fileUsageMetadata    metadata record from {@code file_usages}
	 * @param physicalFileMetadata metadata record from {@code physical_files}
	 * @param absolutePath         resolved absolute path to the stored file
	 * @return open file result
	 */
	public static OpenFileResult at(
			FileUsageMetadata fileUsageMetadata,
			PhysicalFileMetadata physicalFileMetadata,
			Path absolutePath) {
		return new OpenFileResult(
				fileUsageMetadata,
				physicalFileMetadata,
				absolutePath);
	}
}
