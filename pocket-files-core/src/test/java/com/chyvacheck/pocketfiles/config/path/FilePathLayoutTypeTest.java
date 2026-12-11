/**
 * @file FilePathLayoutTypeTest.java
 * @module pocket-files-core
 * @description Verifies the behavior of FilePathLayoutType.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.config.path;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FilePathLayoutTypeTest {

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldReturnCode() {
		assertEquals(1, FilePathLayoutType.DATE.getCode());
		assertEquals(2, FilePathLayoutType.SHA256.getCode());
	}

	@Test
	void shouldReturnTypeFromCode() {
		assertEquals(FilePathLayoutType.DATE, FilePathLayoutType.fromCode(1));
		assertEquals(FilePathLayoutType.SHA256, FilePathLayoutType.fromCode(2));
	}

	@Test
	void shouldThrowExceptionWhenCodeIsUnknown() {
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> FilePathLayoutType.fromCode(3));

		assertEquals("Unknown file path layout type code: 3", exception.getMessage());
	}
}
