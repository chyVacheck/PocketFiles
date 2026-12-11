/**
 * @file BenchmarkFileContentGeneratorTest.java
 * @module pocket-files-benchmark
 * @description Verifies the behavior of BenchmarkFileContentGenerator.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.data;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkMode;

class BenchmarkFileContentGeneratorTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int FILE_SIZE_BYTES = 4 * 1024;

	private static final long RANDOM_SEED = 42L;

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldGenerateIdenticalContentInDuplicateMode() {
		BenchmarkFileContentGenerator generator = new BenchmarkFileContentGenerator(
				BenchmarkMode.DUPLICATE,
				FILE_SIZE_BYTES,
				RANDOM_SEED);

		byte[] firstContent = generator.generate(0);
		byte[] secondContent = generator.generate(100);

		assertArrayEquals(firstContent, secondContent);

		// Arrays contain the same data but remain independent instances.
		assertNotSame(firstContent, secondContent);
	}

	@Test
	void shouldGenerateDifferentContentInUniqueMode() {
		BenchmarkFileContentGenerator generator = new BenchmarkFileContentGenerator(
				BenchmarkMode.UNIQUE,
				FILE_SIZE_BYTES,
				RANDOM_SEED);

		byte[] firstContent = generator.generate(0);
		byte[] secondContent = generator.generate(1);

		assertFalse(
				Arrays.equals(
						firstContent,
						secondContent));
	}

	@Test
	void shouldGenerateDeterministicContent() {
		BenchmarkFileContentGenerator firstGenerator = new BenchmarkFileContentGenerator(
				BenchmarkMode.UNIQUE,
				FILE_SIZE_BYTES,
				RANDOM_SEED);

		BenchmarkFileContentGenerator secondGenerator = new BenchmarkFileContentGenerator(
				BenchmarkMode.UNIQUE,
				FILE_SIZE_BYTES,
				RANDOM_SEED);

		assertArrayEquals(
				firstGenerator.generate(123),
				secondGenerator.generate(123));
	}

	@Test
	void shouldReturnConfiguredFileSize() {
		BenchmarkFileContentGenerator generator = new BenchmarkFileContentGenerator(
				BenchmarkMode.UNIQUE,
				FILE_SIZE_BYTES,
				RANDOM_SEED);

		assertEquals(
				FILE_SIZE_BYTES,
				generator.fileSizeBytes());

		assertEquals(
				FILE_SIZE_BYTES,
				generator.generate(0).length);
	}

	@Test
	void shouldProtectTemplateFromCallerModification() {
		BenchmarkFileContentGenerator generator = new BenchmarkFileContentGenerator(
				BenchmarkMode.DUPLICATE,
				FILE_SIZE_BYTES,
				RANDOM_SEED);

		byte[] firstContent = generator.generate(0);
		byte originalFirstByte = firstContent[0];

		// Simulate accidental modification by benchmark code.
		firstContent[0] = (byte) (firstContent[0] + 1);

		byte[] secondContent = generator.generate(0);

		assertEquals(
				originalFirstByte,
				secondContent[0]);
	}

	@Test
	void shouldRejectNegativeOperationIndex() {
		BenchmarkFileContentGenerator generator = new BenchmarkFileContentGenerator(
				BenchmarkMode.UNIQUE,
				FILE_SIZE_BYTES,
				RANDOM_SEED);

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> generator.generate(-1));

		assertEquals(
				"operationIndex must not be negative",
				exception.getMessage());
	}

	@Test
	void shouldRejectFileSizeSmallerThanLong() {
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> new BenchmarkFileContentGenerator(
						BenchmarkMode.UNIQUE,
						Long.BYTES - 1,
						RANDOM_SEED));

		assertEquals(
				"fileSizeBytes must be at least 8 bytes",
				exception.getMessage());
	}
}
