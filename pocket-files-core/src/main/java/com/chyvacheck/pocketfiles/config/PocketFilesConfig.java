package com.chyvacheck.pocketfiles.config;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Immutable configuration used to initialize PocketFiles.
 *
 * <p>
 * The configuration defines the root storage directory and the depth of
 * date-based directories used to organize physical files.
 *
 * <p>
 * Instances are created through {@link #builder()}. The base directory is
 * required, while the default directory depth is {@link DirectoryDepth#DAY}.
 *
 * <p>
 * Example:
 *
 * <pre>{@code
 * PocketFilesConfig config = PocketFilesConfig.builder()
 * 		.baseDirectory(Path.of("./storage"))
 * 		.directoryDepth(DirectoryDepth.DAY)
 * 		.build();
 * }</pre>
 */
public final class PocketFilesConfig {

	/**
	 * Root directory where PocketFiles stores physical files and metadata.
	 *
	 * <p>
	 * Only storage-relative paths are persisted in metadata. Absolute paths are
	 * resolved against this directory.
	 */
	private final Path baseDirectory;

	/**
	 * Depth of the date-based directory structure used for physical files.
	 */
	private final DirectoryDepth directoryDepth;

	/**
	 * Creates an immutable configuration from a builder.
	 *
	 * @param builder the builder containing configuration values
	 * @throws NullPointerException if the builder does not contain a base
	 *                              directory or directory depth
	 */
	private PocketFilesConfig(Builder builder) {
		this.baseDirectory = Objects.requireNonNull(
				builder.baseDirectory,
				"baseDirectory must not be null");

		this.directoryDepth = Objects.requireNonNull(
				builder.directoryDepth,
				"directoryDepth must not be null");
	}

	/**
	 * Returns the root PocketFiles storage directory.
	 *
	 * @return the root storage directory
	 */
	public Path getBaseDirectory() {
		return this.baseDirectory;
	}

	/**
	 * Returns the configured date-based directory depth.
	 *
	 * @return the directory depth
	 */
	public DirectoryDepth getDirectoryDepth() {
		return this.directoryDepth;
	}

	/**
	 * Creates a new configuration builder.
	 *
	 * @return a new configuration builder
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * Builder for creating immutable {@link PocketFilesConfig} instances.
	 *
	 * <p>
	 * The base directory must be configured explicitly. The directory depth
	 * defaults to {@link DirectoryDepth#DAY}.
	 */
	public static final class Builder {

		/**
		 * Root PocketFiles storage directory.
		 */
		private Path baseDirectory;

		/**
		 * Date-based directory depth.
		 *
		 * <p>
		 * {@link DirectoryDepth#DAY} is used by default.
		 */
		private DirectoryDepth directoryDepth = DirectoryDepth.DAY;

		/**
		 * Creates an empty configuration builder.
		 */
		private Builder() {
		}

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
		 * Sets the depth of the date-based directory structure.
		 *
		 * @param directoryDepth the directory depth
		 * @return this builder
		 */
		public Builder directoryDepth(DirectoryDepth directoryDepth) {
			this.directoryDepth = directoryDepth;
			return this;
		}

		/**
		 * Builds an immutable PocketFiles configuration.
		 *
		 * @return the created configuration
		 * @throws NullPointerException if the base directory or directory depth
		 *                              is {@code null}
		 */
		public PocketFilesConfig build() {
			return new PocketFilesConfig(this);
		}
	}
}
