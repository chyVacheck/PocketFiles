/**
 * @file BenchmarkEnvironmentCollectorTest.java
 * @module pocket-files-benchmark
 * @description Verifies the behavior of BenchmarkEnvironmentCollector.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.environment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkEnvironment;

class BenchmarkEnvironmentCollectorTest {

	/**
	 * ? === === === Fields === === ===
	 */

	private final BenchmarkEnvironmentCollector collector = new BenchmarkEnvironmentCollector();

	@TempDir
	private Path temporaryDirectory;

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldCollectRuntimeEnvironment() throws IOException {
		Path storageDirectory = this.temporaryDirectory.resolve("storage");

		BenchmarkEnvironment environment = this.collector.collect(storageDirectory);

		assertTrue(Files.isDirectory(storageDirectory));

		assertEquals(
				System.getProperty("java.version"),
				environment.javaVersion());

		assertEquals(
				System.getProperty("java.vendor"),
				environment.javaVendor());

		assertEquals(
				System.getProperty("os.name"),
				environment.osName());

		assertEquals(
				System.getProperty("os.version"),
				environment.osVersion());

		assertEquals(
				System.getProperty("os.arch"),
				environment.architecture());

		assertTrue(environment.availableProcessors() > 0);
		assertTrue(environment.maximumJvmMemoryBytes() > 0);

		assertFalse(environment.filesystemName().isBlank());
		assertFalse(environment.filesystemType().isBlank());

		assertTrue(environment.totalDiskSpaceBytes() >= 0);
		assertTrue(environment.usableDiskSpaceBytes() >= 0);

		assertTrue(
				environment.usableDiskSpaceBytes() <= environment.totalDiskSpaceBytes());
	}
}
