package com.chyvacheck.pocketfiles.benchmark;

import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkConfig;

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
	 */
	public static void main(String[] args) {
		String pocketFilesVersion = System.getProperty(
				"pocketFilesBenchmark.version",
				"unknown");

		BenchmarkConfig config = BenchmarkConfig.fromArguments(args);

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
	}
}
