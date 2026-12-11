/**
 * @file BenchmarkFileContentGenerator.java
 * @module pocket-files-benchmark
 * @description Generates repeatable input data for benchmark uploads.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.benchmark.data;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.Random;

import com.chyvacheck.pocketfiles.benchmark.config.BenchmarkMode;

/**
 * Generates deterministic binary content for benchmark files.
 *
 * <p>
 * In {@link BenchmarkMode#DUPLICATE} mode every operation receives identical
 * content. In {@link BenchmarkMode#UNIQUE} mode the first eight bytes contain
 * the operation index, making every generated file unique.
 */
public final class BenchmarkFileContentGenerator {

	/**
	 * ? === === === Fields === === ===
	 */

	private final BenchmarkMode mode;

	private final byte[] contentTemplate;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a benchmark content generator.
	 *
	 * @param mode          benchmark content generation mode
	 * @param fileSizeBytes generated file size in bytes
	 * @param randomSeed    seed used to generate deterministic template content
	 */
	public BenchmarkFileContentGenerator(
			BenchmarkMode mode,
			int fileSizeBytes,
			long randomSeed) {

		this.mode = Objects.requireNonNull(
				mode,
				"mode must not be null");

		if (fileSizeBytes < Long.BYTES) {
			throw new IllegalArgumentException(
					"fileSizeBytes must be at least "
							+ Long.BYTES
							+ " bytes");
		}

		this.contentTemplate = new byte[fileSizeBytes];

		// Fill the template once so that data generation remains deterministic
		// while avoiding random generation for every benchmark operation.
		new Random(randomSeed)
				.nextBytes(this.contentTemplate);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Generates content for one benchmark save operation.
	 *
	 * <p>
	 * A new byte array is returned for every invocation. The caller may safely
	 * modify it without affecting subsequent generated content.
	 *
	 * @param operationIndex zero-based benchmark operation index
	 * @return generated file content
	 */
	public byte[] generate(long operationIndex) {
		if (operationIndex < 0) {
			throw new IllegalArgumentException(
					"operationIndex must not be negative");
		}

		byte[] content = this.contentTemplate.clone();

		if (this.mode == BenchmarkMode.UNIQUE) {
			// Encode the operation index into the first eight bytes.
			// The remaining bytes stay identical and deterministic.
			ByteBuffer
					.wrap(content, 0, Long.BYTES)
					.putLong(operationIndex);
		}

		return content;
	}

	/**
	 * Returns the generated file size.
	 *
	 * @return file size in bytes
	 */
	public int fileSizeBytes() {
		return this.contentTemplate.length;
	}
}
