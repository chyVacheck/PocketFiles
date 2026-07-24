package com.chyvacheck.pocketfiles.benchmark;

import java.io.IOException;

import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;
import com.chyvacheck.pocketfiles.benchmark.environment.BenchmarkEnvironmentCollector;
import com.chyvacheck.pocketfiles.benchmark.result.BenchmarkEnvironment;

/**
 * Entry point for PocketFiles benchmark execution.
 */
public final class BenchmarkMain {

	private BenchmarkMain() {
	}

	/**
	 * Parses benchmark configuration and starts the benchmark application.
	 *
	 * @param args benchmark command-line arguments
	 * @throws IOException if benchmark environment cannot be inspected
	 */
	public static void main(String[] args) throws IOException {
		String pocketFilesVersion = System.getProperty(
				"pocketFilesBenchmark.version",
				"unknown");

		BenchmarkConfig config = BenchmarkConfig.fromArguments(args);

		BenchmarkEnvironment environment = new BenchmarkEnvironmentCollector()
				.collect(config.storageDirectory());

		System.out.println("PocketFiles benchmark");
		System.out.println("=====================");
		System.out.println(
				"PocketFiles version: "
						+ pocketFilesVersion);

		System.out.println();
		System.out.println("Configuration");
		System.out.println("-------------");
		System.out.println("Run ID: " + config.runId());
		System.out.println("Mode: " + config.mode());
		System.out.println(
				"File count: " + config.fileCount());
		System.out.println(
				"File size: "
						+ config.fileSizeBytes()
						+ " bytes");
		System.out.println(
				"Read operations: "
						+ config.readOperations());
		System.out.println(
				"Random seed: "
						+ config.randomSeed());
		System.out.println(
				"Storage directory: "
						+ config.storageDirectory());
		System.out.println(
				"Report directory: "
						+ config.reportDirectory());

		System.out.println();
		System.out.println("Environment");
		System.out.println("-----------");
		System.out.println(
				"Java: "
						+ environment.javaVersion()
						+ " ("
						+ environment.javaVendor()
						+ ")");
		System.out.println(
				"Operating system: "
						+ environment.osName()
						+ " "
						+ environment.osVersion());
		System.out.println(
				"Architecture: "
						+ environment.architecture());
		System.out.println(
				"Available processors: "
						+ environment.availableProcessors());
		System.out.println(
				"Maximum JVM memory: "
						+ environment.maximumJvmMemoryBytes()
						+ " bytes");
		System.out.println(
				"Filesystem: "
						+ environment.filesystemType()
						+ " ("
						+ environment.filesystemName()
						+ ")");
		System.out.println(
				"Total disk space: "
						+ environment.totalDiskSpaceBytes()
						+ " bytes");
		System.out.println(
				"Usable disk space: "
						+ environment.usableDiskSpaceBytes()
						+ " bytes");
	}
}
