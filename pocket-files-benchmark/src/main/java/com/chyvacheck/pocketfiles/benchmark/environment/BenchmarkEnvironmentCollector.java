/**
 * @file BenchmarkEnvironmentCollector.java
 * @module pocket-files-benchmark
 * @description Collects runtime and machine details for benchmark reports.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.environment;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkEnvironment;

/**
 * Collects information about the environment in which a benchmark runs.
 */
public final class BenchmarkEnvironmentCollector {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final String UNKNOWN_VALUE = "unknown";

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Collects runtime and filesystem environment information.
	 *
	 * <p>
	 * The storage directory is created when it does not yet exist because
	 * {@link Files#getFileStore(Path)} requires an existing path.
	 *
	 * @param storageDirectory benchmark storage directory
	 * @return collected benchmark environment
	 * @throws IOException if the storage directory or filesystem information
	 *                     cannot be accessed
	 */
	public BenchmarkEnvironment collect(
			Path storageDirectory) throws IOException {

		Objects.requireNonNull(
				storageDirectory,
				"storageDirectory must not be null");

		Path normalizedStorageDirectory = storageDirectory
				.toAbsolutePath()
				.normalize();

		Files.createDirectories(normalizedStorageDirectory);

		FileStore fileStore = Files.getFileStore(normalizedStorageDirectory);

		Runtime runtime = Runtime.getRuntime();

		return new BenchmarkEnvironment(
				getSystemProperty("java.version"),
				getSystemProperty("java.vendor"),
				getSystemProperty("os.name"),
				getSystemProperty("os.version"),
				getSystemProperty("os.arch"),
				runtime.availableProcessors(),
				runtime.maxMemory(),
				fileStore.name(),
				fileStore.type(),
				fileStore.getTotalSpace(),
				fileStore.getUsableSpace());
	}

	/**
	 * Reads a system property while protecting reports from missing values.
	 *
	 * @param name system property name
	 * @return system property value or {@code unknown}
	 */
	private String getSystemProperty(String name) {
		return System.getProperty(
				name,
				UNKNOWN_VALUE);
	}
}
