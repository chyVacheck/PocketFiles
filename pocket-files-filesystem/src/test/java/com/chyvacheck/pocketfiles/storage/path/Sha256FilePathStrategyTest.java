/**
 * @file Sha256FilePathStrategyTest.java
 * @module pocket-files-filesystem
 * @description Verifies the behavior of Sha256FilePathStrategy.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage.path;

import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Sha256FilePathStrategyTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final UUID PHYSICAL_FILE_UUID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

	private static final String SHA256 = "ab4f7c93e7a52bdf98e753e174f8c497f214668323016b8c63e4091d6e2bc345";

	// ? at

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldThrowExceptionWhenLayoutIsNull() {
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> Sha256FilePathStrategy.at(null));

		assertEquals("layout must not be null", exception.getMessage());
	}

	@Test
	void shouldCreateStrategy() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		String relativePath = strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				"pdf",
				SHA256);

		assertEquals("ab/4/123e4567-e89b-12d3-a456-426614174000.pdf", relativePath);
	}

	// ? generateRelativePath

	@Test
	void shouldThrowExceptionWhenPhysicalFileUuidIsNull() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> strategy.generateRelativePath(
						null,
						"pdf",
						SHA256));

		assertEquals("physicalFileUuid must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSha256IsNull() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						null));

		assertEquals("sha256 must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSha256IsEmpty() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						""));

		assertEquals("sha256 must contain exactly 64 hexadecimal characters", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSha256IsBlank() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						"   "));

		assertEquals("sha256 must contain exactly 64 hexadecimal characters", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSha256IsTooShort() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						"ab4f"));

		assertEquals("sha256 must contain exactly 64 hexadecimal characters", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSha256IsTooLong() {
		Sha256FilePathStrategy strategy = createStrategy(2, 2);

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						SHA256 + "a"));

		assertEquals("sha256 must contain exactly 64 hexadecimal characters", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSha256ContainsNonHexadecimalCharacters() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		String invalidSha256 = "zb4f7c93e7a52bdf98e753e174f8c497f214668323016b8c63e4091d6e2bc345";

		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						invalidSha256));

		assertEquals("sha256 must contain exactly 64 hexadecimal characters", exception.getMessage());
	}

	@Test
	void shouldGenerateRelativePathUsingTwoAndOneSegments() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		String relativePath = strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				"pdf",
				SHA256);

		assertEquals("ab/4/123e4567-e89b-12d3-a456-426614174000.pdf", relativePath);
	}

	@Test
	void shouldGenerateRelativePathUsingTwoAndTwoSegments() {
		Sha256FilePathStrategy strategy = createStrategy(2, 2);

		String relativePath = strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				"pdf",
				SHA256);

		assertEquals("ab/4f/123e4567-e89b-12d3-a456-426614174000.pdf", relativePath);
	}

	@Test
	void shouldGenerateRelativePathUsingMultipleSegments() {
		Sha256FilePathStrategy strategy = createStrategy(2, 2, 1);

		String relativePath = strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				"pdf",
				SHA256);

		assertEquals("ab/4f/7/123e4567-e89b-12d3-a456-426614174000.pdf", relativePath);
	}

	@Test
	void shouldGenerateRelativePathWithoutExtension() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		String relativePath = strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				null,
				SHA256);

		assertEquals("ab/4/123e4567-e89b-12d3-a456-426614174000", relativePath);
	}

	@Test
	void shouldNormalizeUppercaseSha256() {
		Sha256FilePathStrategy strategy = createStrategy(2, 1);

		String relativePath = strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				"pdf",
				SHA256.toUpperCase());

		assertEquals("ab/4/123e4567-e89b-12d3-a456-426614174000.pdf", relativePath);
	}

	@Test
	void shouldDistributeAllStandardHashPrefixesAcrossUniqueDirectories() {
		// Arrange
		Sha256FilePathStrategy strategy = this.createStrategy(2, 1);

		Set<String> expectedDirectories = new HashSet<>();

		Set<String> actualDirectories = new HashSet<>();

		// Act
		for (int firstSegmentValue = 0; firstSegmentValue < 256; firstSegmentValue++) {
			String firstSegment = String.format(
					"%02x",
					firstSegmentValue);

			for (int secondSegmentValue = 0; secondSegmentValue < 16; secondSegmentValue++) {
				String secondSegment = Integer.toHexString(
						secondSegmentValue);

				String sha256 = firstSegment
						+ secondSegment
						+ "0".repeat(61);

				String relativePath = strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						sha256);

				String directoryPath = relativePath.substring(
						0,
						relativePath.lastIndexOf('/'));

				expectedDirectories.add(
						firstSegment
								+ "/"
								+ secondSegment);

				actualDirectories.add(
						directoryPath);
			}
		}

		// Assert
		assertEquals(4096, expectedDirectories.size());

		assertEquals(4096, actualDirectories.size());

		assertEquals(expectedDirectories, actualDirectories);
	}

	// ? helpers

	/**
	 * ? === === === Methods === === ===
	 */

	private Sha256FilePathStrategy createStrategy(int... segmentLengths) {
		return Sha256FilePathStrategy.at(Sha256FilePathLayout.at(segmentLengths));
	}
}
