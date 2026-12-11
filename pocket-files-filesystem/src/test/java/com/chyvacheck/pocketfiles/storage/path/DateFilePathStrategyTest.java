/**
 * @file DateFilePathStrategyTest.java
 * @module pocket-files-filesystem
 * @description Verifies the behavior of DateFilePathStrategy.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage.path;

import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DateFilePathStrategyTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final UUID PHYSICAL_FILE_UUID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

	private static final LocalDateTime DATE_TIME = LocalDateTime.of(2000, 1, 2, 12, 30);

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldGenerateRelativePathForEachDirectoryDepth() {
		assertEquals(
				"2000/123e4567-e89b-12d3-a456-426614174000.pdf",
				generateRelativePath(DirectoryDepth.YEAR));

		assertEquals(
				"2000/01/123e4567-e89b-12d3-a456-426614174000.pdf",
				generateRelativePath(DirectoryDepth.MONTH));

		assertEquals(
				"2000/01/02/123e4567-e89b-12d3-a456-426614174000.pdf",
				generateRelativePath(DirectoryDepth.DAY));

		assertEquals(
				"2000/01/02/12/123e4567-e89b-12d3-a456-426614174000.pdf",
				generateRelativePath(DirectoryDepth.HOUR));
	}

	@Test
	void shouldGenerateRelativePathWithoutExtension() {
		// Arrange
		DateFilePathStrategy strategy = DateFilePathStrategy.at(
				DateFilePathLayout.at(DirectoryDepth.DAY));

		// Act
		String relativePath = strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				null,
				DATE_TIME);

		// Assert
		assertEquals(
				"2000/01/02/123e4567-e89b-12d3-a456-426614174000",
				relativePath);
	}

	@Test
	void shouldThrowExceptionWhenLayoutIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> DateFilePathStrategy.at(null));

		assertEquals(
				"layout must not be null",
				exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenPhysicalFileUuidIsNull() {
		// Arrange
		DateFilePathStrategy strategy = DateFilePathStrategy.at(
				DateFilePathLayout.at(DirectoryDepth.DAY));

		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> strategy.generateRelativePath(
						null,
						"pdf",
						DATE_TIME));

		assertEquals(
				"physicalFileUuid must not be null",
				exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenDateTimeIsNull() {
		// Arrange
		DateFilePathStrategy strategy = DateFilePathStrategy.at(
				DateFilePathLayout.at(DirectoryDepth.DAY));

		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> strategy.generateRelativePath(
						PHYSICAL_FILE_UUID,
						"pdf",
						null));

		assertEquals(
				"dateTime must not be null",
				exception.getMessage());
	}

	// ? helpers

	/**
	 * ? === === === Methods === === ===
	 */

	private String generateRelativePath(
			DirectoryDepth directoryDepth) {

		DateFilePathStrategy strategy = DateFilePathStrategy.at(
				DateFilePathLayout.at(directoryDepth));

		return strategy.generateRelativePath(
				PHYSICAL_FILE_UUID,
				"pdf",
				DATE_TIME);
	}
}
