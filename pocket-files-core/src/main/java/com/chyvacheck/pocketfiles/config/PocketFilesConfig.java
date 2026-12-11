/**
 * @file PocketFilesConfig.java
 * @module pocket-files-core
 * @description Defines the location, path layout and upload limits of an installation.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.config;

import java.nio.file.Path;
import java.util.Objects;

import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import com.chyvacheck.pocketfiles.config.path.FilePathLayout;
import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;

/**
 * Immutable configuration used to initialize PocketFiles.
 *
 * <p>
 * The configuration defines the root storage directory and the layout used to
 * distribute physical files across directories.
 *
 * <p>
 * Instances are created through {@link #builder()}. The base directory is
 * required. By default, PocketFiles uses the standard SHA-256 layout and
 * imposes no practical file-size limit.
 *
 * <p>
 * Example using the default SHA-256 layout:
 *
 * <pre>{@code
 * PocketFilesConfig config = PocketFilesConfig.builder()
 * 		.baseDirectory(Path.of("./storage"))
 * 		.build();
 * }</pre>
 *
 * <p>
 * Example using a custom file path layout:
 *
 * <pre>{@code
 * PocketFilesConfig config = PocketFilesConfig.builder()
 * 		.baseDirectory(Path.of("./storage"))
 * 		.filePathLayout(Sha256FilePathLayout.at(2, 1))
 * 		.build();
 * }</pre>
 */
public final class PocketFilesConfig {

	/**
	 * ? === === === Fields === === ===
	 */

	/**
	 * Root directory where PocketFiles stores physical files and metadata.
	 *
	 * <p>
	 * Only storage-relative paths are persisted in metadata. Absolute paths are
	 * resolved against this directory.
	 */
	private final Path baseDirectory;

	/**
	 * Layout used to distribute physical files across directories.
	 */
	private final FilePathLayout filePathLayout;

	private final long maxFileSizeBytes;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates an immutable configuration from a builder.
	 *
	 * @param builder the builder containing configuration values
	 * @throws NullPointerException if the builder does not contain a base
	 *                              directory or file path layout
	 */
	private PocketFilesConfig(Builder builder) {

		this.baseDirectory = Objects.requireNonNull(
				builder.baseDirectory,
				"baseDirectory must not be null");

		this.filePathLayout = Objects.requireNonNull(
				builder.filePathLayout,
				"filePathLayout must not be null");
		this.maxFileSizeBytes = builder.maxFileSizeBytes;
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the root PocketFiles storage directory.
	 *
	 * @return the root storage directory
	 */
	public Path getBaseDirectory() {
		return this.baseDirectory;
	}

	/**
	 * Returns the configured physical file path layout.
	 *
	 * @return the configured file path layout
	 */
	public FilePathLayout getFilePathLayout() {
		return this.filePathLayout;
	}

	/**
	 * Returns the inclusive file-size limit in bytes ({@link Long#MAX_VALUE} by default).
	 *
	 * @return maximum accepted size in bytes
	 * @since 0.2.0
	 */
	public long getMaxFileSizeBytes() {
		return this.maxFileSizeBytes;
	}

	/**
	 * Returns the configured date-based directory depth.
	 *
	 * <p>
	 * This compatibility method is available only when the configured layout is
	 * a {@link DateFilePathLayout}. New code should use
	 * {@link #getFilePathLayout()}.
	 *
	 * @return the configured date-based directory depth
	 * @throws IllegalStateException if the configured layout is not date-based
	 * @deprecated use {@link #getFilePathLayout()} instead
	 */
	@Deprecated(since = "0.2.0")
	public DirectoryDepth getDirectoryDepth() {
		if (this.filePathLayout instanceof DateFilePathLayout dateLayout) {
			return dateLayout.directoryDepth();
		}

		throw new IllegalStateException("directoryDepth is available only for DATE file path layout");
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a new configuration builder.
	 *
	 * @return a new configuration builder
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Builder for creating immutable {@link PocketFilesConfig} instances.
	 *
	 * <p>
	 * The base directory must be configured explicitly. The file path layout
	 * defaults to the standard SHA-256 layout.
	 */
	public static final class Builder {

		/**
		 * ? === === === Fields === === ===
		 */

		/**
		 * Root PocketFiles storage directory.
		 */
		private Path baseDirectory;

		/**
		 * Layout used to distribute physical files across directories.
		 *
		 * <p>
		 * The standard SHA-256 layout {@code [2, 1]} is used by default.
		 * A date-based layout can be configured explicitly when required.
		 */
		private FilePathLayout filePathLayout = Sha256FilePathLayout.standard();
		private long maxFileSizeBytes = Long.MAX_VALUE;

		/**
		 * ? === === === Constructors === === ===
		 */

		/**
		 * Creates an empty configuration builder.
		 */
		private Builder() {
		}

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Sets the root PocketFiles storage directory.
		 *
		 * @param baseDirectory the root storage directory
		 * @return this builder
		 */
		public Builder baseDirectory(Path baseDirectory) {
			this.baseDirectory = baseDirectory;
			return this;
		}

		/**
		 * Sets the layout used to distribute physical files across directories.
		 *
		 * @param filePathLayout the physical file path layout
		 * @return this builder
		 */
		public Builder filePathLayout(FilePathLayout filePathLayout) {
			this.filePathLayout = filePathLayout;
			return this;
		}

		/**
		 * Sets the inclusive per-file limit. Zero permits only empty files.
		 *
		 * @param maxFileSizeBytes maximum accepted size in bytes
		 * @return this builder
		 * @throws IllegalArgumentException if the limit is negative
		 * @since 0.2.0
		 */
		public Builder maxFileSizeBytes(long maxFileSizeBytes) {
			if (maxFileSizeBytes < 0) {
				throw new IllegalArgumentException("maxFileSizeBytes must not be negative");
			}
			this.maxFileSizeBytes = maxFileSizeBytes;
			return this;
		}

		/**
		 * Sets a date-based directory layout with the specified depth.
		 *
		 * <p>
		 * This compatibility method creates a {@link DateFilePathLayout}. New
		 * code should use {@link #filePathLayout(FilePathLayout)}.
		 *
		 * @param directoryDepth the deepest date component included in generated
		 *                       paths
		 * @return this builder
		 * @deprecated use {@link #filePathLayout(FilePathLayout)} instead
		 */
		@Deprecated(since = "0.2.0")
		public Builder directoryDepth(DirectoryDepth directoryDepth) {
			this.filePathLayout = DateFilePathLayout.at(directoryDepth);
			return this;
		}

		/**
		 * Builds an immutable PocketFiles configuration.
		 *
		 * @return the created configuration
		 * @throws NullPointerException if the base directory or file path layout
		 *                              is {@code null}
		 */
		public PocketFilesConfig build() {
			return new PocketFilesConfig(this);
		}
	}
}
