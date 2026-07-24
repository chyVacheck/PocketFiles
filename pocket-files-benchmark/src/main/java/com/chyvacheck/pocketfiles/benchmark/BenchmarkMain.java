package com.chyvacheck.pocketfiles.benchmark;

public final class BenchmarkMain {

	private BenchmarkMain() {
	}

	public static void main(String[] args) {
		String pocketFilesVersion = System.getProperty(
				"pocketFilesBenchmark.version",
				"unknown");

		System.out.println("PocketFiles benchmark");
		System.out.println("=====================");
		System.out.println("PocketFiles version: " + pocketFilesVersion);
	}
}
